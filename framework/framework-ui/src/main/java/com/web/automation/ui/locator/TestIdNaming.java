package com.web.automation.ui.locator;

/**
 * How a test id is spelled: {@code <prefix>__<elementName>_<elementType>}, each part camelCased
 * ({@code contact} + {@code name} + {@code input} gives {@code contact__name_input}). A dialog nests under its screen:
 * {@code <prefix>__<dialogName>Modal}.
 */
public final class TestIdNaming {

    private TestIdNaming() {
    }

    // An elementName with "__" keeps its hierarchy (field__option); an empty elementType adds no "_" suffix (table cells)
    public static String buildTestId(String prefix, String elementName, String elementType) {
        String cleanPrefix = (prefix == null) ? "" : prefix.trim();

        // Preserve __ hierarchy if present in elementName (e.g. field__option)
        String camelElement;
        if (elementName != null && elementName.contains("__")) {
            String[] parts = elementName.split("__");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length; i++) {
                if (i > 0) sb.append("__");
                sb.append(toCamelCase(parts[i]));
            }
            camelElement = sb.toString();
        } else {
            camelElement = toCamelCase(elementName);
        }

        // Cell edge case: empty elementType produces no trailing underscore
        if (elementType == null || elementType.trim().isEmpty()) {
            return cleanPrefix.isEmpty() ? camelElement : cleanPrefix + "__" + camelElement;
        }

        String camelType = toCamelCase(elementType);
        String elementSuffix = camelElement + "_" + camelType;

        return cleanPrefix.isEmpty() ? elementSuffix : cleanPrefix + "__" + elementSuffix;
    }

    // A dialog's prefix: the screen prefix, then the dialog name camelCased with a single "Modal" suffix
    public static String buildModalPrefix(String screenPrefix, String modalName) {
        if (modalName == null || modalName.trim().isEmpty()) {
            return screenPrefix;
        }
        // Strip trailing modal/model case-insensitively, camelCase base, append Pascal "Modal"
        String clean = modalName.replaceAll("(?i)mod[ea]l$", "");
        String camelBase = toCamelCase(clean);
        String finalModal = camelBase + "Modal";

        return (screenPrefix == null || screenPrefix.trim().isEmpty())
                ? finalModal
                : screenPrefix.trim() + "__" + finalModal;
    }

    // camelCase from hyphens, underscores, spaces or PascalCase; an all-caps word (SKU) is lower-cased first
    static String toCamelCase(String text) {
        if (text == null || text.trim().isEmpty()) return "";
        String trimmed = text.trim();

        // If entire string is uppercase (e.g. "GENDER", "SKU"), convert to lowercase
        if (trimmed.matches("^[A-Z0-9_-]+$")) {
            trimmed = trimmed.toLowerCase();
        }

        String[] parts = trimmed.split("[^a-zA-Z0-9]+");
        if (parts.length == 0) return trimmed;

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) continue;
            if (sb.length() == 0) {
                sb.append(Character.toLowerCase(part.charAt(0))).append(part.substring(1));
            } else {
                sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
        }
        return sb.length() == 0 ? trimmed : sb.toString();
    }
}
