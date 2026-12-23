// Runs a command with the offline mock when the environment's data source is the mock.

import type { Ctx } from '../project/adapter-contract.ts';

// Runs fn; for the mock environment, starts the mock server first and stops it afterwards.
export async function withMock<T>(ctx: Ctx, fn: () => Promise<T>): Promise<T> {
  if (ctx.env.dataSource !== 'mock' || ctx.args['no-mock-start'] || !ctx.adapter.startMock) return fn();
  const port = Number(ctx.env.raw.mockPort) || 18080;
  const stop = await ctx.adapter.startMock(port);
  console.log(`[mock] ${ctx.adapter.definition.id} mock on http://127.0.0.1:${port}`);
  try {
    return await fn();
  } finally {
    await stop();
  }
}
