// Project tools: one-shot k6 scripts declared in the project adapter (core knows no tool names).

import { str } from '../../infra/command-line-args.ts';
import type { Ctx } from '../../project/adapter-contract.ts';
import { runK6 } from '../../run/k6-process.ts';
import { withMock } from '../with-mock.ts';

// Runs `perf <tool> <action>`: optional Node-side preparation, then the tool's k6 script.
export function projectToolCommand(ctx: Ctx, tool: string, action?: string): Promise<number> {
  const spec = ctx.adapter.tools[tool];
  if (!spec)
    throw new Error(`unknown command "${tool}" (perf help; project tools: ${Object.keys(ctx.adapter.tools).join(', ') || 'none'})`);
  if (!action || !spec.actions.includes(action)) throw new Error(`usage: perf ${tool} ${spec.actions.join('|')}`);
  return withMock(ctx, async () => {
    if (spec.prepare) await spec.prepare(ctx, action);
    const env = {
      TARGET_ENV: ctx.envName,
      PROFILE: ctx.profileName,
      RUN_ID: `tool-${action}-${Date.now()}`,
      ACTION: action,
      PARTITION_IDS: str(ctx.args.partitions) || '',
      ...(spec.env ? spec.env(ctx.args) : {}),
    };
    const result = await runK6(ctx, spec.script, env, null, ['--quiet', '--summary-mode', 'disabled']);
    return result.exitCode === 0 ? 0 : 1;
  });
}
