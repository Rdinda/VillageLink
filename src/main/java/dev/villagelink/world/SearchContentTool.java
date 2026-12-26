package dev.villagelink.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.villagelink.companion.Companions;
import dev.villagelink.mcp.McpTool;
import dev.villagelink.quest.Goals;
import dev.villagelink.quest.Quest.Type;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** O que existe neste mundo, com os mods. */
public final class SearchContentTool implements McpTool {
    private static final int DEFAULT_LIMIT = 30;
    private static final int MAX_LIMIT = 100;

    private final MinecraftServer server;
    private final Companions companions;

    public SearchContentTool(MinecraftServer server, Companions companions) {
        this.server = server;
        this.companions = companions;
    }

    @Override
    public String name() {
        return "search_content";
    }

    @Override
    public String description() {
        return "Searches what exists in this world, including mods: items, blocks, biomes, dimensions, structures and entities. "
                + "Without a kind, lists the mods and how many items each one adds. For items, craftable tells whether a craft quest "
                + "works. Only use IDs returned here.";
    }

    @Override
    public JsonObject inputSchema() {
        return JsonParser.parseString("""
                {"type": "object", "additionalProperties": false, "properties": {
                  "kind": {"type": "string", "enum": ["item", "block", "biome", "dimension", "structure", "entity"]},
                  "query": {"type": "string", "description": "Words that must appear in the ID or the name. Empty lists everything"},
                  "mod": {"type": "string", "description": "Mod ID, for example \\"minecraft\\" or \\"create\\""},
                  "limit": {"type": "integer", "minimum": 1, "maximum": %d, "description": "Default: %d"},
                  "offset": {"type": "integer", "minimum": 0, "description": "How many results to skip"}}}"""
                .formatted(MAX_LIMIT, DEFAULT_LIMIT)).getAsJsonObject();
    }

    @Override
    public JsonElement call(JsonObject arguments) throws Exception {
        companions.inbox().working();
        String kind = arguments.has("kind") ? Schemas.read(arguments, "kind") : "";
        String query = arguments.has("query") ? Schemas.read(arguments, "query") : "";
        String mod = arguments.has("mod") ? Schemas.read(arguments, "mod").strip() : "";
        int limit = Schemas.integer(arguments, "limit", DEFAULT_LIMIT, 1, MAX_LIMIT);
        int offset = Schemas.integer(arguments, "offset", 0, 0, Integer.MAX_VALUE);
        return ServerThread.call(server, () -> switch (kind) {
            case "" -> mods();
            case "item" -> search(BuiltInRegistries.ITEM.keySet().stream(), id -> Goals.name(Type.COLLECT, id.toString()).getString(),
                    query, mod, limit, offset, true);
            case "block" -> search(BuiltInRegistries.BLOCK.keySet().stream(),
                    id -> BuiltInRegistries.BLOCK.get(id).getName().getString(), query, mod, limit, offset, false);
            case "entity" -> search(BuiltInRegistries.ENTITY_TYPE.keySet().stream(),
                    id -> BuiltInRegistries.ENTITY_TYPE.get(id).getDescription().getString(), query, mod, limit, offset, false);
            case "biome" -> places(server.registryAccess().registryOrThrow(Registries.BIOME).keySet().stream(), Type.VISIT_BIOME,
                    query, mod, limit, offset);
            case "structure" -> places(server.registryAccess().registryOrThrow(Registries.STRUCTURE).keySet().stream(),
                    Type.VISIT_STRUCTURE, query, mod, limit, offset);
            case "dimension" -> places(server.levelKeys().stream().map(ResourceKey<Level>::location), Type.VISIT_DIMENSION,
                    query, mod, limit, offset);
            default -> throw new IllegalArgumentException("Unknown kind: " + kind);
        });
    }

    private static JsonObject mods() {
        Map<String, Integer> items = new TreeMap<>();
        BuiltInRegistries.ITEM.keySet().forEach(id -> items.merge(id.getNamespace(), 1, Integer::sum));
        JsonArray mods = new JsonArray();
        items.forEach((id, count) -> {
            JsonObject mod = new JsonObject();
            mod.addProperty("id", id);
            mod.addProperty("name", ModList.get().getModContainerById(id).map(found -> found.getModInfo().getDisplayName()).orElse(id));
            mod.addProperty("items", count);
            mods.add(mod);
        });
        JsonObject json = new JsonObject();
        json.add("mods", mods);
        return json;
    }

    private JsonObject places(Stream<ResourceLocation> ids, Type type, String query, String mod, int limit, int offset) {
        return search(ids, id -> Goals.name(type, id.toString()).getString(), query, mod, limit, offset, false);
    }

    private JsonObject search(Stream<ResourceLocation> ids, Function<ResourceLocation, String> name, String query, String mod,
                              int limit, int offset, boolean items) {
        List<String> words = Arrays.stream(normalize(query).split("\\s+")).filter(word -> !word.isEmpty()).toList();
        List<ResourceLocation> found = ids.filter(id -> mod.isEmpty() || id.getNamespace().equals(mod))
                .filter(id -> !items || !BuiltInRegistries.ITEM.getDefaultKey().equals(id))
                .filter(id -> {
                    String text = words.isEmpty() ? "" : normalize(id + " " + name.apply(id));
                    return words.stream().allMatch(text::contains);
                }).sorted().toList();
        JsonArray results = new JsonArray();
        found.stream().skip(offset).limit(limit).forEach(id -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("id", id.toString());
            entry.addProperty("name", name.apply(id));
            if (items) {
                Item item = BuiltInRegistries.ITEM.get(id);
                entry.addProperty("craftable", companions.quests().recipes().makes(item));
            }
            results.add(entry);
        });
        JsonObject json = new JsonObject();
        json.addProperty("total", found.size());
        json.add("results", results);
        return json;
    }

    /** Ignora maiúsculas, acentos e o "_" dos IDs. */
    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('_', ' ').toLowerCase(Locale.ROOT);
    }
}
