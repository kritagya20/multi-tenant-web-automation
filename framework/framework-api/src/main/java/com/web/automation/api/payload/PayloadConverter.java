package com.web.automation.api.payload;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/** Converts typed request objects to field maps, e.g. to change one field of a valid request for a negative test. */
public final class PayloadConverter {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<LinkedHashMap<String, Object>> MAP = new TypeReference<>() {
    };

    private PayloadConverter() {
    }

    // The object's JSON fields as a mutable map in declaration order
    public static Map<String, Object> toMap(Object request) {
        return MAPPER.convertValue(request, MAP);
    }

    // A copy of the payload with one field replaced
    public static Map<String, Object> with(Map<String, Object> payload, String field, Object value) {
        Map<String, Object> copy = new LinkedHashMap<>(payload);
        copy.put(field, value);
        return copy;
    }
}
