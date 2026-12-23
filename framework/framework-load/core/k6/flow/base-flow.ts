// The base class of every flow. A flow writes its journey in execute(); this class names it in the log, records exactly one
// outcome per iteration and turns a crash into one failed iteration instead of a stopped VU.
//
//   export class CancelOrderFlow extends BaseFlow<ShopContext> {
//     readonly name = 'cancelOrder';
//     protected execute(): void {
//       const order = this.context.orders.createOrder();
//       this.require(order.ok, 'create_order');                              // the journey cannot go on without it
//       this.expect(this.context.orders.cancelOrder().ok, 'cancel_order');   // counted, and the journey goes on
//       this.think();
//     }
//   }

import type { Level } from '../../common/contracts/profile.ts';
import { reportFailure } from '../logging/failure-report.ts';
import { log, logProgress, setFlow, STEPS_LOGGED } from '../logging/log.ts';
import { beginTrail, iterationMs } from '../logging/trail.ts';
import { CORE } from '../reporting/core-metrics.ts';
import { FlowFailure } from './flow-failure.ts';
import { think } from './think-time.ts';

/** What every flow is given; an app adds its request classes and test data. */
export interface FlowContext {
  level: Pick<Level, 'thinkTimeSeconds'>;
}

export abstract class BaseFlow<Context extends FlowContext, SetupData = unknown> {
  /** The flow's name in the workload, the profile and the reports. */
  abstract readonly name: string;
  protected readonly context: Context;
  private failureReason: string | null = null;

  constructor(context: Context) {
    this.context = context;
  }

  /** The journey of one iteration; `data` is what the k6 setup() function returned. */
  protected abstract execute(data: SetupData): void;

  /** Runs one iteration and records its outcome. Never throws. */
  run(data: SetupData): void {
    this.failureReason = null;
    setFlow(this.name);
    beginTrail();
    log.flow(this.name);
    try {
      this.execute(data);
      this.recordOutcome(this.failureReason);
    } catch (error) {
      // An earlier expect() that failed is the first thing that went wrong, so it stays the reason
      if (error instanceof FlowFailure) this.recordOutcome(this.failureReason ?? error.reason);
      else this.recordOutcome('exception', error instanceof Error && error.message ? error.message : String(error));
    }
    logProgress();
  }

  /** The function k6 runs as a scenario: `export const cancelOrder = new CancelOrderFlow(context).toScenario();` */
  toScenario(): (data: SetupData) => void {
    return (data) => this.run(data);
  }

  /** Stops the journey as failed unless `ok`. */
  protected require(ok: boolean, reason: string): void {
    if (!ok) throw new FlowFailure(reason);
  }

  /** Fails the iteration unless `ok`, and lets the journey go on. The first reason is the one reported. */
  protected expect(ok: boolean, reason: string): void {
    if (!ok) this.failureReason ??= reason;
  }

  /** Pauses like a user would, for the think time of the level. */
  protected think(): void {
    think(this.context.level);
  }

  // Counts the iteration once, as a success or as a failure with its reason.
  private recordOutcome(reason: string | null, crash?: string): void {
    CORE.flowSuccess.add(reason === null, { flow: this.name });
    if (reason === null) {
      if (STEPS_LOGGED) log.pass(`completed in ${iterationMs()}ms`);
      return;
    }
    CORE.flowFailure.add(1, { flow: this.name, reason });
    reportFailure(this.name, reason, crash);
  }
}
