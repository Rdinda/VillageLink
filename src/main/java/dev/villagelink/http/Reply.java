package dev.villagelink.http;

import java.nio.charset.StandardCharsets;

/** O corpo de uma resposta. */
public record Reply(String type, byte[] body) {
    public static Reply json(Object json) {
        return new Reply("application/json", json.toString().getBytes(StandardCharsets.UTF_8));
    }
}
