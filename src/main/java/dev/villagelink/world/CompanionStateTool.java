package dev.villagelink.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import dev.villagelink.companion.Companion;
import dev.villagelink.companion.Companions;
import dev.villagelink.mcp.McpTool;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;

public final class CompanionStateTool implements McpTool {
    private final MinecraftServer server;
    private final Companions companions;

    public CompanionStateTool(MinecraftServer server, Companions companions) {
        this.server = server;
        this.companions = companions;
    }

    @Override
    public String name() {
        return "companion_state";
    }

    @Override
    public String description() {
        return "Who the companion villager is right now: name, profession, personality traits, mood, friendship with the "
                + "player (0 to 100), memories, quests, recent conversation and position. Read it before speaking as the companion.";
    }

    @Override
    public JsonObject inputSchema() {
        return Schemas.empty();
    }

    @Override
    public JsonElement call(JsonObject arguments) throws Exception {
        return ServerThread.call(server, () -> describe(server, companions));
    }

    static JsonObject describe(MinecraftServer server, Companions companions) {
        Companion companion = companions.companion();
        JsonObject json = new JsonObject();
        json.addProperty("exists", companion.hasBody());
        json.addProperty("today", companions.today());
        json.add("player", Players.owner(server).<JsonElement>map(Players::describe).orElse(JsonNull.INSTANCE));
        if (!companion.hasBody()) {
            json.addProperty("hint", "The player has no companion yet. They get one by walking up to a villager and "
                    + "typing /villagelink name <name>.");
            return json;
        }
        json.addProperty("name", companion.name());
        json.addProperty("profession", companion.profession());
        JsonArray traits = new JsonArray();
        companion.traits().forEach(trait -> traits.add(trait.key()));
        json.add("traits", traits);
        json.addProperty("mood", companions.mood().key());
        JsonObject friendship = new JsonObject();
        friendship.addProperty("points", companion.friendship().points());
        friendship.addProperty("level", companion.friendship().level().key());
        json.add("friendship", friendship);

        JsonObject position = new JsonObject();
        BlockPos pos = companion.position();
        position.addProperty("dimension", companion.dimension().location().toString());
        position.addProperty("x", pos.getX());
        position.addProperty("y", pos.getY());
        position.addProperty("z", pos.getZ());
        // Longe do jogador, é só a última posição conhecida.
        position.addProperty("current", companions.body().isPresent());
        json.add("position", position);

        JsonArray memories = new JsonArray();
        companion.memories().forEach(memory -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("day", memory.day());
            entry.addProperty("kind", memory.kind().key());
            if (!memory.value().isEmpty()) {
                entry.addProperty("value", memory.value());
            }
            memories.add(entry);
        });
        json.add("memories", memories);

        json.add("quests", QuestJson.forAi(companions.quests()));

        JsonArray conversation = new JsonArray();
        companion.lines().forEach(line -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("from", line.player() ? "player" : "companion");
            entry.addProperty("text", line.text());
            conversation.add(entry);
        });
        json.add("conversation", conversation);
        return json;
    }
}
