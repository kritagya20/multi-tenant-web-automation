package com.web.automation.api.client;

import com.web.automation.api.auth.ApiAuthProvider;
import com.web.automation.api.capture.CaptureFilter;
import com.web.automation.api.http.StandardHeaders;
import com.web.automation.api.request.ApiRequest;
import com.web.automation.api.security.ResponseLeakCheck;
import com.web.automation.core.config.Config;
import com.web.automation.core.config.model.ServiceEndpoint;
import com.web.automation.core.context.RunContextHolder;
import io.restassured.RestAssured;
import io.restassured.config.EncoderConfig;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.Method;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The REST client of the framework, built on rest-assured. Resolves the endpoint's service base URL from the run
 * configuration, adds the framework headers ({@code Accept}, a new {@code X-Correlation-Id} per call), then the auth
 * provider's headers, then the request's own headers. Every call goes through {@link CaptureFilter} and, when enabled,
 * {@link ResponseLeakCheck}.
 *
 * <p>Immutable and thread-safe: no global rest-assured state is changed, every call builds its own specification.</p>
 */
public final class RestApiClient implements ApiClient {

    // Apache HttpClient 4 parameter names used by rest-assured's HttpClientConfig
    private static final String CONNECTION_TIMEOUT = "http.connection.timeout";
    private static final String SOCKET_TIMEOUT = "http.socket.timeout";

    private final Config config;
    private final ApiSettings settings;
    private final ApiAuthProvider auth;
    private final RestAssuredConfig restAssuredConfig;

    public RestApiClient(Config config, ApiAuthProvider auth) {
        this.config = Objects.requireNonNull(config, "config");
        this.auth = Objects.requireNonNull(auth, "auth provider (use ApiAuthProvider.NONE for none)");
        this.settings = ApiSettings.from(config);
        this.restAssuredConfig = RestAssuredConfig.config()
                .httpClient(HttpClientConfig.httpClientConfig()
                        .setParam(CONNECTION_TIMEOUT, settings.connectTimeoutMs())
                        .setParam(SOCKET_TIMEOUT, settings.readTimeoutMs()))
                // Send Content-Type exactly as given: some backends reject "application/json; charset=ISO-8859-1"
                .encoderConfig(EncoderConfig.encoderConfig().appendDefaultContentCharsetToContentTypeIfUndefined(false));
    }

    // A client for the run bound to the calling thread
    public static RestApiClient forCurrentRun(ApiAuthProvider auth) {
        return new RestApiClient(RunContextHolder.current().config(), auth);
    }

    // The same client with other credentials, e.g. a second user for an access-control test
    public RestApiClient withAuth(ApiAuthProvider otherAuth) {
        return new RestApiClient(config, otherAuth);
    }

    public ApiSettings settings() {
        return settings;
    }

    @Override
    public Response send(ApiRequest request) {
        ServiceEndpoint service = request.endpoint().service().resolve(config);
        String correlationId = UUID.randomUUID().toString();
        Map<String, String> headers = headers(request, correlationId);
        String contentType = removeIgnoringCase(headers, StandardHeaders.CONTENT_TYPE);

        RequestSpecification spec = RestAssured.given()
                .config(restAssuredConfig)
                .baseUri(service.baseUrl())
                .urlEncodingEnabled(true)
                .headers(headers)
                .filter(new CaptureFilter(request, service.name(), correlationId));
        if (request.body().isPresent()) {
            spec.contentType(contentType != null ? contentType : StandardHeaders.JSON);
            spec.body(request.body().get());
        } else if (contentType != null) {
            spec.contentType(contentType);
        }
        if (!request.pathParams().isEmpty()) {
            spec.pathParams(request.pathParams());
        }
        if (!request.queryParams().isEmpty()) {
            spec.queryParams(request.queryParams());
        }

        Response response = spec.request(Method.valueOf(request.method().name()), request.endpoint().path());
        if (settings.responseLeakCheck()) {
            ResponseLeakCheck.verify(request.toString(), response.getStatusCode(), response.asString());
        }
        return response;
    }

    // Framework headers, then auth headers, then the request's headers (later wins, names compared ignoring case), minus removed ones
    Map<String, String> headers(ApiRequest request, String correlationId) {
        Map<String, String> headers = new LinkedHashMap<>();
        putReplacing(headers, StandardHeaders.ACCEPT, StandardHeaders.JSON);
        putReplacing(headers, StandardHeaders.CORRELATION_ID, correlationId);
        Map<String, String> authHeaders = auth.headers(request);
        if (authHeaders == null) {
            throw new IllegalStateException(auth.getClass().getName() + " returned null headers for " + request);
        }
        authHeaders.forEach((name, value) -> putReplacing(headers, name, value));
        request.headers().forEach((name, value) -> putReplacing(headers, name, value));
        headers.keySet().removeIf(name -> request.removedHeaders().contains(name.toLowerCase(Locale.ROOT)));
        return headers;
    }

    private static void putReplacing(Map<String, String> headers, String name, String value) {
        if (value == null) {
            throw new IllegalArgumentException("Header '" + name + "' has no value");
        }
        removeIgnoringCase(headers, name);
        headers.put(name, value);
    }

    // Removes the header whatever its case and returns its value, or null
    private static String removeIgnoringCase(Map<String, String> headers, String name) {
        String found = null;
        for (String existing : headers.keySet().toArray(new String[0])) {
            if (existing.equalsIgnoreCase(name)) {
                found = headers.remove(existing);
            }
        }
        return found;
    }
}
