# templates/app-load: starting an app's load setup

framework-load holds no platform files. An app that gets load tests keeps everything in its tenant module, in
`tenants/<t>/src/load/<a>/` (a tenant module is a folder with its own `pom.xml`). The older layout, one
module per app with `tenants/<t>/<t>-<a>/src/load/`, still works in the tooling (`core/node/infra/app-layout.ts`) but no
tenant uses it.

## Steps

1. **Java side first** (the load side reads it, never copies it):
   - endpoint enums for every call the flows send (`MethodStatuses.of(GET, 200)...`, `changesState` for reads sent as POST);
   - `config/<t>/<a>/app.yml` with `load.dataSource: "db"`, and `env/<env>.yml` per environment (`env/mock.yml` with
     `load.dataSource: "mock"`, `load.mockPort`, `load.defaults.*` if the app has an offline mock);
   - SQL under `src/test/resources/queries/<a>/<feature>/*.sql` (read-only, `:name` parameters);
   - in the tenant pom: `export.skip=false`, `export.tenant`, and `export.queries.dir` set to `${project.basedir}/src/test/resources/queries/${export.app}`
     (`export.app` comes from `-Dexport.app=<a>` on the export command).
2. **Copy this folder** to `tenants/<t>/src/load/<a>/`. `biome.json`, `tsconfig.json`, `package.json` and
   `.gitignore` work unchanged at that depth.
3. **Write the setup** (one file per row below):

   | File | What to put in it |
   |---|---|
   | `definition/project.ts` | `id: '<t>-<a>'`, `services`, `javaExports` (tenant, app, service binding + path prefix, deny substrings), `paths` (`k6Entry`, `profiles: 'profiles'`, `fixtures`, `pools`, `suites: 'suites/suites.json'`) |
   | `definition/steps.ts` | one entry per call: `{ java: '<Enum>.<CONSTANT>' }` plus load-only facts when needed (`everyRun`, `expected`, `pathValues`, `idempotencyKey`); method, path and statuses come from Java |
   | `definition/flows.ts`, `definition/workload.ts` | flow names with their steps; how flows consume data and scale |
   | `profiles/<use-case>.json` | levels, rates, pass marks, safety limits of one use case (add one file per use case) |
   | `suites/suites.json` | named runs; every suite names its `profile` |
   | `config/fixtures.mock.json` | partitions and users of the offline mock (committed; real `fixtures.<env>.json` stay local and follow the same fields) |
   | `k6/main.ts` | k6 entry: `initRun` (called from `bootstrap/`), `planRun`, `buildRunOptions` and `makeSummaryHandler` from the framework, one `HttpClient`, then one `export const <flow> = new <Flow>Flow(context).toScenario()` per flow. Copy nothing else: everything without a business link is already in `framework-load/core` |
   | `k6/requests/*.requests.ts`, `k6/session/` | request classes that are given the `HttpClient` (shapes only; name the API docs of the calls in the file header), login/session for the app |
   | `flows/<domain>/` | `<journey>.flow.ts`: one class per journey, extending `BaseFlow` |
   | `node/adapter.ts` | default export: an instance of a class that extends `BaseLoadAdapter`. Define `definition`, `workload` and `reconcile`; override fixtures, preflight, data, mock or reporting only when the app has them |
   | `node/perf.ts` | the app's CLI entry (`node node/perf.ts`, or `perf.ps1` on Windows): `import adapter from './adapter.ts'; startCli(adapter);` with `startCli` from `core/node/cli/run-cli.ts` |
   | `README.md` | how to set up and run this app's load tests  |
4. **Check and run** against the offline mock. On macOS or Linux, from the repository root (the export writes the
   config the CLI reads; delete it afterwards, it holds resolved secrets):
   ```bash
   mvn -B -o -q -pl tenants/<t> -am process-test-classes -Pexport-config,export-contracts -Dframework.skipTests -Dexport.app=<a> -Dexport.env=mock -Dexport.mode=api
   node tenants/<t>/src/load/<a>/node/perf.ts gates --tenant <t> --app <a> --env mock --profile <use-case>
   node tenants/<t>/src/load/<a>/node/perf.ts run --tenant <t> --app <a> --env mock --profile <use-case> --level L0
   rm -f tenants/<t>/target/exports/<t>-<a>-mock/config.json
   (cd framework/framework-load && npm run check)
   ```
   On Windows, `framework/framework-load/perf.ps1` runs the export and the cleanup for you:
   ```powershell
   .\perf.ps1 gates -Tenant <t> -App <a> -Env mock -Profile <use-case>
   .\perf.ps1 run -Tenant <t> -App <a> -Env mock -Profile <use-case> -Level L0
   ```
   The gates find the app by tenant and app; there is nothing to register in framework-load.