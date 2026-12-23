// The exception that ends a flow on purpose: the journey cannot go on. Any other exception counts as a crash of the flow code.

export class FlowFailure extends Error {
  override readonly name = 'FlowFailure';
  /** Short snake_case reason, the tag of the flow_failure counter. */
  readonly reason: string;

  constructor(reason: string) {
    super(`flow failed: ${reason}`);
    this.reason = reason;
  }
}
