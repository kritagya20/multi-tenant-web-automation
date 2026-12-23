# droplink

Tests of [Droplink](https://droplink.kritagya2022.workers.dev/), which sends a file from one browser straight to
another. One app, `web`: the page and the server that pairs the two browsers. Tests in which people meet
open a browser for each of them.

## Start the server

From a clone of the Droplink repository, in its `server` folder. `<this repo>` is the path of this repository; the
protocol suite reads the server's log from the file named there.

| Suite | Start with |
|---|---|
| `droplink-smoke`, `droplink-regression`, `droplink-protocol` | raised limits, because every test comes from this one machine |
| `droplink-limits` | the server's own default limits |

```bash
mkdir -p <this repo>/tenants/droplink/logs
```

Raised limits:

```bash
ALLOWED_ORIGINS=http://localhost:15174 PORT=18080 LIMIT_NEW_ROOMS_PER_IP=1000 LIMIT_JOINS_PER_IP=1000 LIMIT_CONNS_PER_IP=200 go run ./cmd/server > <this repo>/tenants/droplink/logs/droplink-server.log
```

Default limits:

```bash
ALLOWED_ORIGINS=http://localhost:15174 PORT=18080 go run ./cmd/server
```

## Serve the page

For `droplink-smoke` and `droplink-regression`, with the server above running. In the `web` folder of the Droplink clone:

```bash
VITE_SERVER_URL=http://127.0.0.1:18080 npm run build
```

```bash
npx vite preview --port 15174 --strictPort
```

This preview sends no security headers, so those are checked on the live site only.

`droplink-regression` also opens Droplink's own attack page (`web/browser-tests`), which only the dev server has:

```bash
npx vite --port 15176 --strictPort
```

## Run

From the root of this repository:

```bash
mvn -B -o -pl tenants/droplink -am test -Dframework.skipTests -Pdroplink-protocol
```

| Profile | Against | Covers |
|---|---|---|
| `droplink-smoke` | local page and server | from the invitation to a checked line and one delivered file, and that a wrong secret stops everything |
| `droplink-regression` | local page and server, raised limits | files, invitations, joining, approval, the line, theme, content, and what our server and the browser learn about a session |
| `droplink-protocol` | local server, raised limits | messages, origins, pairing, rejoin, health, what the server logs |
| `droplink-limits` | local server, default limits | joins, new rooms and connections per client address |
| `droplink-prod-smoke` | live page and server | page: content, links, security headers, published code; server: health, our own origin, refused origins and a forged address. A handful of requests, never load |
| `troubleshoot` | local server | whatever you are working on |
