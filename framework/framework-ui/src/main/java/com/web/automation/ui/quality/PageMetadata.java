package com.web.automation.ui.quality;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.web.automation.ui.driver.DriverManager;
import org.openqa.selenium.JavascriptExecutor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reads what a page tells browsers, search engines and link previews about itself: the title, {@code <meta>} tags,
 * {@code <link>} relations and JSON-LD structured data, as the browser sees them after scripts ran. It only reads; what
 * to require is the app's decision.
 */
public final class PageMetadata {

    private static final ObjectMapper JSON = new ObjectMapper();

    private PageMetadata() {
    }

    /** One {@code <script type="application/ld+json">} block: its data when it parses, else the parse error. */
    public record JsonLd(String raw, Map<String, Object> data, String error) {
        public boolean valid() {
            return error == null;
        }
    }

    public static String title() {
        return (String) js().executeScript("return document.title;");
    }

    // The content of the first <meta> whose name or property is the given one (description, og:image, twitter:card), or null
    public static String meta(String nameOrProperty) {
        return (String) js().executeScript(
                "var key = arguments[0];"
                        + "var m = Array.from(document.head.querySelectorAll('meta')).find(function (el) {"
                        + "  return el.getAttribute('name') === key || el.getAttribute('property') === key; });"
                        + "return m ? m.getAttribute('content') : null;", nameOrProperty);
    }

    // The absolute href of the first <link> whose rel includes the given token (canonical, icon, manifest), or null
    public static String link(String rel) {
        return (String) js().executeScript(
                "var rel = arguments[0];"
                        + "var l = Array.from(document.querySelectorAll('link[rel][href]')).find(function (el) {"
                        + "  return el.relList.contains(rel); });"
                        + "return l ? l.href : null;", rel);
    }

    @SuppressWarnings("unchecked")
    public static List<JsonLd> jsonLd() {
        List<String> blocks = (List<String>) js().executeScript(
                "return Array.from(document.querySelectorAll('script[type=\"application/ld+json\"]'))"
                        + ".map(function (s) { return s.textContent; });");
        List<JsonLd> parsed = new ArrayList<>();
        for (String raw : blocks) {
            parsed.add(parseJsonLd(raw));
        }
        return parsed;
    }

    static JsonLd parseJsonLd(String raw) {
        try {
            return new JsonLd(raw, JSON.readValue(raw, new TypeReference<Map<String, Object>>() { }), null);
        } catch (JsonProcessingException e) {
            return new JsonLd(raw, null, e.getOriginalMessage());
        }
    }

    private static JavascriptExecutor js() {
        return (JavascriptExecutor) DriverManager.getDriver();
    }
}
