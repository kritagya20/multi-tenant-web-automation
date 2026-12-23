// The perf CLI: parses the command line, builds the run context and runs the chosen command. An app starts it from its own
// node/perf.ts with its adapter, so the framework never has to find or load app code itself.
// Usage text lives in commands/help.ts; the list of commands in commands/command-table.ts.
// Exit codes: 0 PASS/ok, 1 FAIL, 2 tooling error, 3 INVALID.

import { parseArgs } from '../infra/command-line-args.ts';
import type { NodeAdapter } from '../project/adapter-contract.ts';
import { buildCtx } from '../project/run-context.ts';
import { COMMANDS } from './commands/command-table.ts';
import { printHelp } from './commands/help.ts';
import { projectToolCommand } from './commands/project-tool.ts';

/** Runs one CLI command for an app (null: only help is possible) and returns the process exit code. */
export async function runCli(adapter: NodeAdapter | null, argv: string[]): Promise<number> {
  const args = parseArgs(argv);
  const [cmd, sub] = args._;
  if (!cmd || cmd === 'help') {
    printHelp();
    return 0;
  }
  if (!adapter)
    throw new Error(`perf ${cmd} needs an app: start it with perf.ps1 -Tenant <t> -App <a> (it runs the app's src/load/node/perf.ts).`);
  const command = COMMANDS[cmd];
  const ctx = await buildCtx(adapter, args, { needPlan: command ? command.needPlan : true });
  return command ? command.run(ctx, sub) : projectToolCommand(ctx, cmd, sub);
}

/** Runs the command line of this process and sets its exit code. */
export function startCli(adapter: NodeAdapter | null): void {
  // process.exitCode, not process.exit(): exiting while fetch (undici) handles close asserts on Windows (libuv).
  runCli(adapter, process.argv.slice(2))
    .then((code) => {
      process.exitCode = code;
    })
    .catch((error) => {
      console.error(`\nERROR: ${(error as Error).message}\n`);
      process.exitCode = 2;
    });
}
