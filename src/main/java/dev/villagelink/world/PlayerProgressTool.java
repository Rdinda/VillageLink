package dev.villagelink.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.villagelink.companion.Companions;
import dev.villagelink.compat.FtbQuests;
import dev.villagelink.mcp.McpTool;
import dev.villagelink.quest.Goals;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Até onde o jogador chegou no pack. As listas são cortadas, porque um pack grande tem milhares de itens. */
public final class PlayerProgressTool implements McpTool {
    private static final int MAX_ITEMS = 50;
    private static final int MAX_DONE = 20;
    private static final int MAX_NEXT = 30;

    private final MinecraftServer server;
    private final Companions companions;

    public PlayerProgressTool(MinecraftServer server, Companions companions) {
        this.server = server;
        this.companions = companions;
    }

    @Override
    public String name() {
        return "player_progress";
    }

    @Override
    public String description() {
        return "How far the player has come: where they are, what they carry, what they crafted, the dimensions they visited, the latest "
                + "advancements, the ones within reach and, when the pack has FTB Quests, its chapters and available quests. Long lists "
                + "are cut, and total tells the full size. Use it to choose the next quest.";
    }

    @Override
    public JsonObject inputSchema() {
        return Schemas.empty();
    }

    @Override
    public JsonElement call(JsonObject arguments) throws Exception {
        companions.inbox().working();
        return ServerThread.call(server, () -> describe(companions.requireOwner(), companions));
    }

    public static JsonObject describe(ServerPlayer player, Companions companions) {
        JsonObject json = Players.describe(player);
        json.add("inventory", items(inventory(player)));
        json.add("crafted", items(crafted(player)));
        JsonArray dimensions = new JsonArray();
        companions.quests().visited().forEach(dimensions::add);
        json.add("dimensions_visited", dimensions);
        json.add("advancements", advancements(player));
        FtbQuests.describe(player).ifPresent(quests -> json.add("ftb_quests", quests));
        return json;
    }

    private static Map<Item, Integer> inventory(ServerPlayer player) {
        Map<Item, Integer> items = new HashMap<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty()) {
                items.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return items;
    }

    private static Map<Item, Integer> crafted(ServerPlayer player) {
        Map<Item, Integer> items = new HashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            int count = item == Items.AIR ? 0 : Goals.crafted(player, item);
            if (count > 0) {
                items.put(item, count);
            }
        }
        return items;
    }

    /** Os mais numerosos primeiro. */
    private static JsonObject items(Map<Item, Integer> items) {
        JsonObject counts = new JsonObject();
        items.entrySet().stream().sorted(Map.Entry.<Item, Integer>comparingByValue().reversed()).limit(MAX_ITEMS)
                .forEach(entry -> counts.addProperty(BuiltInRegistries.ITEM.getKey(entry.getKey()).toString(), entry.getValue()));
        JsonObject json = new JsonObject();
        json.addProperty("total", items.size());
        json.add("items", counts);
        return json;
    }

    /** As receitas liberadas também são conquistas, mas sem nome nem ícone, e ficam de fora. */
    private static JsonObject advancements(ServerPlayer player) {
        PlayerAdvancements progress = player.getAdvancements();
        Map<AdvancementNode, Instant> done = new HashMap<>();
        List<AdvancementNode> next = new ArrayList<>();
        int total = 0;
        for (AdvancementNode node : player.server.getAdvancements().tree().nodes()) {
            DisplayInfo display = node.advancement().display().orElse(null);
            if (display == null) {
                continue;
            }
            total++;
            AdvancementProgress own = progress.getOrStartProgress(node.holder());
            if (own.isDone()) {
                Instant when = own.getFirstProgressDate();
                done.put(node, when == null ? Instant.EPOCH : when);
            } else if (!display.isHidden()
                    && (node.parent() == null || progress.getOrStartProgress(node.parent().holder()).isDone())) {
                next.add(node);
            }
        }
        JsonObject json = new JsonObject();
        json.addProperty("done", done.size());
        json.addProperty("total", total);
        json.add("latest", list(done.keySet().stream().sorted(Comparator.comparing((Function<AdvancementNode, Instant>) done::get).reversed())
                .limit(MAX_DONE).toList()));
        json.add("within_reach", list(next.stream().limit(MAX_NEXT).toList()));
        return json;
    }

    private static JsonArray list(List<AdvancementNode> nodes) {
        JsonArray list = new JsonArray();
        for (AdvancementNode node : nodes) {
            DisplayInfo display = node.advancement().display().orElseThrow();
            JsonObject entry = new JsonObject();
            entry.addProperty("id", node.holder().id().toString());
            entry.addProperty("title", display.getTitle().getString());
            entry.addProperty("description", display.getDescription().getString());
            list.add(entry);
        }
        return list;
    }
}
