// Turns command-line words into positional words and --name value options.

export interface Args {
  _: string[];
  [flag: string]: string | boolean | string[];
}

// Turns command-line words into { _: positional words, name: value }; a flag without value becomes true.
export function parseArgs(argv: string[]): Args {
  const args: Args = { _: [] };
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i] as string;
    if (a.startsWith('--')) {
      const key = a.slice(2);
      const nextArg = argv[i + 1];
      if (nextArg === undefined || nextArg.startsWith('--')) args[key] = true;
      else {
        args[key] = nextArg;
        i++;
      }
    } else args._.push(a);
  }
  return args;
}

// Returns the value when it is text, otherwise undefined.
export const str = (v: unknown): string | undefined => (typeof v === 'string' ? v : undefined);
