// A visitor who has the site cached: every file is confirmed with a 304, and only the visitor count is downloaded.

import { BaseFlow } from '../../../../../../../framework/framework-load/core/k6/flow/base-flow.ts';
import type { FlowName } from '../../definition/flows.ts';
import { checkComplete, checkStillCurrent } from '../shared/file-checks.ts';
import type { VisitContext } from '../shared/visit-context.ts';

export class ReturningVisitFlow extends BaseFlow<VisitContext> {
  readonly name: FlowName = 'returningVisit';

  protected execute(): void {
    const { files, requests } = this.context;
    this.expect(
      checkStillCurrent('the cached page is still current', [requests.revalidateHomePage(files.homePage)]),
      'home_page_not_current'
    );

    const assets = requests.revalidateAssets([...files.pageAssets, ...files.backgroundAssets]);
    this.expect(checkStillCurrent('the cached assets are still current', assets), 'assets_not_current');
    this.expect(checkComplete('the visitor stats are complete', [requests.getVisitorStats()], [files.visitorStats]), 'visitor_stats');

    const worker = requests.revalidateServiceWorker(files.serviceWorker);
    this.expect(checkStillCurrent('the service worker is still current', [worker]), 'service_worker_not_current');
    this.think();
  }
}
