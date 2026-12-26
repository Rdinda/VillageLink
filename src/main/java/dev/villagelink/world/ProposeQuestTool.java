package dev.villagelink.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.villagelink.companion.Companions;
import dev.villagelink.mcp.McpTool;
import dev.villagelink.quest.Quest;
import dev.villagelink.quest.Quests;
import java.util.Arrays;
import java.util.stream.Collectors;
import net.minecraft.server.MinecraftServer;

public final class ProposeQuestTool implements McpTool {
    private final MinecraftServer server;
    private final Companions companions;

    public ProposeQuestTool(MinecraftServer server, Companions companions) {
        this.server = server;
        this.companions = companions;
    }

    @Override
    public String name() {
        return "propose_quest";
    }

    @Override
    public String description() {
        return "The companion asks the player for something, as a quest. The companion says the story in the chat and the player "
                + "accepts, refuses or asks for another; you hear the decision through listen. Only one proposal at a time and "
                + Quests.MAX_ACCEPTED + " accepted quests. Types: collect (the player hands the items over to the companion), craft "
                + "(made after accepting, at a crafting table, furnace, stonecutter or smithing table), visit_dimension, visit_biome, "
                + "visit_structure and build (a pending BuildLink proposal, made first with BuildLink's propose_edit). Pick a small next "
                + "step from player_progress that the player can do with what they have, and never one that skips ahead in the pack. "
                + "The game sets the reward from the effort, so do not promise anything.";
    }

    @Override
    public JsonObject inputSchema() {
        String types = Arrays.stream(Quest.Type.values()).map(type -> '"' + type.key() + '"').collect(Collectors.joining(", "));
        return JsonParser.parseString("""
                {"type": "object", "additionalProperties": false, "required": ["type", "target", "title", "story"],
                 "properties": {
                  "type": {"type": "string", "enum": [%s]},
                  "target": {"type": "string", "description": "The ID from search_content or, for build, the BuildLink proposal number"},
                  "count": {"type": "integer", "minimum": 1, "maximum": %d, "description": "How many items, for collect and craft. Default: 1"},
                  "title": {"type": "string", "minLength": 1, "maxLength": %d, "description": "A short name, in the player's language"},
                  "story": {"type": "string", "minLength": 1, "maxLength": %d,
                   "description": "What the companion says to ask for it, in character and in the player's language"}}}"""
                .formatted(types, Quest.MAX_COUNT, Quests.MAX_TITLE, Quests.MAX_STORY)).getAsJsonObject();
    }

    @Override
    public boolean readOnly() {
        return false;
    }

    @Override
    public JsonElement call(JsonObject arguments) throws Exception {
        Quest.Type type = Quest.Type.of(Schemas.read(arguments, "type"))
                .orElseThrow(() -> new IllegalArgumentException("Unknown quest type"));
        String target = Schemas.read(arguments, "target");
        String title = Schemas.read(arguments, "title");
        String story = Schemas.read(arguments, "story");
        int count = Schemas.integer(arguments, "count", 1, 1, Quest.MAX_COUNT);
        return ServerThread.call(server, () -> {
            Quest quest = companions.quests().propose(companions.requireOwner(), type, target, count, title, story);
            JsonObject json = QuestJson.describe(quest);
            json.addProperty("state", "waiting for the player");
            return json;
        });
    }
}
