# Load tests of the portfolio site

Visits to a production build of the site served on your own machine. They show whether a new build got heavier, slower
or incomplete under simultaneous visits. They say nothing about how the live site copes with traffic: GitHub Pages
serves it, is not ours to load, and is refused by the setup (no service URL in `env/prod.yml`, `github` in
`denySubstrings`).

## What is sent

| Flow | A visitor who | Requests |
|---|---|---|
| `firstVisit` | has nothing cached | the page, its scripts and stylesheet, the three.js background, the visitor count, the service worker |
| `returningVisit` | has the site cached | the same files with their ETag (the server answers 304), and the visitor count |
| `resumeDownload` | downloads the resume | the PDF |

Fonts from Google and the visitor count from GitHub are never requested: those hosts belong to others. The games of the
Playground section are not covered; they load only when opened.

Each answer is checked for its type and full length, because the preview server answers a missing script with the home
page and status 200. Asset names change with every build, so the preflight reads them from the served site
(`node/site-file-reader.ts`).

| Level | Load | About |
|---|---|---|
| `L0` | each flow once | 1 minute |
| `L1` | 100 visits a minute | 75 seconds |
| `L2` | a spike to ten times `L1`; needs `--confirm` | 85 seconds |

Rates and pass marks are in `profiles/site-visits.json`, named runs in `suites/suites.json` (`smoke`, `steady`).
The pass marks were set from runs on one laptop, where k6 and the site share the processor. Measure again before
trusting them on another machine.

## Run it

Needs Node 24, k6 at the version pinned in `framework/framework-load/package.json`, and `npm install` in
`framework/framework-load`.

1. In a clone of the site's repository, serve the build. `--host 127.0.0.1` matters: without it the preview server
   listens on IPv6 only and k6 cannot connect.
   ```bash
   npm ci && npm run build && npx vite preview --host 127.0.0.1 --port 4173 --strictPort
   ```
2. In this repository, export the Java configuration and endpoints. The first time, run it without `-o` so Maven can
   download the export plugin.
   ```bash
   mvn -B -o -q -pl tenants/portfolio-site -am process-test-classes -Pexport-config,export-contracts -Dframework.skipTests -Dexport.app=portfolio -Dexport.env=local -Dexport.mode=api
   ```
3. Run a level, or a suite with `suite steady` in place of `run`:
   ```bash
   node tenants/portfolio-site/src/load/portfolio/node/perf.ts run --tenant portfolio-site --app portfolio --env local --profile site-visits --level L0
   ```
4. Delete the exported configuration:
   ```bash
   rm -f tenants/portfolio-site/target/exports/portfolio-site-portfolio-local/config.json
   ```

Reports are in `tenants/portfolio-site/ExtentReports/portfolio-site-portfolio/load/`; start with `index.html`.

`load.dataSource` is `mock` in `env/local.yml` although nothing is mocked: it is the engine's setting for "local hosts
only", and the site has no database to compare with.
