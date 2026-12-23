package com.web.automation.ui.network;

import com.web.automation.ui.driver.DriverManager;
import com.web.automation.reporting.json.models.ApiModel;
import com.web.automation.utils.logger.LoggerUtils;
import lombok.Getter;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chromium.ChromiumDriver;

import java.time.Instant;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.web.automation.core.config.SecretText;
import com.web.automation.reporting.analytics.SlowApiThreshold;

/**
 * Cross-browser Network API Response Listener.
 * Uses native W3C JavaScript XHR/Fetch interception & Resource Timing API via JavascriptExecutor.
 * Captures structured ApiModel objects including HTTP status text & error payload messages.
 * Restricts logging to configurable NetworkLogType categories (defaults to API calls only: XHR & FETCH).
 * Provides thread-local cache clearing to ensure low memory footprint across large test suites.
 */
public class ApiResponseListener {

    private static final ThreadLocal<List<ApiModel>> threadApiLogs = ThreadLocal.withInitial(ArrayList::new);

    private static final ConcurrentLinkedQueue<ApiModel> globalApiLogQueue = new ConcurrentLinkedQueue<>();

    public static final String EXECUTION_TIMESTAMP = LocalTime.now().format(DateTimeFormatter.ofPattern("HH_mm_ss"));

    /** Longest browser response text kept per call in the report (only error/slow calls keep a body). */
    static final int MAX_BODY_CHARS = 1000;

    @Getter
    private static EnumSet<NetworkLogType> enabledTypes = NetworkLogType.parseConfig(
            System.getProperty("report.network.log.types", "API")
    );

    public static void setEnabledTypes(EnumSet<NetworkLogType> types) {
        if (types != null && !types.isEmpty()) {
            enabledTypes = EnumSet.copyOf(types);
        }
    }

    public static void enableType(NetworkLogType type) {
        if (type != null) {
            enabledTypes.add(type);
        }
    }

    public static void enableTypes(NetworkLogType... types) {
        if (types != null) {
            enabledTypes.addAll(Arrays.asList(types));
        }
    }

    private static final String INTERCEPTOR_SCRIPT = """
        if (!window.__apiInterceptorInjected) {
            window.__apiInterceptorInjected = true;
            window.__apiLogs = window.__apiLogs || [];
            window.__apiPending = window.__apiPending || 0;

            // Extracts the correlation id from a response BODY (JSON), trying common key spellings.
            // The backend returns it in the body (e.g. {"correlation_id":"..."}), not in headers.
            window.__readCorrId = function(bodyText) {
                try {
                    if (!bodyText) return '';
                    var m = String(bodyText).match(/"(correlation_id|correlationId|correlationID|trace_id|traceId|request_id|requestId)"\\s*:\\s*"([^"]+)"/);
                    return m ? m[2] : '';
                } catch(e){}
                return '';
            };

            if (window.fetch && !window.__origFetch) {
                window.__origFetch = window.fetch;
                window.fetch = function() {
                    var start = performance.now();
                    var args = arguments;
                    var url = '';
                    try {
                        if (typeof args[0] === 'string') url = args[0];
                        else if (args[0] && args[0].url) url = args[0].url;
                    } catch(e){}

                    var method = 'GET';
                    try {
                        if (args[1] && args[1].method) method = args[1].method;
                        else if (args[0] && args[0].method) method = args[0].method;
                    } catch(e){}

                    window.__apiPending = (window.__apiPending || 0) + 1;

                    return window.__origFetch.apply(this, args).then(function(res) {
                        var dur = performance.now() - start;
                        if (url) {
                            var status = res.status;
                            try {
                                var cloned = res.clone();
                                cloned.text().then(function(text) {
                                    var msg = (text && text.trim()) ? text.trim() : (status >= 400 ? 'HTTP Error ' + status : 'OK');
                                    var corrId = window.__readCorrId(text);
                                    window.__apiLogs.push({
                                        url: url, status: status,
                                        duration: Math.round(dur * 100) / 100,
                                        message: msg, type: 'Fetch', correlationId: corrId, ts: Date.now(), method: method
                                    });
                                    window.__apiPending = Math.max(0, (window.__apiPending || 1) - 1);
                                }).catch(function() {
                                    window.__apiLogs.push({
                                        url: url, status: status,
                                        duration: Math.round(dur * 100) / 100,
                                        message: status >= 400 ? 'HTTP Error ' + status : 'OK', type: 'Fetch', correlationId: '', ts: Date.now(), method: method
                                    });
                                    window.__apiPending = Math.max(0, (window.__apiPending || 1) - 1);
                                });
                            } catch(e) {
                                window.__apiLogs.push({
                                    url: url, status: status,
                                    duration: Math.round(dur * 100) / 100,
                                    message: status >= 400 ? 'HTTP Error ' + status : 'OK', type: 'Fetch', correlationId: ''
                                });
                                window.__apiPending = Math.max(0, (window.__apiPending || 1) - 1);
                            }
                        } else {
                            window.__apiPending = Math.max(0, (window.__apiPending || 1) - 1);
                        }
                        return res;
                    }).catch(function(err) {
                        var dur = performance.now() - start;
                        if (url) {
                            window.__apiLogs.push({
                                url: url, status: 0,
                                duration: Math.round(dur * 100) / 100,
                                message: err && err.message ? err.message : 'Network Failure',
                                type: 'Fetch', ts: Date.now(), method: method
                            });
                        }
                        window.__apiPending = Math.max(0, (window.__apiPending || 1) - 1);
                        throw err;
                    });
                };
            }

            if (window.XMLHttpRequest && !window.__origXhrOpen) {
                window.__origXhrOpen = XMLHttpRequest.prototype.open;
                window.__origXhrSend = XMLHttpRequest.prototype.send;

                XMLHttpRequest.prototype.open = function(method, url) {
                    this.__apiReqUrl = url;
                    this.__apiMethod = method;
                    this.__apiStartTime = performance.now();
                    return window.__origXhrOpen.apply(this, arguments);
                };
                XMLHttpRequest.prototype.send = function() {
                    var xhr = this;
                    window.__apiPending = (window.__apiPending || 0) + 1;
                    xhr.addEventListener('loadend', function() {
                        if (xhr.__apiReqUrl) {
                            var dur = performance.now() - (xhr.__apiStartTime || performance.now());
                            var bodyText = '';
                            try { bodyText = xhr.responseText || ''; } catch (e) {}
                            var msg = (bodyText && bodyText.trim()) ? bodyText.trim()
                                    : (xhr.status >= 400 ? 'HTTP Error ' + xhr.status
                                    : (xhr.status === 0 ? 'Network Error' : 'OK'));
                            var corrId = window.__readCorrId(bodyText);
                            window.__apiLogs.push({
                                url: xhr.__apiReqUrl, status: xhr.status,
                                duration: Math.round(dur * 100) / 100,
                                message: msg, type: 'XHR', correlationId: corrId, ts: Date.now(), method: xhr.__apiMethod || 'GET'
                            });
                        }
                        window.__apiPending = Math.max(0, (window.__apiPending || 1) - 1);
                    });
                    return window.__origXhrSend.apply(this, arguments);
                };
            }
        }
    """;

    private static final String PENDING_CHECK_SCRIPT = """
        return (window.__apiPending || 0);
    """;

    private static final String COLLECTOR_SCRIPT = """
        var results = [];
        var seenUrls = {};

        if (window.__apiLogs && window.__apiLogs.length > 0) {
            for (var i = 0; i < window.__apiLogs.length; i++) {
                var item = window.__apiLogs[i];
                results.push(item);
                if (item.url) seenUrls[item.url] = true;
            }
            window.__apiLogs = [];
        }

        if (window.performance && typeof window.performance.getEntriesByType === 'function') {
            var resources = window.performance.getEntriesByType('resource');
            var typeMap = {
                'beacon': 'Beacon',
                'script': 'Script',
                'link': 'CSS',
                'css': 'CSS',
                'img': 'Image',
                'image': 'Image',
                'font': 'Font',
                'subdocument': 'IFrame'
            };

            for (var j = 0; j < resources.length; j++) {
                var r = resources[j];
                var initType = (r.initiatorType || 'other').toLowerCase();
                if (initType === 'xmlhttprequest' || initType === 'fetch') {
                    continue;
                }
                if (r.name && !seenUrls[r.name]) {
                    var mappedType = typeMap[initType] || initType.toUpperCase();
                    results.push({
                        url: r.name,
                        status: 200,
                        duration: Math.round(r.duration * 100) / 100,
                        message: 'OK',
                        type: mappedType,
                        ts: Math.round((window.performance.timeOrigin || 0) + (r.responseEnd || r.startTime || 0))
                    });
                    seenUrls[r.name] = true;
                }
            }
        }

        return results;
    """;

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    public static void attach(WebDriver driver, String browserName) {
        if (driver == null) return;

        try {
            if (driver instanceof ChromeDriver chromeDriver) {
                try {
                    chromeDriver.executeCdpCommand("Page.addScriptToEvaluateOnNewDocument", Map.of("source", INTERCEPTOR_SCRIPT));
                } catch (Exception ignored) {}
            } else if (driver instanceof ChromiumDriver chromiumDriver) {
                try {
                    chromiumDriver.executeCdpCommand("Page.addScriptToEvaluateOnNewDocument", Map.of("source", INTERCEPTOR_SCRIPT));
                } catch (Exception ignored) {}
            }
            if (driver instanceof JavascriptExecutor js) {
                js.executeScript(INTERCEPTOR_SCRIPT);
                LoggerUtils.debugger("Native JS API Listener attached for " + browserName);
            }
        } catch (Exception e) {
            LoggerUtils.warn("Could not attach Native JS API Listener: " + e.getMessage());
        }
    }

    public static List<ApiModel> collectApiModels(WebDriver driver, String browserName) {
        List<ApiModel> collected = new ArrayList<>();
        if (driver == null) return collected;
        int slowThresholdMs = SlowApiThreshold.ms();

        try {
            if (driver instanceof JavascriptExecutor js) {
                long waitStart = System.currentTimeMillis();
                while (System.currentTimeMillis() - waitStart < 3000) {
                    try {
                        Object pending = js.executeScript(PENDING_CHECK_SCRIPT);
                        long pendingCount = pending instanceof Number ? ((Number) pending).longValue() : 0L;
                        if (pendingCount <= 0) break;
                        Thread.sleep(100);
                    } catch (Exception ignored) { break; }
                }

                Object obj = js.executeScript(COLLECTOR_SCRIPT);
                if (obj instanceof List<?> rawList) {
                    for (Object item : rawList) {
                        if (item instanceof Map<?, ?> entry) {
                            String url = String.valueOf(entry.get("url"));
                            if (url != null && !url.isBlank() && !"null".equalsIgnoreCase(url)) {
                                Object rawType = entry.get("type");
                                String typeStr = rawType != null ? String.valueOf(rawType) : "XHR";

                                NetworkLogType logType;
                                try {
                                    logType = NetworkLogType.valueOf(typeStr.toUpperCase());
                                } catch (Exception e) {
                                    logType = NetworkLogType.OTHER;
                                }

                                if (!enabledTypes.contains(logType)) {
                                    continue;
                                }

                                ApiModel model = new ApiModel();
                                model.url = SecretText.maskUrl(url);
                                model.browser = browserName;
                                try { model.statusCode = Integer.parseInt(String.valueOf(entry.get("status"))); } catch (Exception e) { model.statusCode = 200; }
                                try { model.durationMs = Double.parseDouble(String.valueOf(entry.get("duration"))); } catch (Exception e) { model.durationMs = 0.0; }
                                model.type = typeStr;
                                Object rawMsg = entry.get("message");
                                // Browser responses carry tokens and personal data: masked like the API capture, and capped
                                String fullMsg = rawMsg != null ? String.valueOf(rawMsg) : (model.statusCode >= 400 ? "HTTP Error " + model.statusCode : "OK");
                                model.isError = isErrorPayload(model.statusCode, fullMsg);
                                model.isSlow = model.durationMs > slowThresholdMs;
                                // Keep the full (masked, capped) body only for calls worth investigating — errors and slow
                                // calls. A normal successful call stores just a short status, which keeps the run JSON small.
                                model.responseMessage = (model.isError || model.isSlow)
                                        ? SecretText.truncate(SecretText.mask(fullMsg), MAX_BODY_CHARS)
                                        : (model.statusCode >= 400 ? "HTTP " + model.statusCode : "OK");
                                Object rawCorr = entry.get("correlationId");
                                String corr = rawCorr != null ? String.valueOf(rawCorr).trim() : "";
                                model.correlationId = (corr.isEmpty() || "null".equalsIgnoreCase(corr)) ? "-" : corr;
                                // Real completion time of the call (browser wall clock), so the report can place the
                                // call within the step it happened in. Falls back to now() for entries without a ts.
                                Object rawTs = entry.get("ts");
                                Instant callTime = null;
                                if (rawTs instanceof Number number) {
                                    callTime = Instant.ofEpochMilli(number.longValue());
                                } else if (rawTs != null) {
                                    try { callTime = Instant.ofEpochMilli(Long.parseLong(String.valueOf(rawTs).trim())); } catch (Exception ignored) {}
                                }
                                model.timestamp = callTime != null ? callTime : Instant.now();

                                // HTTP verb captured from the XHR/Fetch interceptor; null falls back to the call type in the report
                                Object rawMethod = entry.get("method");
                                String httpMethod = rawMethod != null ? String.valueOf(rawMethod).trim() : "";
                                model.method = (httpMethod.isEmpty() || "null".equalsIgnoreCase(httpMethod)) ? null : httpMethod.toUpperCase(Locale.ROOT);

                                collected.add(model);
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        if (!collected.isEmpty()) {
            threadApiLogs.get().addAll(collected);
        }
        return collected;
    }

    private static boolean isErrorPayload(int statusCode, String bodyText) {
        if (statusCode >= 400 || statusCode == 0) return true;
        if (bodyText == null || bodyText.isBlank()) return false;
        String trimmed = bodyText.trim();
        if ((trimmed.startsWith("{") && trimmed.endsWith("}")) || (trimmed.startsWith("[") && trimmed.endsWith("]"))) {
            // A body only mentioning "error" is not an error (for example {"error": null}): the parsed checks below decide
            if (trimmed.contains("\"Validation Error\"") || trimmed.contains("\"Bad Request\"")) {
                return true;
            }
            try {
                JsonNode root = JSON_MAPPER.readTree(trimmed);
                if (root.has("code") && root.get("code").isInt() && root.get("code").asInt() >= 400) return true;
                if (root.has("code") && root.get("code").isTextual()) {
                    try { if (Integer.parseInt(root.get("code").asText()) >= 400) return true; } catch (Exception ignored) {}
                }
                if (root.has("status") && root.get("status").isInt() && root.get("status").asInt() >= 400) return true;
                if (root.has("status") && root.get("status").isBoolean() && !root.get("status").asBoolean()) return true;
                if (root.has("success") && root.get("success").isBoolean() && !root.get("success").asBoolean()) return true;
                if (root.has("errors") && !root.get("errors").isNull() && !root.get("errors").isEmpty()) return true;
                if (root.has("error") && !root.get("error").isNull()) return true;
            } catch (Exception ignored) {}
        }
        return false;
    }

    public static void clearThreadCache() {
        try {
            threadApiLogs.get().clear();
            threadApiLogs.remove();
        } catch (Exception ignored) {}
    }

    public static void flushCache() {
        WebDriver driver = DriverManager.getDriver();
        if (driver != null) {
            collectApiModels(driver, "BrowserSession");
        }
        globalApiLogQueue.addAll(threadApiLogs.get());
        clearThreadCache();
    }

    public static List<ApiModel> getCapturedApiModelsForThread() {
        return new ArrayList<>(threadApiLogs.get());
    }

    public static List<ApiModel> getAllCapturedApiModels() {
        return new ArrayList<>(globalApiLogQueue);
    }
}
