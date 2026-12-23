// Where the offline mock of the current environment listens.

import type { Ctx } from '../project/adapter-contract.ts';

/** Base URL of the offline mock: the environment's mockPort, 18080 when it names none. */
export function mockBaseUrl(ctx: Ctx): string {
  return `http://127.0.0.1:${Number(ctx.env.raw.mockPort) || 18080}`;
}
