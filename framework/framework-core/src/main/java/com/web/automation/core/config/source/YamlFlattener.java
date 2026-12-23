package com.web.automation.core.config.source;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.web.automation.core.config.ConfigException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Parses a YAML document and flattens nested maps into dotted keys.
 * Scalars become text, a null scalar becomes an empty string. Lists are rejected: the configuration model
 * has no list values, and failing loudly is safer than silently joining them.
 * A repeated key, or the same dotted path produced two ways, is an error.
 */
public final class YamlFlattener {

    private static final ObjectMapper MAPPER = new ObjectMapper(
            new YAMLFactory().configure(JsonParser.Feature.STRICT_DUPLICATE_DETECTION, true));

    private YamlFlattener() {
    }

    // Parses the stream; sourceName only appears in error messages
    public static Map<String, String> flatten(String sourceName, InputStream yaml) {
        JsonNode root;
        try {
            root = MAPPER.readTree(yaml);
        } catch (IOException e) {
            throw new ConfigException("Cannot parse YAML '" + sourceName + "': " + e.getMessage(), e);
        }
        Map<String, String> flat = new LinkedHashMap<>();
        if (root == null || root.isMissingNode() || root.isNull()) {
            return flat;
        }
        if (!root.isObject()) {
            throw new ConfigException("YAML '" + sourceName + "' must start with a map of keys, found " + root.getNodeType() + ".");
        }
        walk(sourceName, "", root, flat);
        return flat;
    }

    private static void walk(String sourceName, String prefix, JsonNode node, Map<String, String> out) {
        Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> field = fields.next();
            String key = field.getKey();
            if (key.isBlank()) {
                throw new ConfigException("YAML '" + sourceName + "' has an empty key under '" + prefix + "'.");
            }
            String path = prefix.isEmpty() ? key : prefix + "." + key;
            JsonNode value = field.getValue();
            if (value.isObject()) {
                walk(sourceName, path, value, out);
            } else if (value.isArray()) {
                throw new ConfigException("YAML '" + sourceName + "' key '" + path + "' is a list. Lists are not supported; use named map entries.");
            } else {
                String text = value.isNull() ? "" : value.asText();
                if (out.put(path, text) != null) {
                    throw new ConfigException("YAML '" + sourceName + "' defines '" + path + "' twice (nested and dotted forms collide).");
                }
            }
        }
    }
}
