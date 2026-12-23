package com.web.automation.utils.logger;

/**
 * Escapes text for the HTML report, so a value received from outside (an API response, a request payload, a URL)
 * is shown as text and can never add markup or script to the report.
 */
public final class HtmlEscaper {

    private HtmlEscaper() {
    }

    // The text with &, <, >, " and ' replaced by entities; null becomes an empty string
    public static String escape(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&':
                    out.append("&amp;");
                    break;
                case '<':
                    out.append("&lt;");
                    break;
                case '>':
                    out.append("&gt;");
                    break;
                case '"':
                    out.append("&quot;");
                    break;
                case '\'':
                    out.append("&#39;");
                    break;
                default:
                    out.append(c);
            }
        }
        return out.toString();
    }
}
