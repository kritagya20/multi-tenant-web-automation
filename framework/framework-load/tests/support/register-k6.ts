// Lets Node load k6 code in unit tests: every k6 module resolves to the stand-in, and __ENV exists. Loaded with node --import.

import { registerHooks } from 'node:module';

const STAND_IN = new URL('./k6-stand-in.ts', import.meta.url).href;

registerHooks({
  resolve: (specifier, context, nextResolve) =>
    specifier === 'k6' || specifier.startsWith('k6/') ? { url: STAND_IN, shortCircuit: true } : nextResolve(specifier, context),
});

Object.assign(globalThis, { __ENV: { LOG_MODE: 'quiet' } });
