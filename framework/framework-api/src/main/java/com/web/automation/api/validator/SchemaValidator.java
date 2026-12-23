package com.web.automation.api.validator;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.web.automation.api.capture.Redaction;
import io.restassured.module.jsv.JsonSchemaValidator;
import io.restassured.response.Response;

import static org.hamcrest.MatcherAssert.assertThat;

/** Validates request and response bodies against JSON schemas on the classpath (e.g. {@code schemas/orders/list.json}). */
public final class SchemaValidator {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int BODY_PREVIEW_CHARS = 1000;

    private SchemaValidator() {
    }

    public static void validateResponse(Response response, String schemaClasspath) {
        String body = response.getBody().asString();
        try {
            assertThat(body, JsonSchemaValidator.matchesJsonSchemaInClasspath(schemaClasspath));
        } catch (AssertionError e) {
            throw new AssertionError("Response did not match schema '" + schemaClasspath + "'. Status: " + response.getStatusCode()
                    + ". Body: " + Redaction.truncate(Redaction.body(body), BODY_PREVIEW_CHARS) + "\n" + e.getMessage(), e);
        }
    }

    // Serializes the payload as the client would and validates it before it is sent
    public static void validateRequest(Object payload, String schemaClasspath) {
        String json;
        try {
            json = MAPPER.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new AssertionError("Request payload could not be serialized for schema validation: " + e.getMessage(), e);
        }
        assertThat(json, JsonSchemaValidator.matchesJsonSchemaInClasspath(schemaClasspath));
    }
}
