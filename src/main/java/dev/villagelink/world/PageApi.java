package dev.villagelink.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import dev.villagelink.client.GameLanguage;
import dev.villagelink.companion.Companion;
import dev.villagelink.companion.Companions;
import dev.villagelink.companion.Talk;
import dev.villagelink.http.Api;
import dev.villagelink.http.Reply;
import dev.villagelink.quest.Quests;
import dev.villagelink.village.Village;
import java.util.Map;
import java.util.Optional;
import net.minecraft.locale.Language;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLEnvironment;

/** O que a página mostra e o que o jogador faz nela. */
public final class PageApi implements Api {
    private final MinecraftServer server;
    private final Companions companions;

    public PageApi(MinecraftServer server, Companions companions) {
        this.server = server;
        this.companions = companions;
    }

    @Override
    public Optional<Reply> get(String path, Map<String, String> query) throws Exception {
        if (!path.equals("village")) {
            throw new IllegalArgumentException("Unknown query: " + path);
        }
        return Optional.of(Reply.json(ServerThread.call(server, this::village)));
    }

    @Override
    public void post(String path, String body) throws Exception {
        ServerThread.call(server, () -> {
            switch (path) {
                case "talk" -> companions.hear(body);
                case "quest" -> decide(body);
                case "arrivals" -> companions.village().setOpen(switch (body) {
                    case "open" -> true;
                    case "close" -> false;
                    default -> throw new IllegalArgumentException("Unknown decision: " + body);
                });
                default -> throw new IllegalArgumentException("Unknown action: " + path);
            }
            return null;
        });
    }

    /** {@code ask}, ou a decisão seguida do número da missão, como em {@code accept 3}. */
    private void decide(String body) {
        ServerPlayer player = companions.requireOwner();
        Quests quests = companions.quests();
        if (body.equals("ask")) {
            quests.ask(player);
            return;
        }
        String[] parts = body.split(" ");
        if (parts.length != 2 || !parts[1].matches("\\d{1,9}")) {
            throw new IllegalArgumentException("Unknown decision: " + body);
        }
        int id = Integer.parseInt(parts[1]);
        switch (parts[0]) {
            case "accept" -> quests.accept(player, id);
            case "refuse" -> quests.refuse(id);
            case "another" -> quests.another(player, id);
            case "abandon" -> quests.abandon(id);
            default -> throw new IllegalArgumentException("Unknown decision: " + body);
        }
    }

    private JsonObject village() {
        companions.answerIfDue();
        JsonObject json = new JsonObject();
        json.addProperty("world", server.getWorldData().getLevelName());
        json.addProperty("language", FMLEnvironment.dist.isClient() ? GameLanguage.code() : Language.DEFAULT);
        json.addProperty("today", companions.today());
        json.addProperty("attended", companions.inbox().isAttended());
        json.add("companion", companions.companion().exists() ? describe(companions) : JsonNull.INSTANCE);
        json.add("town", companions.companion().hasBody() ? VillageJson.forPage(companions.village()) : JsonNull.INSTANCE);
        return json;
    }

    private static JsonElement describe(Companions companions) {
        Companion companion = companions.companion();
        JsonObject json = new JsonObject();
        json.addProperty("name", companion.name());
        json.addProperty("present", companion.hasBody());
        json.addProperty("profession", Village.professionName(companion.profession()).getString());
        JsonArray traits = new JsonArray();
        companion.traits().forEach(trait -> traits.add(trait.key()));
        json.add("traits", traits);
        json.addProperty("mood", companions.mood().key());
        json.addProperty("friendship", companion.friendship().points());
        json.addProperty("level", companion.friendship().level().key());
        json.addProperty("dimension", companion.dimension().location().toString());
        JsonArray position = new JsonArray();
        position.add(companion.position().getX());
        position.add(companion.position().getY());
        position.add(companion.position().getZ());
        json.add("position", position);

        JsonArray memories = new JsonArray();
        companion.memories().reversed().forEach(memory -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("day", memory.day());
            entry.addProperty("text", Talk.describe(memory).getString());
            memories.add(entry);
        });
        json.add("memories", memories);

        json.add("quests", QuestJson.forPage(companions.quests()));

        JsonArray lines = new JsonArray();
        companion.lines().forEach(line -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("player", line.player());
            entry.addProperty("text", line.text());
            entry.addProperty("time", line.time());
            lines.add(entry);
        });
        json.add("lines", lines);
        return json;
    }
}
