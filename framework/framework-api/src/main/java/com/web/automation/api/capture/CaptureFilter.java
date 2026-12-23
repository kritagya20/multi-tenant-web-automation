package com.web.automation.api.capture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.web.automation.api.http.ApiConnectionException;
import com.web.automation.api.http.HttpMethod;
import com.web.automation.api.http.StandardHeaders;
import com.web.automation.api.request.ApiRequest;
import com.web.automation.core.execution.TestIdContext;
import com.web.automation.utils.logger.LoggerUtils;
import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.http.Header;
import io.restassured.http.Headers;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Rest-assured filter that logs and records exactly what went over the wire for one call: the final URL, every header
 * (redacted) and the serialized body. One instance per call. A call that fails without a response is recorded with
 * status 0 and the exception is rethrown unchanged.
 */
public final class CaptureFilter implements Filter {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final ApiRequest request;
    private final String serviceName;
    private final String sentCorrelationId;

    public CaptureFilter(ApiRequest request, String serviceName, String sentCorrelationId) {
        this.request = request;
        this.serviceName = serviceName;
        this.sentCorrelationId = sentCorrelationId;
    }

    @Override
    public Response filter(FilterableRequestSpecification requestSpec, FilterableResponseSpecification responseSpec, FilterContext context) {
        Instant startedAt = Instant.now();
        HttpMethod method = HttpMethod.valueOf(requestSpec.getMethod());
        String url = Redaction.url(requestSpec.getURI()); // as logged and recorded; rest-assured sends the real URI
        Map<String, String> sentHeaders = toMap(requestSpec.getHeaders());
        if (requestSpec.getContentType() != null && sentHeaders.keySet().stream().noneMatch(StandardHeaders.CONTENT_TYPE::equalsIgnoreCase)) {
            sentHeaders.put(StandardHeaders.CONTENT_TYPE, requestSpec.getContentType());
        }
        Map<String, String> requestHeaders = Redaction.headers(sentHeaders);
        String requestBody = Redaction.body(bodyText(requestSpec.getBody()));
        String testId = TestIdContext.get();

        LoggerUtils.infoBlock(method + " " + url, format(requestHeaders) + (requestBody == null ? "" : "\n\n" + requestBody));

        long start = System.nanoTime();
        Response response;
        try {
            response = context.next(requestSpec, responseSpec);
        } catch (Exception e) {
            // rest-assured rethrows transport errors (ConnectException, SocketTimeoutException) unchecked via Groovy
            long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            ApiCallLog.record(new ApiCall(testId, startedAt, method, serviceName, request.endpoint().path(), url, requestHeaders, requestBody,
                    0, Map.of(), null, null, durationMs, sentCorrelationId, request.authenticated(), e.toString()));
            LoggerUtils.warn("No response from " + method + " " + url + " after " + durationMs + " ms: " + e);
            if (e instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new ApiConnectionException("No response from " + method + " " + url + " after " + durationMs + " ms: " + e, e);
        }
        long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

        String rawBody = response.asString();
        JsonNode parsed = ResponseText.parse(rawBody);
        String correlationId = ResponseText.correlationId(parsed, response.getHeader(StandardHeaders.CORRELATION_ID), sentCorrelationId);
        String responseBody = Redaction.body(rawBody);
        ApiCall call = new ApiCall(testId, startedAt, method, serviceName, request.endpoint().path(), url, requestHeaders, requestBody,
                response.getStatusCode(), Redaction.headers(toMap(response.getHeaders())), responseBody, ResponseText.message(parsed),
                durationMs, correlationId, request.authenticated(), null);
        ApiCallLog.record(call);

        LoggerUtils.infoBlock(response.getStatusLine() + " | " + durationMs + " ms | correlation id " + correlationId,
                responseBody == null ? "" : responseBody);
        return response;
    }

    // Header name to value; a repeated header (e.g. Set-Cookie) keeps all values, comma-separated
    private static Map<String, String> toMap(Headers headers) {
        Map<String, String> map = new LinkedHashMap<>();
        for (Header header : headers) {
            map.merge(header.getName(), header.getValue(), (first, next) -> first + ", " + next);
        }
        return map;
    }

    // Rest-assured stores a body serialized already (String or bytes); anything else is written as JSON for the record
    private static String bodyText(Object body) {
        if (body == null) {
            return null;
        }
        if (body instanceof String text) {
            return text;
        }
        if (body instanceof byte[] bytes) {
            return new String(bytes, StandardCharsets.UTF_8);
        }
        try {
            return JSON.writeValueAsString(body);
        } catch (Exception e) {
            return String.valueOf(body);
        }
    }

    private static String format(Map<String, String> headers) {
        StringBuilder text = new StringBuilder();
        headers.forEach((name, value) -> text.append(text.length() == 0 ? "" : "\n").append(name).append(": ").append(value));
        return text.toString();
    }
}
