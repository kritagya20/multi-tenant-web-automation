# framework-load

Load and correctness engine on k6 (load generator) and Node (control plane). This folder is the engine only:
`core/`, the CLI, the `perf.ps1` Windows wrapper and the gates. Each app that needs load tests keeps its setup in its own tenant module,
`tenants/<t>/src/load/<a>/` (definition, profiles, suites, flows, fixtures, adapter), started from
[`templates/app-load/`](templates/app-load/README.md).

Not every app needs this module. For a static site it can only compare builds served on your own machine; the host that
serves the live site is usually not yours to load.

Requirements: Node 24+ (runs TypeScript directly), k6 at the version pinned in `package.json` (`perf.k6Version`).

```bash
cd framework/framework-load
npm install
npm run perf -- help
```

## How a run works

```
gates ──► data refill ──► preflight pools ──► k6 ──► reconcile ──► run.json, report.html, junit.xml
```

1. **Gates** check the app's setup before anything is sent: profile and allocation, environments and allowed hosts,
   no hard-coded values, read-only SQL, typed code, the pinned k6 version, and that `core/` holds no app facts.
2. **Data** (optional, per app): demand for the chosen level is compared with the supply in the system, and deficits
   are seeded through an app-provided endpoint, only within the app's `config/data-policy.json`.
3. **Preflight** reads (read-only) what each virtual user needs and writes data pools.
4. **k6** runs the scenarios the profile's level describes.
5. **Reconcile** re-reads the system (read-only) and checks the run's effects are correct, not only fast.
6. The verdict is the exit code: **PASS** 0, **FAIL** 1 (the system missed a criterion), tooling error 2,
   **INVALID** 3 (the test itself was broken; never report its numbers).

The database is only ever read. Hosts, endpoints and SQL parameters come from the app's Java module (config and
contract exports), so each fact exists once.

## Commands

| Command | Does |
|---|---|
| `gates` | all safety, drift and standards gates |
| `plan` | scenarios and data budget of a level (no network, no database) |
| `pools` | preflight and data pools per partition (read-only) |
| `data plan`, `data seed [-Apply]` | demand vs supply; seed deficits within the data policy |
| `run [-Confirm]` | the whole pipeline above |
| `suite [<name>]` | run the named suite of `suites/suites.json` (no name lists them) |
| `reconcile -Run <id>` | re-run the correctness checks of a recorded run |
| `report -Run <id>`, `compare -Run <id> -Baseline <ids>` | rebuild a report; compare p95 per step with earlier runs |
| `mock` | start the app's offline mock (`-Env mock` starts it automatically) |
| `sql "<SELECT ...>"` | an ad-hoc read-only query against the app database |
| `standards` | the load coding rules |
| `<tool> <action>` | app-specific tools declared in the app's adapter |

Every command takes the tenant, app, environment and profile (use case), and has no defaults. The CLI reads the
app's hosts, endpoints and SQL from files the Java side exports, so a command runs in three steps: export, run, then
delete the exported config, which holds resolved secrets.

On macOS or Linux, from the repository root:

```bash
mvn -B -o -q -pl tenants/acme -am process-test-classes -Pexport-config,export-contracts -Dframework.skipTests -Dexport.app=shop -Dexport.env=stage -Dexport.mode=api
node tenants/acme/src/load/shop/node/perf.ts gates --tenant acme --app shop --env stage --profile shop-mix
rm -f tenants/acme/target/exports/acme-shop-stage/config.json
```

On Windows, `perf.ps1` does all three:

```powershell
.\perf.ps1 gates -Tenant acme -App shop -Env stage -Profile shop-mix
.\perf.ps1 run   -Tenant acme -App shop -Env mock  -Profile shop-mix -Level L0
```

Levels, rates, durations and pass marks live only in the profile (`profiles/<use case>.json`); levels marked
`requiresConfirm` need `--confirm` (`-Confirm` in PowerShell).

## Results

Every run is written to `tenants/<t>/ExtentReports/<t>-<a>/load/<runId>/` and recorded in `history.ndjson` and
`index.html` next to it. Report tabs: Overview, Timeline, Requests, Business data, Correctness, Configuration.

## Before you commit

Run the gates for the app (as above; the output must end with `Gates: PASS`), then:

```bash
npm run check   # Biome, the type check and the unit tests in tests/
git status
```

Never commit `config/.env`, real `fixtures.*.json`, `data/pools/*`, `data/ledger/*` or `ExtentReports/*` (they are
git-ignored; check `git status` anyway). The rules for load code are in the root `CONTRIBUTING.md`, sections 11 to 13.
