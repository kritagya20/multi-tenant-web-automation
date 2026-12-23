package com.web.automation.api.security;

import com.web.automation.api.client.ApiClient;
import com.web.automation.api.endpoint.EndpointContract;
import com.web.automation.api.http.HttpMethod;
import com.web.automation.api.request.ApiRequest;
import com.web.automation.api.security.attack.SecurityAttack;
import com.web.automation.api.validator.ApiValidator;
import com.web.automation.api.validator.ValidationRule;
import com.web.automation.utils.logger.LoggerUtils;
import io.restassured.response.Response;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generic security checks of one endpoint. Read-only checks send only the endpoint's GET requests; checks that send
 * write methods are separate methods, so a caller can never change data by accident. Every check sends real requests
 * through the given client (logged and reported like any call) and fails with all violations at the end.
 */
public final class SecurityScanner {

    private static final String MALFORMED_JSON = "{invalid-json-body";

    private SecurityScanner() {
    }

    /**
     * Read-only scan: when the endpoint requires authentication, every GET it allows must be refused without credentials.
     * Endpoints without GET are reported as skipped. Path parameters are filled from {@code pathParams}.
     */
    public static void scanReadOnly(ApiClient client, EndpointContract endpoint, Map<String, ?> pathParams) {
        if (!endpoint.allowedMethods().contains(HttpMethod.GET)) {
            LoggerUtils.warn("Read-only security scan skipped for " + endpoint.path() + ": it has no GET method.");
            return;
        }
        List<String> failures = new ArrayList<>();
        if (endpoint.authenticationRequired()) {
            check(failures, "GET without credentials", client.send(request(endpoint, HttpMethod.GET, pathParams).withoutAuth().build()),
                    SecurityRules.unauthenticated());
        }
        finish(endpoint, "read-only", failures);
    }

    /**
     * Write scan: every write method the endpoint allows is sent once without credentials and once with a malformed JSON
     * body; both must be refused. A broken backend may still accept the request, so use it only where writes are allowed.
     */
    public static void scanWrites(ApiClient client, EndpointContract endpoint, Map<String, ?> pathParams) {
        List<String> failures = new ArrayList<>();
        for (HttpMethod method : endpoint.allowedMethods()) {
            if (!method.changesState()) {
                continue;
            }
            if (endpoint.authenticationRequired()) {
                ApiRequest.Builder anonymous = request(endpoint, method, pathParams).withoutAuth();
                if (method.hasBody()) {
                    anonymous.body(Map.of());
                }
                check(failures, method + " without credentials", client.send(anonymous.build()), SecurityRules.unauthenticated());
            }
            if (method.hasBody()) {
                check(failures, method + " with malformed JSON", client.send(request(endpoint, method, pathParams).body(MALFORMED_JSON).build()),
                        SecurityRules.malformedBody());
            }
        }
        finish(endpoint, "write", failures);
    }

    /**
     * Sends every method the endpoint does NOT declare (writes carry {@code payload}) and expects each to be refused.
     * Sends write methods, so the same care as {@link #scanWrites} applies.
     */
    public static void scanMethodTampering(ApiClient client, EndpointContract endpoint, Map<String, ?> pathParams, Object payload) {
        List<String> failures = new ArrayList<>();
        for (HttpMethod method : HttpMethod.values()) {
            if (endpoint.allowedMethods().contains(method)) {
                continue;
            }
            ApiRequest.Builder request = request(endpoint, method, pathParams).outsideContract();
            if (method.hasBody() && payload != null) {
                request.body(payload);
            }
            check(failures, method + " (not allowed)", client.send(request.build()), SecurityRules.methodTampering());
        }
        finish(endpoint, "method-tampering", failures);
    }

    // A copy of the payload with one field set to the attack text, for injection tests of a single field
    public static Map<String, Object> inject(Map<String, Object> payload, String field, SecurityAttack attack) {
        Map<String, Object> modified = new LinkedHashMap<>(payload);
        modified.put(field, attack.payload());
        return modified;
    }

    private static ApiRequest.Builder request(EndpointContract endpoint, HttpMethod method, Map<String, ?> pathParams) {
        ApiRequest.Builder builder = ApiRequest.of(endpoint, method);
        pathParams.forEach(builder::pathParam);
        return builder;
    }

    private static void check(List<String> failures, String what, Response response, ValidationRule rule) {
        try {
            ApiValidator.validate(response, rule);
        } catch (AssertionError e) {
            failures.add(what + ": " + e.getMessage());
        }
    }

    private static void finish(EndpointContract endpoint, String scan, List<String> failures) {
        if (!failures.isEmpty()) {
            throw new AssertionError("Security " + scan + " scan of " + endpoint.path() + " found " + failures.size() + " problem(s):\n"
                    + String.join("\n", failures));
        }
        LoggerUtils.pass("Security " + scan + " scan of " + endpoint.path() + " passed");
    }
}
