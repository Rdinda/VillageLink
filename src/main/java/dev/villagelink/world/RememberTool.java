package dev.villagelink.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.villagelink.companion.Companions;
import dev.villagelink.mcp.McpTool;
import net.minecraft.server.MinecraftServer;

public final class RememberTool implements McpTool {
    private final MinecraftServer server;
    private final Companions companions;

    public RememberTool(MinecraftServer server, Companions companions) {
        this.server = server;
        this.companions = companions;
    }

    @Override
    public String name() {
        return "remember";
    }

    @Override
    public String description() {
        return "Saves a fact to the companion's long-term memory, which is kept with the world. Use it for what is worth "
                + "remembering in future sessions, such as promises, preferences and plans, in one short sentence. Gifts, injuries, "
                + "deaths and new dimensions are already remembered automatically.";
    }

    @Override
    public JsonObject inputSchema() {
        return Schemas.text("fact", "The fact to remember", Companions.MAX_NOTE);
    }

    @Override
    public boolean readOnly() {
        return false;
    }

    @Override
    public JsonElement call(JsonObject arguments) throws Exception {
        String text = Schemas.read(arguments, "fact");
        return ServerThread.call(server, () -> {
            companions.remember(text);
            JsonObject done = new JsonObject();
            done.addProperty("remembered", true);
            return done;
        });
    }
}
