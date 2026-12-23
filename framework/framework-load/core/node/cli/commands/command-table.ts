// The list of perf commands: name -> handler, and whether the command needs a built plan (a level and its fixtures).

import type { Ctx } from '../../project/adapter-contract.ts';
import { compareCommand } from './compare.ts';
import { dataCommand } from './data.ts';
import { gatesCommand } from './gates.ts';
import { mockCommand } from './mock.ts';
import { planCommand } from './plan.ts';
import { poolsCommand } from './pools.ts';
import { reconcileCommand } from './reconcile.ts';
import { reportCommand } from './report.ts';
import { runCommand } from './run.ts';
import { sqlCommand } from './sql.ts';
import { standardsCommand } from './standards.ts';
import { suiteCommand } from './suite.ts';

export interface Command {
  needPlan: boolean;
  run(ctx: Ctx, sub?: string): Promise<number> | number;
}

export const COMMANDS: Record<string, Command> = {
  gates: { needPlan: false, run: gatesCommand },
  standards: { needPlan: false, run: standardsCommand },
  plan: { needPlan: true, run: planCommand },
  pools: { needPlan: true, run: poolsCommand },
  data: { needPlan: true, run: dataCommand },
  run: { needPlan: true, run: runCommand },
  suite: { needPlan: false, run: suiteCommand },
  reconcile: { needPlan: true, run: reconcileCommand },
  report: { needPlan: false, run: reportCommand },
  compare: { needPlan: false, run: compareCommand },
  mock: { needPlan: false, run: mockCommand },
  sql: { needPlan: true, run: sqlCommand },
};
