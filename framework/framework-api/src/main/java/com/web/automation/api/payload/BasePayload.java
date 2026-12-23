package com.web.automation.api.payload;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Base of fluent request-body builders. A field set to {@code null} is left out of the body, so a test controls exactly
 * which fields are sent (an omitted field and a field sent as JSON null are different requests); use
 * {@link #putNull(String)} to send an explicit null. Field order is kept. Not thread-safe: build one per request.
 *
 * <pre>{@code
 * public static class CreatePayload extends BasePayload<CreatePayload> {
 *     public CreatePayload firstName(String v) { return put("first_name", v); }
 * }
 * }</pre>
 */
public abstract class BasePayload<T extends BasePayload<T>> {

    private final Map<String, Object> fields = new LinkedHashMap<>();

    // Sets the field, or leaves it out when the value is null
    protected T put(String field, Object value) {
        if (value != null) {
            fields.put(field, value);
        }
        return self();
    }

    // Sends the field with a JSON null value
    public T putNull(String field) {
        fields.put(field, null);
        return self();
    }

    // Adds a field the payload class does not model, e.g. an unknown key for a rejection test
    public T extra(String field, Object value) {
        fields.put(field, value);
        return self();
    }

    // A copy of the fields; later changes to the builder do not affect it
    public Map<String, Object> build() {
        return new LinkedHashMap<>(fields);
    }

    @SuppressWarnings("unchecked")
    private T self() {
        return (T) this;
    }
}
