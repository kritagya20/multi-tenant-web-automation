// Requests for the site's static files, as the page and its service worker (public/sw.js in the site's repository) send them.
// Assets go out together: a browser opens up to six connections to a host, which is also k6's limit per batch and host.

import { uuidV4 } from '../../../../../../../framework/framework-load/core/common/units/random.ts';
import type { HttpClient } from '../../../../../../../framework/framework-load/core/k6/http/http-client.ts';
import type { BatchItem, CallResult } from '../../../../../../../framework/framework-load/core/k6/http/http-types.ts';
import type { SiteFile } from '../../definition/site-files.ts';
import type { StepName } from '../../definition/steps.ts';

/** What a browser accepts for a page. Without text/html the preview server answers 404 for the home page. */
const ACCEPT_PAGE = 'text/html,application/xhtml+xml';
/** What a browser accepts for a script, a stylesheet or a download. */
const ACCEPT_ANY = '*/*';

export class SiteFileRequests {
  private readonly client: HttpClient<StepName>;

  constructor(client: HttpClient<StepName>) {
    this.client = client;
  }

  /** Downloads index.html. */
  openHomePage(): CallResult {
    return this.client.call('open_home_page', { headers: this.buildHeaders(ACCEPT_PAGE) });
  }

  /** Downloads the scripts and the stylesheet index.html names. */
  loadPageAssets(files: SiteFile[]): CallResult[] {
    return this.client.batch(files.map((file) => ({ step: 'load_page_assets', opts: this.buildAssetOptions(file) })));
  }

  /** Downloads the animated background (three.js), the heaviest part of the page. */
  loadBackgroundAssets(files: SiteFile[]): CallResult[] {
    return this.client.batch(files.map((file) => ({ step: 'load_background_assets', opts: this.buildAssetOptions(file) })));
  }

  /** Reads the visitor count of the footer; the page adds a value that is new every time, so no cache can answer. */
  getVisitorStats(): CallResult {
    return this.client.call('get_visitor_stats', { query: { cb: uuidV4() }, headers: this.buildHeaders(ACCEPT_ANY) });
  }

  /** Downloads the service worker script. */
  getServiceWorker(): CallResult {
    return this.client.call('get_service_worker', { headers: this.buildHeaders(ACCEPT_ANY) });
  }

  /** Asks whether the cached page is still current. */
  revalidateHomePage(file: SiteFile): CallResult {
    return this.client.call('revalidate_home_page', { headers: this.buildHeaders(ACCEPT_PAGE, file.etag) });
  }

  /** Asks whether the cached scripts and stylesheet are still current. */
  revalidateAssets(files: SiteFile[]): CallResult[] {
    return this.client.batch(files.map((file) => ({ step: 'revalidate_assets', opts: this.buildAssetOptions(file, file.etag) })));
  }

  /** Asks whether the installed service worker is still current. */
  revalidateServiceWorker(file: SiteFile): CallResult {
    return this.client.call('revalidate_service_worker', { headers: this.buildHeaders(ACCEPT_ANY, file.etag) });
  }

  /** Downloads the resume PDF. */
  downloadResume(): CallResult {
    return this.client.call('download_resume', { headers: this.buildHeaders(ACCEPT_ANY) });
  }

  // The options of one file under assets/.
  private buildAssetOptions(file: SiteFile, etag?: string): BatchItem['opts'] {
    return { params: { file: file.name }, headers: this.buildHeaders(ACCEPT_ANY, etag) };
  }

  // The headers a browser sends for a file; with an ETag the server answers 304 when that copy is still current.
  private buildHeaders(accept: string, etag?: string): Record<string, string> {
    const headers: Record<string, string> = { Accept: accept, 'Accept-Encoding': 'gzip' };
    if (etag) headers['If-None-Match'] = etag;
    return headers;
  }
}
