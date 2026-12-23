// Read-only database access (pattern P7). Three independent layers; the DB role must ALSO be SELECT-only:
//   1. assertReadOnlySql(): only one SELECT/WITH statement; DML/DDL/locking keywords are refused.
//   2. Every session runs SET SESSION CHARACTERISTICS AS TRANSACTION READ ONLY, and every query runs inside
//      BEGIN READ ONLY ... ROLLBACK, so Postgres itself rejects any write.
//   3. The connection role (PGUSER) is expected to be SELECT-only.
// Parameters are named (:name) and always bound, never concatenated.
import fs from 'node:fs';
import path from 'node:path';
import pg from 'pg';

// Removes -- and /* */ comments from SQL so keyword checks never see them.
function stripSqlComments(sql: string): string {
  return sql.replace(/\/\*[\s\S]*?\*\//g, ' ').replace(/--[^\n]*/g, ' ');
}

const FORBIDDEN =
  /\b(insert|update|delete|merge|upsert|truncate|drop|alter|create|grant|revoke|comment|vacuum|analyze|copy|call|do|lock|refresh|reindex|cluster|set|reset|begin|commit|rollback|savepoint|prepare|execute|listen|notify|security)\b/i;

// Throws unless the SQL is ONE select/with statement with no write, lock or transaction keyword.
export function assertReadOnlySql(sql: string, name: string): void {
  const body = stripSqlComments(sql)
    .replace(/'(?:[^']|'')*'/g, "''")
    .trim()
    .replace(/;\s*$/, '');
  if (!/^(select|with)\b/i.test(body)) throw new Error(`${name}: only SELECT/WITH statements are allowed`);
  if (body.includes(';')) throw new Error(`${name}: multiple statements are not allowed`);
  const hit = FORBIDDEN.exec(body);
  if (hit) throw new Error(`${name}: forbidden keyword "${hit[1]}" in a read-only query`);
  if (/\bfor\s+(update|share|no\s+key\s+update|key\s+share)\b/i.test(body)) throw new Error(`${name}: row locks are not allowed`);
}

/** A :name parameter (not the second colon of a ::type cast). Shared by bindNamed and sqlParameterNames. */
const NAMED_PARAMETER = /(?<!:):([a-zA-Z][a-zA-Z0-9_]*)/g;

/** The :name parameters bindNamed binds, in order of first use (gate G5 compares them with the Java binder's). */
export function sqlParameterNames(sql: string): string[] {
  const names: string[] = [];
  for (const m of stripSqlComments(sql).matchAll(NAMED_PARAMETER)) if (!names.includes(m[1] as string)) names.push(m[1] as string);
  return names;
}

/** :named -> $n positional. Unknown names are errors; repeated names share one slot. */
export function bindNamed(sql: string, params: Record<string, unknown>, name: string): { text: string; values: unknown[] } {
  const order: string[] = [];
  const text = stripSqlComments(sql).replace(NAMED_PARAMETER, (_m, key: string) => {
    if (!(key in params)) throw new Error(`${name}: parameter :${key} was not supplied`);
    let idx = order.indexOf(key);
    if (idx === -1) {
      order.push(key);
      idx = order.length - 1;
    }
    return `$${idx + 1}`;
  });
  return { text, values: order.map((k) => params[k]) };
}

export interface ReadOnlyDb {
  /** Runs a .sql file relative to the base directory given to openReadOnlyDb (the app module's queries folder). */
  query(file: string, params?: Record<string, unknown>): Promise<any[]>;
  queryText(sql: string, params?: Record<string, unknown>, name?: string): Promise<any[]>;
  close(): Promise<void>;
}

// Reads a .sql file (path relative to the queries folder) and checks it is read-only.
export function loadSql(baseDir: string, file: string): string {
  const full = path.join(baseDir, file);
  if (!fs.existsSync(full)) throw new Error(`Missing SQL file ${file}`);
  const sql = fs.readFileSync(full, 'utf8');
  assertReadOnlySql(sql, file);
  return sql;
}

// Applies session settings (name=value pairs) with bound set_config() calls, for row-level-security roles.
async function applySessionSettings(client: any, settings: Record<string, string>): Promise<void> {
  for (const [name, value] of Object.entries(settings)) await client.query('SELECT set_config($1, $2, false)', [name, value]);
}

/** Where a read-only session connects. The role must be SELECT-only (layer 3). */
export interface ReadOnlyConnection {
  host: string;
  port: number;
  database: string;
  user: string;
  password: string;
  /** Postgres session settings applied after connecting (e.g. app.tenant_id). */
  sessionSettings: Record<string, string>;
  ssl: boolean;
  /** Where the values came from, for error messages. */
  origin: string;
}

// Parses PGSESSION_SETTINGS (name=value;name=value)
function parseSessionSettings(text: string): Record<string, string> {
  const settings: Record<string, string> = {};
  for (const pair of text
    .split(/[;,]/)
    .map((s) => s.trim())
    .filter(Boolean)) {
    const eq = pair.indexOf('=');
    if (eq < 1) throw new Error(`PGSESSION_SETTINGS entry "${pair}" must be name=value`);
    settings[pair.slice(0, eq).trim()] = pair.slice(eq + 1).trim();
  }
  return settings;
}

/** The connection from the PG* environment variables (project config/.env). */
export function connectionFromEnv(): ReadOnlyConnection {
  for (const k of ['PGHOST', 'PGDATABASE', 'PGUSER', 'PGPASSWORD'])
    if (!process.env[k]) throw new Error(`${k} is not set (project config/.env).`);
  return {
    host: String(process.env.PGHOST),
    port: Number(process.env.PGPORT || 5432),
    database: String(process.env.PGDATABASE),
    user: String(process.env.PGUSER),
    password: String(process.env.PGPASSWORD),
    sessionSettings: parseSessionSettings(String(process.env.PGSESSION_SETTINGS || '')),
    ssl: (process.env.PGSSLMODE || 'require') !== 'disable',
    origin: 'PG* environment variables (config/.env)',
  };
}

/** The connection of the Java config's default database (databases.<databases.default>.*), so a load setup needs no PG* copy. */
export function connectionFromJavaConfig(values: Record<string, string>, runKey: string): ReadOnlyConnection {
  const name = values['databases.default'];
  if (!name) throw new Error(`${runKey}: databases.default is not configured in the Java config.`);
  const base = `databases.${name}.`;
  const need = (key: string) => {
    const value = values[base + key];
    if (!value) throw new Error(`${runKey}: ${base}${key} is not configured in the Java config.`);
    return value;
  };
  const settingsPrefix = `${base}sessionSettings.`;
  const sessionSettings: Record<string, string> = {};
  for (const [key, value] of Object.entries(values))
    if (key.startsWith(settingsPrefix)) sessionSettings[key.slice(settingsPrefix.length)] = value;
  return {
    host: need('host'),
    port: Number(need('port')),
    database: need('name'),
    user: need('user'),
    password: need('password'),
    sessionSettings,
    ssl: true,
    origin: `the Java config of ${runKey} (databases.${name})`,
  };
}

// Connects and proves the session is read-only, or refuses.
async function connectReadOnly(connection: ReadOnlyConnection): Promise<any> {
  const client = new pg.Client({
    host: connection.host,
    port: connection.port,
    database: connection.database,
    user: connection.user,
    password: connection.password,
    ssl: connection.ssl ? { rejectUnauthorized: true } : false,
    application_name: 'perf-platform-readonly',
    statement_timeout: 120000,
  });
  await client.connect();
  await client.query('SET SESSION CHARACTERISTICS AS TRANSACTION READ ONLY');
  await applySessionSettings(client, connection.sessionSettings);
  const ro = await client.query('SHOW transaction_read_only');
  if (!ro.rows.length || ro.rows[0].transaction_read_only !== 'on') {
    await client.end();
    throw new Error('Could not put the DB session into read-only mode - refusing to continue.');
  }
  return client;
}

// Connects to Postgres in a read-only session and returns query helpers; refuses if read-only cannot be proven.
// The connection defaults to the PG* environment variables.
export async function openReadOnlyDb(baseDir: string, connection: ReadOnlyConnection = connectionFromEnv()): Promise<ReadOnlyDb> {
  const client = await connectReadOnly(connection);
  const db: ReadOnlyDb = {
    // Runs a .sql file with named parameters inside a read-only transaction.
    async query(file, params) {
      return db.queryText(loadSql(baseDir, file), params, file);
    },
    // Runs inline SQL with named parameters inside a read-only transaction that is always rolled back.
    async queryText(sql, params, name = 'inline-sql') {
      assertReadOnlySql(sql, name);
      const { text, values } = bindNamed(sql, params || {}, name);
      await client.query('BEGIN READ ONLY');
      try {
        return (await client.query(text, values)).rows;
      } finally {
        await client.query('ROLLBACK');
      }
    },
    // Closes the database connection.
    async close() {
      await client.end();
    },
  };
  return db;
}
