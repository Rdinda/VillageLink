package dev.villagelink.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.villagelink.companion.Companions;
import dev.villagelink.mcp.McpTool;
import net.minecraft.server.MinecraftServer;

public final class SayTool implements McpTool {
    private final MinecraftServer server;
    private final Companions companions;

    public SayTool(MinecraftServer server, Companions companions) {
        this.server = server;
        this.companions = companions;
    }

    @Override
    public String name() {
        return "say";
    }

    @Override
    public String description() {
        return "The companion says something to the player in the game chat. Stay in character and keep it to one or two short "
                + "sentences, in the language the player uses. Plain text only.";
    }

    @Override
    public JsonObject inputSchema() {
        return Schemas.text("text", "What the companion says", Companions.MAX_SPEECH);
    }

    @Override
    public boolean readOnly() {
        return false;
    }

    @Override
    public JsonElement call(JsonObject arguments) throws Exception {
        String text = Schemas.read(arguments, "text");
        return ServerThread.call(server, () -> {
            companions.say(text);
            JsonObject done = new JsonObject();
            done.addProperty("said", true);
            return done;
        });
    }
}
