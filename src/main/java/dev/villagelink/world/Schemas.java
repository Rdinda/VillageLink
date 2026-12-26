package dev.villagelink.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/** O que as ferramentas recebem. */
final class Schemas {
    private Schemas() {}

    static JsonObject empty() {
        JsonObject schema = new JsonObject();
        schema.addProperty("type", "object");
        schema.addProperty("additionalProperties", false);
        return schema;
    }

    static JsonObject text(String name, String description, int limit) {
        JsonObject text = new JsonObject();
        text.addProperty("type", "string");
        text.addProperty("description", description);
        text.addProperty("minLength", 1);
        text.addProperty("maxLength", limit);
        JsonObject properties = new JsonObject();
        properties.add(name, text);
        JsonArray required = new JsonArray();
        required.add(name);
        JsonObject schema = empty();
        schema.add("properties", properties);
        schema.add("required", required);
        return schema;
    }

    static String read(JsonObject arguments, String name) {
        JsonElement value = arguments.get(name);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException(name + " must be a string");
        }
        return value.getAsString();
    }

    static int integer(JsonObject arguments, String name, int fallback, int min, int max) {
        if (!arguments.has(name)) {
            return fallback;
        }
        if (arguments.get(name) instanceof JsonPrimitive value && value.isNumber()) {
            double number = value.getAsDouble();
            if (number == Math.rint(number) && number >= min && number <= max) {
                return (int) number;
            }
        }
        throw new IllegalArgumentException(name + " must be an integer between " + min + " and " + max);
    }
}
