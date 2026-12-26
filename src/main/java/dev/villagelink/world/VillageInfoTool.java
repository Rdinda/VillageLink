package dev.villagelink.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.villagelink.companion.Companions;
import dev.villagelink.mcp.McpTool;
import net.minecraft.server.MinecraftServer;

/** Só leitura: a IA não muda a reputação, não traz moradores nem altera preços. */
public final class VillageInfoTool implements McpTool {
    private final MinecraftServer server;
    private final Companions companions;

    public VillageInfoTool(MinecraftServer server, Companions companions) {
        this.server = server;
        this.companions = companions;
    }

    @Override
    public String name() {
        return "village_info";
    }

    @Override
    public String description() {
        return "The village around the companion: the player's reputation (0 to 100), residents and their professions, free beds, what is "
                + "missing for the next resident to arrive, which goods are scarce (positive percent: they cost more and sell for more) or "
                + "plentiful, and recent events. Population is null when the village has not been loaded since the world was opened.";
    }

    @Override
    public JsonObject inputSchema() {
        return Schemas.empty();
    }

    @Override
    public JsonElement call(JsonObject arguments) throws Exception {
        companions.inbox().working();
        return ServerThread.call(server, () -> {
            companions.requireBody();
            return VillageJson.forAi(companions.village());
        });
    }
}
