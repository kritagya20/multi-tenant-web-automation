// perf mock: starts the project's offline mock server and keeps it running.

import { str } from '../../infra/command-line-args.ts';
import type { Ctx } from '../../project/adapter-contract.ts';

// Starts the mock on --port (default from the environment) and never returns until Ctrl+C.
export async function mockCommand(ctx: Ctx): Promise<number> {
  if (!ctx.adapter.startMock) throw new Error(`project ${ctx.adapter.definition.id} has no mock`);
  const port = Number(str(ctx.args.port) || ctx.env.raw.mockPort || 18080);
  await ctx.adapter.startMock(port);
  console.log(`[mock] ${ctx.adapter.definition.id} mock on http://127.0.0.1:${port} (Ctrl+C to stop)`);
  await new Promise(() => undefined);
  return 0;
}
