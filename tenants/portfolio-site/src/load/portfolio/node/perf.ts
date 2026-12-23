// The load CLI of the portfolio app: node node/perf.ts <command> --tenant portfolio-site --app portfolio --env local --profile site-visits

import { startCli } from '../../../../../../framework/framework-load/core/node/cli/run-cli.ts';
import adapter from './adapter.ts';

startCli(adapter);
