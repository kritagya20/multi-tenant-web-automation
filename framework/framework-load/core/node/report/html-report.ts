// Builds the self-contained, offline tabbed report.html from generic run-record data and project-supplied table definitions.

import type { RunRecord } from '../record/run-record.ts';
import { esc } from './escape-text.ts';

// Formats milliseconds for tables.
const ms = (v: number | null | undefined) => (v === null || v === undefined ? 'NA' : `${Math.round(v)} ms`);

// Formats a 0-1 rate as a percentage.
const pct = (v: number | null | undefined) => (v === null || v === undefined ? 'NA' : `${(v * 100).toFixed(2)}%`);

// Renders bounded server-side rows, escaping every cell.
function table(headers: string[], rows: unknown[][]): string {
  if (!rows.length) return '<p class="muted">No rows.</p>';
  return `<div class="table-wrap"><table><thead><tr>${headers.map((h) => `<th>${esc(h)}</th>`).join('')}</tr></thead><tbody>${rows
    .map((r) => `<tr>${r.map((c) => `<td>${esc(c ?? 'NA')}</td>`).join('')}</tr>`)
    .join('')}</tbody></table></div>`;
}

// Serializes data safely inside a script element (response-derived "<" must never close the script).
function scriptJson(value: unknown): string {
  return JSON.stringify(value)
    .replace(/</g, '\\u003c')
    .replace(/\u2028/g, '\\u2028')
    .replace(/\u2029/g, '\\u2029');
}

// Produces relative artifact links from all generic reporting manifests.
function artifactLinks(rec: RunRecord): string {
  const artifacts = [
    rec.telemetry?.artifact,
    ...Object.values(rec.telemetry?.exports || {}),
    rec.reporting?.artifact,
    ...Object.values(rec.reporting?.tables || {}).map((x) => x.artifact),
  ].filter(Boolean) as { file: string; rows: number; bytes: number; sha256: string; format: string }[];
  if (!artifacts.length) return '<p class="muted">No detailed artifacts.</p>';
  const rows = artifacts
    .map((a) => {
      const safeFile = /^[a-zA-Z0-9._-]+$/.test(a.file) ? a.file : '';
      const name = safeFile ? `<a href="${encodeURIComponent(safeFile)}">${esc(safeFile)}</a>` : esc(a.file);
      return `<tr><td>${name}</td><td>${esc(a.format)}</td><td>${esc(a.rows)}</td><td>${esc(`${(a.bytes / 1024).toFixed(1)} KiB`)}</td><td>${esc(a.sha256)}</td></tr>`;
    })
    .join('');
  return `<div class="table-wrap"><table><thead><tr><th>artifact</th><th>format</th><th>rows</th><th>size</th><th>sha256</th></tr></thead><tbody>${rows}</tbody></table></div>`;
}

// Builds the self-contained report from schema 1 or schema 2 run records.
export function renderHtml(rec: RunRecord): string {
  const m = rec.meta as any;
  const verdict = rec.verdict.verdict;
  const color = { PASS: '#22c55e', FAIL: '#ef4444', INVALID: '#f59e0b' }[verdict];
  const telemetry = rec.telemetry;
  const reporting = rec.reporting;
  const reportData = {
    timeline: telemetry?.timeline || [],
    requests: (telemetry?.requestSamples || []).map((r) => ({
      time: r.finishedAt,
      service: r.service,
      method: r.method,
      endpoint: r.actualPath,
      route: r.route,
      step: r.step,
      flow: r.flow,
      context: JSON.stringify(r.context),
      status: r.status,
      expected: r.expected,
      responseMs: r.responseTimeMs,
      waitingMs: r.timings.waiting,
      blockedMs: r.timings.blocked,
      rid: r.requestId,
      cid: r.correlationId,
      error: r.errorMessage,
    })),
    events: (telemetry?.businessEventSamples || []).map((e) => ({
      time: e.timestamp,
      type: e.eventType,
      flow: e.flow,
      scenario: e.scenario,
      iteration: e.iteration,
      vu: e.vuId,
      fields: JSON.stringify(e.fields),
    })),
    businessTables: Object.fromEntries(
      Object.entries(reporting?.tables || {}).map(([key, value]) => [
        key,
        {
          title: value.title,
          description: value.description || '',
          columns: value.columns,
          rows: value.sampleRows,
          rowCount: value.rowCount,
          truncated: value.sampleTruncated,
          artifact: value.artifact.file,
        },
      ])
    ),
  };
  const steps = Object.entries(rec.load.steps)
    .sort()
    .map(([s, x]) => [
      s,
      x.count,
      ms(x.p50),
      ms(x.p95),
      ms(x.p99),
      ms(x.max),
      x.thresholdOk === null ? 'NA' : x.thresholdOk ? 'PASS' : 'FAIL',
    ]);
  const trends = Object.entries(rec.load.trends).map(([s, x]) => [
    s,
    x.count,
    ms(x.p50),
    ms(x.p95),
    ms(x.p99),
    ms(x.max),
    x.thresholdOk === null ? 'NA' : x.thresholdOk ? 'PASS' : 'FAIL',
  ]);
  const flows = Object.entries(rec.load.flows)
    .sort()
    .map(([f, x]) => [f, pct(x.successRate), x.failures ?? 'NA']);
  const endpointRows = (telemetry?.endpoints || []).map((x) => [
    x.service,
    x.method,
    x.route,
    x.step,
    x.count,
    x.unexpected,
    ms(x.p50),
    ms(x.p95),
    ms(x.max),
    Object.entries(x.statuses)
      .map(([status, count]) => `${status}:${count}`)
      .join(', '),
  ]);
  const completeness = telemetry?.status || (rec.schemaVersion === 1 ? 'LEGACY' : 'NOT_RUN');
  const detailColor =
    completeness === 'PASS' && (!reporting || reporting.status === 'PASS' || reporting.status === 'NOT_RUN') ? '#22c55e' : '#f59e0b';
  const businessSections = Object.keys(reporting?.tables || {})
    .map(
      (key) =>
        `<section class="panel"><h3>${esc(reporting?.tables[key]?.title || key)}</h3><p class="muted">${esc(reporting?.tables[key]?.description || '')}</p><div id="business-${esc(key)}"></div></section>`
    )
    .join('');
  return `<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${esc(m.project)} ${esc(m.runId)} ${esc(verdict)}</title>
<style>
:root{color-scheme:dark;--bg:#08111f;--panel:#111d2e;--line:#29384c;--text:#e8eef7;--muted:#9aabc0;--accent:#60a5fa}*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--text);font:14px/1.45 system-ui,Segoe UI,Arial,sans-serif}header{padding:20px 24px;border-bottom:1px solid var(--line);position:sticky;top:0;background:#08111ff2;backdrop-filter:blur(8px);z-index:5}.top{display:flex;align-items:center;gap:12px;flex-wrap:wrap}h1{font-size:21px;margin:0}h2{font-size:20px;margin:0 0 16px}h3{font-size:16px;margin:0 0 8px}.badge{padding:5px 11px;border-radius:999px;font-weight:800;color:#06101c;background:${color}}.detail{background:${detailColor}}nav{display:flex;gap:6px;overflow:auto;padding:10px 24px;border-bottom:1px solid var(--line)}nav button{background:transparent;color:var(--muted);border:0;padding:9px 12px;border-radius:7px;cursor:pointer;white-space:nowrap}nav button.active{background:#1e3350;color:#fff}main{padding:22px 24px;max-width:1600px;margin:auto}.tab{display:none}.tab.active{display:block}.cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(175px,1fr));gap:10px;margin:12px 0 20px}.card,.panel{background:var(--panel);border:1px solid var(--line);border-radius:10px;padding:14px}.card strong{display:block;font-size:22px;margin-top:4px}.muted{color:var(--muted)}.reason{border-left:4px solid ${color};padding:8px 12px;background:#0d1929;margin:6px 0}.table-wrap{overflow:auto;max-height:620px;border:1px solid var(--line);border-radius:8px}table{border-collapse:collapse;width:100%}th,td{border-bottom:1px solid var(--line);padding:7px 9px;text-align:left;white-space:nowrap}th{position:sticky;top:0;background:#1a2a40;z-index:1}tr:nth-child(even){background:#0d1929}input,select{background:#0a1524;color:#fff;border:1px solid var(--line);border-radius:6px;padding:8px}.tools{display:flex;gap:8px;align-items:center;flex-wrap:wrap;margin:8px 0}.pager button{background:#1e3350;color:#fff;border:0;border-radius:5px;padding:6px 10px;margin-right:5px;cursor:pointer}canvas{width:100%;height:260px;background:#0a1524;border-radius:8px}pre{white-space:pre-wrap;word-break:break-word;background:#0a1524;padding:12px;border-radius:8px;max-height:520px;overflow:auto}a{color:#93c5fd}.count{font-variant-numeric:tabular-nums}@media(max-width:700px){header,main,nav{padding-left:12px;padding-right:12px}}
</style></head><body>
<header><div class="top"><h1>${esc(m.project)} · ${esc(m.env)} · ${esc(m.level)}</h1><span class="badge">${esc(verdict)}</span><span class="badge detail">DETAIL ${esc(completeness)}</span></div><div class="muted">run ${esc(m.runId)} · ${esc(m.window?.start || 'NA')} → ${esc(m.window?.end || 'NA')}</div></header>
<nav>${['overview', 'timeline', 'requests', 'business', 'correctness', 'configuration'].map((x, i) => `<button data-tab="${x}" class="${i === 0 ? 'active' : ''}">${x[0]?.toUpperCase()}${x.slice(1)}</button>`).join('')}</nav><main>
<section id="overview" class="tab active"><h2>Overview</h2>
<div class="cards"><div class="card">Verdict<strong>${esc(verdict)}</strong></div><div class="card">HTTP requests<strong>${esc(rec.load.httpRequests ?? 'NA')}</strong></div><div class="card">Captured requests<strong>${esc(telemetry?.requestCount ?? 'NA')}</strong></div><div class="card">Business events<strong>${esc(telemetry?.businessEventCount ?? 'NA')}</strong></div><div class="card">Unexpected<strong>${pct(rec.load.rates.unexpected_response)}</strong></div><div class="card">Flow success<strong>${pct(rec.load.rates.flow_success)}</strong></div><div class="card">Dropped iterations<strong>${esc(rec.load.droppedIterations)}</strong></div><div class="card">Generator CPU p90<strong>${esc(rec.generator.cpuP90 ?? 'NA')}%</strong></div></div>
${rec.verdict.reasons.length ? rec.verdict.reasons.map((r) => `<div class="reason">${esc(r)}</div>`).join('') : '<p>All criteria met.</p>'}
<div class="panel"><h3>Telemetry integrity</h3><p>Status: <strong>${esc(completeness)}</strong>; expected ${esc(telemetry?.expectedRequestCount ?? 'NA')} requests, captured ${esc(telemetry?.requestCount ?? 'NA')}; business events ${esc(telemetry?.businessEventCount ?? 'NA')} / ${esc(telemetry?.expectedBusinessEventCount ?? 'NA')}; malformed ${esc(telemetry?.malformedLines ?? 'NA')}, invalid ${esc(telemetry?.invalidRows ?? 'NA')}. ${telemetry?.error ? esc(telemetry.error) : ''}</p><p>Project reporting: <strong>${esc(reporting?.status ?? 'NOT_RUN')}</strong> ${reporting?.error ? esc(reporting.error) : ''}</p></div>
<div class="panel"><h3>Endpoint health</h3>${table(['service', 'method', 'route', 'step', 'requests', 'unexpected', 'p50', 'p95', 'max', 'statuses'], endpointRows)}</div>
<div class="panel"><h3>Artifacts</h3>${artifactLinks(rec)}</div></section>
<section id="timeline" class="tab"><h2>Timeline</h2><p class="muted">Aligned request volume, unexpected responses, response-time p95 and project event volume. Bucket width is recorded per point.</p><canvas id="timeline-chart" width="1400" height="280"></canvas><div id="timeline-table"></div></section>
<section id="requests" class="tab"><h2>Requests</h2><p class="muted">Exact captured rows shown ${esc(telemetry?.requestSamples.length ?? 0)} / ${esc(telemetry?.requestCount ?? 0)}. ${telemetry?.requestSamplesTruncated ? `Full data: ${esc(telemetry?.exports?.requests?.file || 'requests.csv.gz')}.` : 'All rows fit in the browser table.'}</p><div id="request-table"></div></section>
<section id="business" class="tab"><h2>Business data</h2><div class="panel"><h3>Client business events</h3><p class="muted">Generic event envelope; event names and fields are supplied by the project.</p><div id="event-table"></div></div>${businessSections || '<p class="muted">This project supplied no business tables.</p>'}</section>
<section id="correctness" class="tab"><h2>Correctness (${esc(rec.correctness.status)})</h2>${rec.correctness.error ? `<p>${esc(rec.correctness.error)}</p>` : ''}${table(
    ['check', 'status', 'message'],
    rec.correctness.results.map((r) => [r.id, r.status, r.message])
  )}<div class="panel"><h3>Failure samples</h3>${table(
    ['flow', 'step', 'request', 'status', 'server cid', 'request id', 'message'],
    rec.failures.map((f) => [f.flow, f.step, `${f.method} ${f.path}`, f.status, f.cid, f.rid, f.message])
  )}</div></section>
<section id="configuration" class="tab"><h2>Configuration</h2><div class="panel"><h3>Load</h3>${table(
    ['rate', 'value'],
    Object.entries(rec.load.rates).map(([k, v]) => [k, pct(v)])
  )}${table(['counter', 'count'], [...Object.entries(rec.load.counters), ['dropped_iterations', rec.load.droppedIterations]])}</div><div class="panel"><h3>Step latency</h3>${table(['step', 'count', 'p50', 'p95', 'p99', 'max', 'threshold'], [...steps, ...trends])}</div><div class="panel"><h3>Flows</h3>${table(['flow', 'success', 'failures'], flows)}</div><div class="panel"><h3>Gates</h3>${table(
    ['gate', 'level', 'message'],
    rec.gates.map((g) => [g.id, g.level, g.msg.split('\n')[0]])
  )}</div><div class="panel"><h3>Preflight</h3><pre>${esc(rec.preflight.summary.join('\n'))}</pre></div><div class="panel"><h3>Run metadata</h3><pre>${esc(JSON.stringify(m, null, 2))}</pre></div></section>
</main><script>
const DATA=${scriptJson(reportData)};
const PAGE=100;
function text(v){return v===null||v===undefined?'NA':typeof v==='object'?JSON.stringify(v):String(v)}
function dataTable(rootId,columns,rows){const root=document.getElementById(rootId);if(!root)return;let page=0,filtered=rows;const tools=document.createElement('div');tools.className='tools';const input=document.createElement('input');input.placeholder='Search all columns';const count=document.createElement('span');count.className='muted count';tools.append(input,count);const wrap=document.createElement('div');wrap.className='table-wrap';const table=document.createElement('table');const thead=document.createElement('thead'),hr=document.createElement('tr');for(const c of columns){const th=document.createElement('th');th.textContent=c.label||c.key;hr.append(th)}thead.append(hr);const tbody=document.createElement('tbody');table.append(thead,tbody);wrap.append(table);const pager=document.createElement('div');pager.className='tools pager';const prev=document.createElement('button'),next=document.createElement('button');prev.textContent='Previous';next.textContent='Next';pager.append(prev,next);root.append(tools,wrap,pager);function render(){tbody.replaceChildren();const start=page*PAGE,end=Math.min(filtered.length,start+PAGE);for(const row of filtered.slice(start,end)){const tr=document.createElement('tr');for(const c of columns){const td=document.createElement('td');td.textContent=text(row[c.key]);tr.append(td)}tbody.append(tr)}count.textContent=(start+1)+'-'+end+' of '+filtered.length;prev.disabled=page===0;next.disabled=end>=filtered.length}input.addEventListener('input',()=>{const q=input.value.toLowerCase();filtered=q?rows.filter(r=>columns.some(c=>text(r[c.key]).toLowerCase().includes(q))):rows;page=0;render()});prev.onclick=()=>{page=Math.max(0,page-1);render()};next.onclick=()=>{if((page+1)*PAGE<filtered.length)page++;render()};render()}
for(const b of document.querySelectorAll('nav button'))b.addEventListener('click',()=>{document.querySelectorAll('nav button').forEach(x=>x.classList.remove('active'));document.querySelectorAll('.tab').forEach(x=>x.classList.remove('active'));b.classList.add('active');document.getElementById(b.dataset.tab).classList.add('active');if(b.dataset.tab==='timeline')drawTimeline()});
const REQUEST_COLS=['time','service','method','endpoint','step','flow','scenario','status','expected','responseMs','waitingMs','blockedMs','context','rid','cid','error'].map(key=>({key,label:key}));
dataTable('request-table',REQUEST_COLS,DATA.requests);dataTable('event-table',['time','type','flow','scenario','iteration','vu','fields'].map(key=>({key,label:key})),DATA.events);
for(const [key,t] of Object.entries(DATA.businessTables)){const cols=t.columns.map(key=>({key,label:key}));dataTable('business-'+key,cols,t.rows);const root=document.getElementById('business-'+key);const p=document.createElement('p');p.className='muted';p.textContent='Showing '+t.rows.length+' / '+t.rowCount+'. Full CSV: '+t.artifact;root.prepend(p)}
dataTable('timeline-table',['at','seconds','requests','unexpected','p50','p95','events'].map(key=>({key,label:key})),DATA.timeline);
let drawn=false;function drawTimeline(){if(drawn||!DATA.timeline.length)return;drawn=true;const c=document.getElementById('timeline-chart'),x=c.getContext('2d'),w=c.width,h=c.height,p=35;const maxReq=Math.max(...DATA.timeline.map(v=>v.requests),1),maxP=Math.max(...DATA.timeline.map(v=>v.p95||0),1);x.strokeStyle='#334155';x.strokeRect(p,10,w-p-10,h-p);function line(key,max,color){x.beginPath();DATA.timeline.forEach((v,i)=>{const px=p+i*(w-p-10)/Math.max(1,DATA.timeline.length-1),py=h-p-(Number(v[key]||0)/max)*(h-p-15);i?x.lineTo(px,py):x.moveTo(px,py)});x.strokeStyle=color;x.lineWidth=2;x.stroke()}line('requests',maxReq,'#60a5fa');line('unexpected',maxReq,'#ef4444');line('p95',maxP,'#f59e0b');x.fillStyle='#9aabc0';x.fillText('requests blue · unexpected red · p95 amber',p,275)}
</script></body></html>`;
}
