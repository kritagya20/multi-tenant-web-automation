// Run step 1: the pre-run gates. A failing gate stops the run before anything is sent.

import { printGates } from '../../gates/print-gates.ts';
import { runGates } from '../../gates/run-gates.ts';
import { printStep } from '../run-session.ts';
import type { RunSession } from '../run-session.ts';

// Runs and records the gates; returns false when one failed.
export function gatesStep(s: RunSession): boolean {
  printStep('Gates');
  s.rec.gates = runGates(s.ctx.adapter, {
    envName: s.ctx.envName,
    profileName: s.ctx.profileName,
    levelName: s.ctx.levelName,
  });
  return printGates(s.rec.gates);
}
