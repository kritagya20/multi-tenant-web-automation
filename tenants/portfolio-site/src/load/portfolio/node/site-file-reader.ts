// Reads the served build the way a browser discovers it: index.html names the page assets, and the entry script names the
// chunks it imports later. Asset names change with every build, so they are found, never written down.

import type { Endpoint } from '../../../../../../framework/framework-load/core/common/contracts/project-definition.ts';
import { BACKGROUND_CHUNKS, type SiteFile, type SiteFiles } from '../definition/site-files.ts';
import type { StepName } from '../definition/steps.ts';

const ASSET_REFERENCE = /(?:src|href)="[^"]*\/assets\/([^"/]+)"/g;
const ACCEPT_ANY = '*/*';

interface Download {
  file: SiteFile;
  text: string;
}

export class SiteFileReader {
  private readonly baseUrl: string;
  private readonly endpoints: Record<StepName, Endpoint>;

  constructor(baseUrl: string, endpoints: Record<StepName, Endpoint>) {
    this.baseUrl = baseUrl;
    this.endpoints = endpoints;
  }

  /** Finds and downloads every file a visit uses; throws naming the file when one is missing or is not what its name says. */
  async readAll(): Promise<SiteFiles> {
    const homePage = await this.download('open_home_page', 'text/html');
    const pageAssets = await Promise.all(this.findPageAssets(homePage.text).map((name) => this.downloadAsset(name)));
    const scripts = pageAssets.map((asset) => asset.text).join('\n');
    const backgroundAssets = await Promise.all(this.findBackgroundChunks(scripts).map((name) => this.downloadAsset(name)));
    return {
      homePage: homePage.file,
      pageAssets: pageAssets.map((asset) => asset.file),
      backgroundAssets: backgroundAssets.map((asset) => asset.file),
      visitorStats: (await this.download('get_visitor_stats', ACCEPT_ANY)).file,
      serviceWorker: (await this.download('get_service_worker', ACCEPT_ANY)).file,
      resume: (await this.download('download_resume', ACCEPT_ANY)).file,
    };
  }

  // The files under assets/ that index.html names.
  private findPageAssets(html: string): string[] {
    const names = [...new Set([...html.matchAll(ASSET_REFERENCE)].map((match) => match[1] as string))];
    if (!names.length) throw new Error('index.html names no file under assets/: is this the production build?');
    return names;
  }

  // The background chunks the page scripts import after the page has rendered.
  private findBackgroundChunks(scripts: string): string[] {
    return BACKGROUND_CHUNKS.map((chunk) => {
      const match = new RegExp(`\\b${chunk}-[\\w-]+\\.js`).exec(scripts);
      if (!match) throw new Error(`No page script imports the chunk "${chunk}" (BACKGROUND_CHUNKS in definition/site-files.ts).`);
      return match[0];
    });
  }

  // Downloads one asset; a missing one comes back as the home page, so its type is checked.
  private async downloadAsset(name: string): Promise<Download> {
    const asset = await this.download('load_page_assets', ACCEPT_ANY, name);
    const expected = name.endsWith('.css') ? 'text/css' : 'text/javascript';
    if (asset.file.contentType !== expected) throw new Error(`${name} is served as ${asset.file.contentType}, expected ${expected}.`);
    return asset;
  }

  // Downloads the file of a step and returns its text and the facts the flows compare against.
  private async download(step: StepName, accept: string, assetName = ''): Promise<Download> {
    const url = this.baseUrl + this.endpoints[step].path.replace('{file}', assetName);
    const response = await this.fetchFile(url, accept);
    if (response.status !== 200) throw new Error(`${url} answered ${response.status}, expected 200.`);
    const etag = response.headers.get('etag');
    if (!etag) throw new Error(`${url} has no ETag, so a returning visit cannot be simulated.`);
    const body = Buffer.from(await response.arrayBuffer());
    const text = body.toString('utf8');
    const name = new URL(url).pathname.split('/').pop() || 'index.html';
    const contentType = (response.headers.get('content-type') || '').split(';')[0] as string;
    return { file: { name, contentType, characters: text.length, bytes: body.length, etag }, text };
  }

  // Sends the request; a site that is not running fails with the command that starts it.
  private async fetchFile(url: string, accept: string): Promise<Response> {
    try {
      return await fetch(url, { headers: { Accept: accept }, redirect: 'manual' });
    } catch (error) {
      throw new Error(
        `The site does not answer at ${url} (${(error as Error).message}). In a clone of the site's repository run: npm ci && npm run build && npx vite preview --host 127.0.0.1 --port 4173 --strictPort`
      );
    }
  }
}

/** Every file of the build in one list. */
export function listSiteFiles(files: SiteFiles): SiteFile[] {
  return [files.homePage, ...files.pageAssets, ...files.backgroundAssets, files.visitorStats, files.serviceWorker, files.resume];
}
