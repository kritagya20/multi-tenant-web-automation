// A visitor downloads the resume: one larger file that the server sends uncompressed.

import { BaseFlow } from '../../../../../../../framework/framework-load/core/k6/flow/base-flow.ts';
import type { FlowName } from '../../definition/flows.ts';
import { checkBinaryComplete } from '../shared/file-checks.ts';
import type { VisitContext } from '../shared/visit-context.ts';

export class ResumeDownloadFlow extends BaseFlow<VisitContext> {
  readonly name: FlowName = 'resumeDownload';

  protected execute(): void {
    const { files, requests } = this.context;
    this.require(checkBinaryComplete('the resume is a complete PDF', requests.downloadResume(), files.resume), 'resume');
  }
}
