package com.web.automation.ui.browser;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.web.automation.ui.driver.DriverManager;
import org.openqa.selenium.JavascriptExecutor;

import java.util.Map;

/**
 * Requests a URL from inside the page, as the page itself would: same cookies, same origin rules, same blocked URLs,
 * no separate HTTP client. For files that belong with the page (robots.txt, a sitemap, a JSON file the page reads, a
 * download it links to). A relative URL is resolved against the page's base URL. Bypasses the HTTP cache.
 */
public final class BrowserFetch {

    private static final ObjectMapper JSON = new ObjectMapper();

    // arguments: url, readBody. A request that does not complete (blocked, offline, refused) reports status -1.
    private static final String SCRIPT =
            "var done = arguments[arguments.length - 1], readBody = arguments[1];"
                    + "fetch(new URL(arguments[0], document.baseURI).href, {cache: 'no-store'})"
                    + ".then(function (r) {"
                    + "  var head = {status: r.status, contentType: r.headers.get('content-type') || '', url: r.url};"
                    + "  if (!readBody) { if (r.body) { r.body.cancel(); } head.body = ''; done(head); return; }"
                    + "  return r.text().then(function (body) { head.body = body; done(head); }); })"
                    + ".catch(function (e) { done({status: -1, contentType: '', body: '', url: '', error: String(e)}); });";

    private BrowserFetch() {
    }

    /** What the page received; {@code error} is set only when the request did not complete. */
    public record Response(int status, String contentType, String body, String url, String error) {

        // The body parsed as a JSON object
        public Map<String, Object> json() {
            try {
                return JSON.readValue(body, new TypeReference<Map<String, Object>>() { });
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Response of " + url + " is not a JSON object: " + e.getOriginalMessage(), e);
            }
        }
    }

    // Status, content type and body (as text)
    public static Response get(String url) {
        return fetch(url, true);
    }

    // Status and content type only; the body is not downloaded (for large or binary files)
    public static Response status(String url) {
        return fetch(url, false);
    }

    @SuppressWarnings("unchecked")
    private static Response fetch(String url, boolean readBody) {
        Map<String, Object> r = (Map<String, Object>) ((JavascriptExecutor) DriverManager.getDriver())
                .executeAsyncScript(SCRIPT, url, readBody);
        return new Response(((Number) r.get("status")).intValue(), (String) r.get("contentType"), (String) r.get("body"),
                (String) r.get("url"), (String) r.get("error"));
    }
}
