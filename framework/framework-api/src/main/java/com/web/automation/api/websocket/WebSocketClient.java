package com.web.automation.api.websocket;

import com.web.automation.api.capture.ApiCall;
import com.web.automation.api.capture.ApiCallLog;
import com.web.automation.api.capture.Redaction;
import com.web.automation.api.client.ApiSettings;
import com.web.automation.api.http.ApiConnectionException;
import com.web.automation.api.http.HttpMethod;
import com.web.automation.core.config.Config;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.core.execution.TestIdContext;
import com.web.automation.utils.logger.LoggerUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletionException;

/**
 * Opens WebSockets to a configured service, on the JDK's own client. The address is the service's base URL
 * ({@code api.services.<name>.baseUrl}) with http read as ws and https as wss, and the limits are those of the REST
 * client ({@link ApiSettings}). Every handshake is recorded in {@link ApiCallLog}, opened or refused, so it is in the
 * report next to the REST calls.
 */
public final class WebSocketClient {

    // The status of a handshake that opened a WebSocket
    public static final int SWITCHING_PROTOCOLS = 101;

    private final Config config;
    private final ApiSettings settings;
    private final HttpClient http;

    public WebSocketClient(Config config) {
        this.config = Objects.requireNonNull(config, "config");
        this.settings = ApiSettings.from(config);
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(settings.connectTimeoutMs())).build();
    }

    // A client for the run bound to the calling thread
    public static WebSocketClient forCurrentRun() {
        return new WebSocketClient(RunContextHolder.current().config());
    }

    // Opens the connection; throws WebSocketRefusedException when the server answers with an HTTP status instead
    public WebSocketSession connect(WebSocketRequest request) {
        URI address = address(request.service().resolve(config).baseUrl(), request.path());
        WebSocket.Builder builder = http.newWebSocketBuilder().connectTimeout(Duration.ofMillis(settings.connectTimeoutMs()));
        request.headers().forEach(builder::header);

        WebSocketInbox inbox = new WebSocketInbox();
        Instant startedAt = Instant.now();
        try {
            WebSocket webSocket = builder.buildAsync(address, inbox).join();
            record(request, address, startedAt, SWITCHING_PROTOCOLS, null);
            return new WebSocketSession(webSocket, inbox, Duration.ofMillis(settings.readTimeoutMs()), request.maskedFields());
        } catch (CompletionException e) {
            if (e.getCause() instanceof WebSocketHandshakeException refused) {
                int status = refused.getResponse().statusCode();
                record(request, address, startedAt, status, null);
                throw new WebSocketRefusedException(Redaction.url(address.toString()), status, refused);
            }
            record(request, address, startedAt, 0, String.valueOf(e.getCause()));
            throw new ApiConnectionException("No answer from WebSocket " + Redaction.url(address.toString()) + ": " + e.getCause(), e.getCause());
        }
    }

    // The status the server answers the handshake with: 101 when it opens (closed again at once), else the refusal
    public int handshakeStatus(WebSocketRequest request) {
        try (WebSocketSession ignored = connect(request)) {
            return SWITCHING_PROTOCOLS;
        } catch (WebSocketRefusedException refused) {
            return refused.statusCode();
        }
    }

    // The ws or wss address of a path below an http or https base URL
    static URI address(String baseUrl, String path) {
        URI http = URI.create(baseUrl.replaceAll("/+$", "") + path);
        String scheme = switch (String.valueOf(http.getScheme())) {
            case "http", "ws" -> "ws";
            case "https", "wss" -> "wss";
            default -> throw new IllegalArgumentException("Base URL '" + baseUrl + "' must start with http or https to open a WebSocket");
        };
        return URI.create(scheme + http.toString().substring(http.getScheme().length()));
    }

    private static void record(WebSocketRequest request, URI address, Instant startedAt, int status, String failure) {
        long durationMs = Duration.between(startedAt, Instant.now()).toMillis();
        String url = Redaction.url(address.toString());
        LoggerUtils.info("WebSocket " + url + " " + Redaction.headers(request.headers())
                + (failure == null ? " answered HTTP " + status : " failed: " + failure) + " after " + durationMs + " ms");
        ApiCallLog.record(new ApiCall(TestIdContext.get(), startedAt, HttpMethod.GET, request.service().serviceName(), request.path(), url,
                Redaction.headers(request.headers()), null, status, Map.of(), null, null, durationMs, null, false, failure));
    }
}
