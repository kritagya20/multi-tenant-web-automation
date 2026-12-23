// Usage text of the perf CLI.

const HELP = `perf CLI:  node <app>/src/load/node/perf.ts <command> --tenant <t> --app <a> --env <env> --profile <use case> [--level L1] [options]
(on Windows: .\\perf.ps1 <command> -Tenant acme -App shop -Env stage -Profile shop-mix -Level L1 ...; it runs the Java exports first)
The app's load setup is tenants/<t>/src/load/<a> (tenant module) or tenants/<t>/<t>-<a>/src/load; profiles/<use case>.json holds the levels. There are no defaults.

Commands
  gates                                                 all safety, drift and standards gates
  plan                                                  scenarios + consumable budget for a level (no network, no DB)
  pools [--items a,b|auto] [--min-units N]              preflight + data pools (read-only)
  data plan | data seed [--apply] [--campaign ID]       demand vs supply; seed deficits within data-policy.json
  run [--confirm] [--no-reconcile] [--dashboard]        gates -> refill -> pools -> k6 -> reconcile -> run.json/report
  suite [<name>] [--only a,b] [--dry-run]               run a suite from the app's suites/suites.json (no name = list)
  reconcile --run <runId>                               re-run correctness for a recorded run (read-only)
  report --run <runId>                                  rebuild report.html / junit.xml from run.json
  compare --run <runId> --baseline <id,id,...>          p95 per step vs baseline runs (noise-aware)
  <tool> <action>                                       app tools (k6, one shot), declared in the adapter
  mock [--port N]                                       start the app's offline mock
  sql "<SELECT ...>" [--name value] | sql --file <sql>  ad-hoc READ-ONLY query against the app DB
  standards                                             the framework's coding rules

Common options: --partitions 2,31 (pick/order fixture partitions), --skip-flows a,b. Env "mock" starts the mock automatically.
Exit: 0 PASS/ok, 1 FAIL, 2 tooling error, 3 INVALID.`;

// Prints the usage text.
export function printHelp(): void {
  console.log(HELP);
}
