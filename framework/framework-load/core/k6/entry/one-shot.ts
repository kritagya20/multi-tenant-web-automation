// The shape of a one-shot k6 script (an admin tool, not a load run): one VU, one iteration, an ACTION chosen from the environment.

/** k6 options of a one-shot script: a single iteration of one VU that may take up to `maxDuration`. */
export function oneShotOptions(name: string, maxDuration: string) {
  return { scenarios: { [name]: { executor: 'shared-iterations', vus: 1, iterations: 1, maxDuration } }, thresholds: {} };
}

/** The ACTION of a one-shot script (lower case), which must be one of `allowed`; `fallback` when it is not set. */
export function readAction(allowed: string[], fallback: string): string {
  const action = (__ENV.ACTION || fallback).toLowerCase();
  if (!allowed.includes(action)) {
    const choices = allowed.length > 1 ? `${allowed.slice(0, -1).join(', ')} or ${allowed[allowed.length - 1]}` : allowed.join('');
    throw new Error(`ACTION must be ${choices} (got ${action})`);
  }
  return action;
}
