// The index of the load runs of one app, in the app module's Java report tree:
// <app module>/ExtentReports/<tenant>-<app>/load/index.html lists every run (newest first) with its profile, env, level,
// verdict and a link to its report.html, next to the UI and API report folders of the same app. It is rebuilt from
// history.ndjson after every finished run, so a deleted run folder only shows as a dead link.

import fs from 'node:fs';
import path from 'node:path';
import type { NodeAdapter } from '../project/adapter-contract.ts';
import { loadReportsRoot } from '../run/run-id.ts';
import { esc } from './escape-text.ts';

/** One line of history.ndjson as the index shows it. */
export interface LoadRunLink {
  runId: string;
  profile?: string;
  env: string;
  level: string;
  verdict: string;
  at: string;
}

// The list page: every run newest first, every value escaped (run ids and env names come from the command line)
export function renderLoadRunIndex(title: string, runs: LoadRunLink[]): string {
  const rows = [...runs]
    .sort((a, b) => (a.at < b.at ? 1 : a.at > b.at ? -1 : 0))
    .map(
      (r) =>
        `<tr><td>${esc(r.at)}</td><td>${esc(r.profile ?? '')}</td><td>${esc(r.env)}</td><td>${esc(r.level)}</td>` +
        `<td class="${esc(r.verdict)}">${esc(r.verdict)}</td><td><a href="${esc(encodeURIComponent(r.runId))}/report.html">${esc(r.runId)}</a></td></tr>`
    )
    .join('\n');
  return `<!doctype html>
<html lang="en"><head><meta charset="utf-8"><title>${esc(title)}</title>
<style>body{font-family:sans-serif;margin:2em}table{border-collapse:collapse}td,th{border:1px solid #ccc;padding:4px 8px;text-align:left}
.PASS{color:#1a7f37;font-weight:bold}.FAIL{color:#cf222e;font-weight:bold}.INVALID{color:#9a6700;font-weight:bold}</style></head>
<body><h1>${esc(title)}</h1><p>Load runs of this app (framework-load). UI and API reports are the dated folders next to this one.</p>
<table><thead><tr><th>Started</th><th>Profile</th><th>Env</th><th>Level</th><th>Verdict</th><th>Report</th></tr></thead>
<tbody>
${rows}
</tbody></table></body></html>
`;
}

// Rebuilds index.html from history.ndjson; returns the page path
export function writeLoadRunIndex(adapter: NodeAdapter): string {
  const dir = loadReportsRoot(adapter);
  const history = path.join(dir, 'history.ndjson');
  const runs = fs.existsSync(history)
    ? fs
        .readFileSync(history, 'utf8')
        .split('\n')
        .filter((line) => line.trim())
        .map((line) => JSON.parse(line) as LoadRunLink)
    : [];
  const binding = adapter.definition.javaExports;
  const page = path.join(dir, 'index.html');
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(page, renderLoadRunIndex(`Load runs: ${binding.tenant}-${binding.app}`, runs));
  return page;
}
