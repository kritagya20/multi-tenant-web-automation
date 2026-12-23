# framework-api

Everything REST: describing an endpoint, building and sending a request, adding the tenant's credentials, recording
every call (masked) for the report, validating the answer, probing for security holes, and exporting the endpoint
contracts that the load tests read. It depends on `framework-core` and names no tenant; each tenant adds only its
login.

## Contents

1. [Packages](#1-packages)
2. [How a call travels](#2-how-a-call-travels)
3. [Describing an endpoint](#3-describing-an-endpoint)
4. [Building a request](#4-building-a-request)
5. [Credentials](#5-credentials)
6. [Validating the answer](#6-validating-the-answer)
7. [Security checks](#7-security-checks)
8. [What the report shows](#8-what-the-report-shows)
9. [Writing an API test](#9-writing-an-api-test)
10. [Contracts for load tests](#10-contracts-for-load-tests)
11. [Settings](#11-settings)
12. [WebSockets](#12-websockets)

## 1. Packages

All under `src/main/java/com/web/automation/api/`:

| Package | Holds |
|---|---|
| `setup/` | `ApiSetup`: the base class of every API test class (the block's `mode` must be `api`) |
| `endpoint/`, `service/` | `EndpointContract`, `MethodStatuses`, `PathTemplate`, `RateLimitProfile`; `ServiceRef` (a service's base URL from config) |
| `request/` | `ApiRequest`: one call (endpoint, method, path and query parameters, headers, body, auth) |
| `client/` | `ApiClient`, `RestApiClient` (rest-assured), `ApiSettings` |
| `auth/` | `ApiAuthProvider` (credential headers; each tenant implements its own login, for example `AcmeApiSession`) |
| `capture/` | `CaptureFilter`, `ApiCall`, `ApiCallLog`, `Redaction`, `CurlCommand` |
| `validator/` | `ApiValidator`, `ValidationRule`, `SchemaValidator` |
| `security/` | `SecurityScanner`, `SecurityRules`, `ResponseLeakCheck`, `attack/` payloads |
| `payload/` | `BasePayload`, `PayloadConverter` |
| `websocket/` | `WebSocketClient`, `WebSocketRequest`, `WebSocketSession`: open a WebSocket, send, wait for a message or a close code |
| `http/` | `HttpMethod`, `StatusCode`, `StandardHeaders`, `ApiConnectionException` |
| `report/` | `ApiEvidence` (calls in the report), `ApiWorkbook` (`ApiTrace.xlsx`) |
| `export/` | `ContractExporter`, `EndpointCatalog`, `QueryCatalog` |

## 2. How a call travels

```
test -> <Feature>ApiFlow -> ApiClient.send(ApiRequest)
          RestApiClient: base URL  = config api.services.<service>.baseUrl
                         headers   = Accept + a new X-Correlation-Id
                                     + ApiAuthProvider.headers(request)      (the tenant's login)
                                     + the request's own headers (they win), minus withoutHeader(...)
          CaptureFilter: logs the request, sends it, logs the response, records the call (masked)
          ResponseLeakCheck: fails on stack traces, exception names or server paths in a response
        <- the rest-assured Response, not yet validated: the flow validates it
```

A refused or timed-out call is recorded with status 0 and throws `ApiConnectionException`.

## 3. Describing an endpoint

Every endpoint is a constant of an enum that implements `EndpointContract`, in the app's `src/main/.../api/` (the load
tests read the same enums):

```java
public enum CartEndpoints implements EndpointContract {
    CART("/api/v1/cart", MethodStatuses.of(GET, 200)),
    CHECKOUT("/api/v1/cart/checkout", MethodStatuses.of(POST, 200, 201));

    public ServiceRef service() { return AcmeShopServices.SHOP; }      // which base URL
    public String path() { return path; }
}
```

Declare methods and their success statuses together with `MethodStatuses.of(GET, 200).and(DELETE, 200, 204)`, and
override `changesState(method)` for a read sent as `POST` (for example a lookup). A service is a constant of the app's
services enum (`AcmeShopServices.SHOP` reads `api.services.shop.baseUrl`).

## 4. Building a request

```java
ApiRequest request = ApiRequest.get(CartEndpoints.CART).query("page", 1).build();
```

`build()` fails before sending on a missing or unknown path parameter, a null value or a method the endpoint does not
declare. `outsideContract()` allows an undeclared method on purpose (security tests); `withoutAuth()` sends without
credentials; `header`, `withoutHeader`, `pathParam`, `queries` and `body` do what they say.

Request bodies extend `BasePayload<T>`: a field set to `null` is left out of the JSON, `putNull` sends an explicit
JSON `null`, `extra` adds a field the model does not have.

## 5. Credentials

A tenant implements `ApiAuthProvider`, for example an `AcmeApiSession` in package `com.web.automation.cross_platform` of `tenants/acme`:

```java
ApiClient client = RestApiClient.forCurrentRun(AcmeApiSession.login(userName, password));
```

The session logs in once and returns the headers each request needs (for example a bearer token, a device token or a
location header). Keep it immutable and thread safe, and never log secret values.

A login ends the same user's earlier session for that app, so an API suite and a UI suite must not run in parallel
with the same user.

## 6. Validating the answer

Each feature has a `<Feature>ApiValidator` that checks status, message and JSON schema, built from:

- `ApiValidator.validate(response, rule)` with a `ValidationRule` (`allowedStatusCodes`, `disallowedStatusCodes`,
  `requiredTexts`, `forbiddenTexts`, `maxResponseTimeMs`, ...);
- `SchemaValidator.validateResponse(response, "schemas/<feature>/<name>.json")`.

Schemas live in `src/test/resources/schemas/<feature>/`.

## 7. Security checks

| Method | Sends | Safe on a shared environment |
|---|---|---|
| `SecurityScanner.scanReadOnly(...)` | `GET` without and with bad credentials; anonymous calls must get 401 or 403 | yes |
| `SecurityScanner.scanWrites(...)`, `scanMethodTampering(...)` | write methods | only where writing is allowed |
| `SecurityScanner.inject(...)` | one field with an attack payload | depends on the endpoint |

Payloads (SQL, XSS, command, LDAP injection, path traversal) are in `security/attack/`; the expected outcome of each
probe is in `SecurityRules`.

## 8. What the report shows

- Each test's calls appear in its report entry: method, status, time, correlation id, masked request and response.
  Calls slower than `framework.slowApiThresholdMs` are marked slow.
- The suite writes `ApiTrace.xlsx` next to the report: one row per call, the test's verdict, a `CALL RESULT`
  (`ERROR` for an error response of a failed test, `SUSPECT` for the last call of a failed test without one) and a curl
  command for calls of failed tests. Replace the masked `****` values before running the curl.
- **Secrets never reach a log or a report.** Credential headers keep only their last four characters; fields named like a
  credential (`password`, `*_token`, `*key`, `*identifier`, `otp`) are masked in JSON, form bodies, text and URLs.
  The server always receives the real value.

## 9. Writing an API test

The tests of a feature sit at the root of its folder; the endpoint enum, the `<Feature>ApiFlow` and the
`<Feature>ApiValidator` are in its `pages/` subpackage, and the schema, test data and SQL are co-located with the UI
tests of the same feature:

```
tenants/<tenant>/
├─ src/main/java/com/web/automation/<app_module>/api/<App>Services.java   the app's services enum
├─ src/test/java/com/web/automation/<app_module>/api/<feature>/
│  ├─ <Feature>ApiTest.java          positive: calls, validation, database row match
│  ├─ <Feature>ApiSecurityTest.java  negative: security scan
│  └─ pages/
│     ├─ <Feature>Endpoints.java     the endpoint enum
│     ├─ <Feature>ApiFlow.java       one method per call: send, validate, return the data
│     └─ <Feature>ApiValidator.java  status, message and schema per call
└─ src/test/resources/
   ├─ schemas/<app>/<feature>/*.json
   ├─ testData/<app_module>/<feature>/<ClassName>.json
   └─ queries/<app>/<feature>/*.sql   read through <Feature>DatabaseService
```

A flow step sends one call, validates it and returns what the backend answered:

```java
public List<Map<String, Object>> list(Map<String, ?> query) {
    Response response = client.send(ApiRequest.get(FeatureEndpoints.LIST).queries(query).build());
    FeatureApiValidator.verifyListSuccess(response);
    return response.jsonPath().getList("data.items");
}
```

A login smoke test (for example `acme_shop/api/login/ShopLoginApiTest`) can log in with `AcmeApiSession.login(...)`
and read one endpoint with the session, sending the call directly rather than through a separate ApiFlow and validator.

The test class extends `ApiSetup`, reads `user` and `password` from the suite in `@BeforeClass`, builds the session and
client inside the `@Test`, reads every input from its JSON and checks the database through the feature's
`<Feature>DatabaseService`. The tests sit at the root of the feature folder; the endpoint enum, the ApiFlow and the validator are in its `pages/` subpackage. Its test id has type `AP` (for example `ACME-SHOP-LG-AP-001`). UI and API tests of one feature share the
feature name, the test data folder, the SQL and the database service.

## 10. Contracts for load tests

The load tests read hosts, endpoints and SQL parameters from files the Java side writes, so each fact exists in one
place. Header names and login rules are not exported: each app's load code (`src/load/k6/session/`) owns them, as its
Java tests own theirs. `perf.ps1` runs these exports for you; by hand:

```powershell
mvn -B -o -pl tenants/acme -am process-test-classes "-Pexport-config,export-contracts" "-Dframework.skipTests" "-Dexport.app=shop" "-Dexport.env=stage" "-Dexport.mode=api"
```

| File (`target/exports/`) | Content |
|---|---|
| `<tenant>-<app>-<env>/config.json` | the resolved configuration of one environment, **with secrets**; deleted by `perf.ps1` when the command ends |
| `contracts/endpoints.json` | every endpoint enum: service, path, parameters, auth, write flag, methods with their success statuses |
| `contracts/queries.json` | the `:name` parameters of every SQL file of the module |

A module opts in with `export.skip=false`, `export.tenant` and `export.app` in its pom. The config
export reads the secrets from the tenant folder (`tenants/<tenant>/.taf-secrets.yml`): `tenants/pom.xml` names that
file, because the export runs inside Maven's JVM, started from the repository root.

## 11. Settings

In `framework.yml`, overridable per app and environment: `framework.api.connectTimeoutMs` (15000),
`framework.api.readTimeoutMs` (30000), `framework.api.responseLeakCheck` (true), `framework.slowApiThresholdMs`.

## 12. WebSockets

`WebSocketClient` opens a connection to a configured service (`http` in the base URL is read as `ws`, `https` as `wss`)
with the time limits of section 11. A session belongs in a try-with-resources block:

```java
WebSocketRequest request = WebSocketRequest.to(AppServices.CHAT, "/ws").withHeader("Origin", "https://app.example.com");
try (WebSocketSession session = WebSocketClient.forCurrentRun().connect(request)) {
    session.send("{\"type\":\"hello\"}");
    String answer = session.awaitMessage();
    int closeCode = session.awaitCloseCode();
}
```

- `handshakeStatus(request)` returns the HTTP status of the opening: 101, or the refusal (403, 429).
- `awaitMessage` fails at once, naming the close code, when the connection ends first.
- `close()` drops the connection without a goodbye, like a lost network.
- Every handshake is in the report with the REST calls. Messages are logged with the same masking as REST bodies;
  `request.maskingField("code")` masks one more field, for a secret whose name does not say it is one.
