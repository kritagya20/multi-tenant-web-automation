// A new visitor: the page, what it names, then the background, the visitor count and the service worker once it has rendered.

import { BaseFlow } from '../../../../../../../framework/framework-load/core/k6/flow/base-flow.ts';
import type { FlowName } from '../../definition/flows.ts';
import { checkComplete } from '../shared/file-checks.ts';
import type { VisitContext } from '../shared/visit-context.ts';

export class FirstVisitFlow extends BaseFlow<VisitContext> {
  readonly name: FlowName = 'firstVisit';

  protected execute(): void {
    const { files, requests } = this.context;
    this.require(checkComplete('the home page is complete', [requests.openHomePage()], [files.homePage]), 'home_page');
    this.require(checkComplete('the page assets are complete', requests.loadPageAssets(files.pageAssets), files.pageAssets), 'page_assets');

    const background = requests.loadBackgroundAssets(files.backgroundAssets);
    this.expect(checkComplete('the background assets are complete', background, files.backgroundAssets), 'background_assets');
    this.expect(checkComplete('the visitor stats are complete', [requests.getVisitorStats()], [files.visitorStats]), 'visitor_stats');
    this.expect(checkComplete('the service worker is complete', [requests.getServiceWorker()], [files.serviceWorker]), 'service_worker');
    this.think();
  }
}
