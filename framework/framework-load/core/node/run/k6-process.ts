// Starts k6, streams and logs its output and samples the load-generator CPU while it runs.

import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawn } from 'node:child_process';
import type { Ctx } from '../project/adapter-contract.ts';
import type { RunRecord } from '../record/run-record.ts';
import { ROOT } from '../infra/repo-root.ts';
import { exportsDir } from '../infra/java-exports-files.ts';

/** CPU busy % across all cores between two os.cpus() snapshots. */
function cpuBusy(a: os.CpuInfo[], b: os.CpuInfo[]): number {
  let idle = 0;
  let total = 0;
  b.forEach((c, i) => {
    const p = a[i] as os.CpuInfo;
    // Total CPU time of one core.
    const t = (x: os.CpuInfo) => x.times.user + x.times.nice + x.times.sys + x.times.idle + x.times.irq;
    idle += c.times.idle - p.times.idle;
    total += t(c) - t(p);
  });
  return total > 0 ? Math.round((1 - idle / total) * 1000) / 10 : 0;
}

// Starts k6 for a script, streams and logs its output, samples the laptop CPU and returns the exit code.
export async function runK6(
  ctx: Ctx,
  script: string,
  env: Record<string, string>,
  logFile: string | null,
  extraArgs: string[] = []
): Promise<{ exitCode: number; samples: RunRecord['generator']['samples'] }> {
  const samples: RunRecord['generator']['samples'] = [];
  const log = logFile ? fs.createWriteStream(logFile) : null;
  let prev = os.cpus();
  const timer = setInterval(() => {
    const now = os.cpus();
    samples.push({
      t: new Date().toISOString(),
      cpu: cpuBusy(prev, now),
      memUsedPct: Math.round((1 - os.freemem() / os.totalmem()) * 1000) / 10,
    });
    prev = now;
  }, 5000);
  // A project bound to the Java exports reads them in k6 init from EXPORTS_DIR (k6 cannot list folders itself)
  const binding = ctx.adapter.definition.javaExports;
  const exportsEnv: Record<string, string> = { EXPORTS_DIR: exportsDir(binding) };
  // k6 prints the message only: the k6 logger writes its own line format (core/k6/logging/log.ts)
  const args = extraArgs.includes('--log-format') ? extraArgs : [...extraArgs, '--log-format', 'raw'];
  const child = spawn('k6', ['run', ...args, path.join(ctx.adapter.dir, script)], {
    cwd: ROOT,
    env: { ...process.env, ...exportsEnv, ...env },
  });
  // Copies a chunk of k6 output to the screen and to the log file.
  const pipe = (chunk: Buffer, target: NodeJS.WriteStream) => {
    target.write(chunk);
    if (log) log.write(chunk);
  };
  child.stdout.on('data', (c: Buffer) => pipe(c, process.stdout));
  child.stderr.on('data', (c: Buffer) => pipe(c, process.stderr));
  const exitCode = await new Promise<number>((resolve) => {
    child.on('error', () => resolve(-1));
    child.on('close', (code) => resolve(code === null ? -1 : code));
  });
  clearInterval(timer);
  if (log) await new Promise((r) => log.end(r));
  return { exitCode, samples };
}
