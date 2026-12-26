package dev.villagelink.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.villagelink.companion.Inbox;
import dev.villagelink.mcp.McpTool;
import java.time.Duration;

/** Espera na thread da conexão, nunca na do jogo. */
public final class ListenTool implements McpTool {
    /** O Claude Code desiste de um pedido sem resposta em 60 segundos. */
    private static final Duration WAIT = Duration.ofSeconds(Integer.getInteger("villagelink.listen", 45));

    private final Inbox inbox;

    public ListenTool(Inbox inbox) {
        this.inbox = inbox;
    }

    @Override
    public String name() {
        return "listen";
    }

    @Override
    public String description() {
        return "Waits up to " + WAIT.toSeconds() + " seconds for the player to talk to the companion and returns what was "
                + "said. Text in parentheses is something that happened, not speech. To play the companion, answer with say "
                + "within 30 seconds and call listen again, also when it returns no messages, until the player asks you to stop. If replaced is true, another AI session took over: stop "
                + "listening and tell the player.";
    }

    @Override
    public JsonObject inputSchema() {
        return Schemas.empty();
    }

    @Override
    public boolean readOnly() {
        return false;
    }

    @Override
    public JsonElement call(JsonObject arguments) throws Exception {
        Inbox.Heard heard = inbox.listen(WAIT);
        JsonArray messages = new JsonArray();
        heard.messages().forEach(messages::add);
        JsonObject json = new JsonObject();
        json.add("messages", messages);
        if (heard.replaced()) {
            json.addProperty("replaced", true);
        }
        return json;
    }
}
