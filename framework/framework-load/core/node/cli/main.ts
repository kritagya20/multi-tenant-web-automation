// perf CLI without an app: prints the help. Every other command runs from the app's own entry, src/load/node/perf.ts,
// which perf.ps1 starts when -Tenant and -App are given.

import { startCli } from './run-cli.ts';

startCli(null);
