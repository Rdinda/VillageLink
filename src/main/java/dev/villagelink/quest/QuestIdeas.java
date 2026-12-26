package dev.villagelink.quest;

import dev.villagelink.quest.Quest.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.BiPredicate;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;

/** As missões sem IA. Só pedem o que o jogador já tem como fazer. */
final class QuestIdeas {
    private static final int COLLECT_COUNT = 8;
    /** Quem já pegou isto sabe onde conseguir mais. */
    private static final int KNOWN_COUNT = 16;
    private static final int[] BIOME_DISTANCES = {300, 600, 900};

    /** @param details o que a fala do assunto {@code quest.<tipo>} menciona */
    record Idea(Type type, String target, int count, Object... details) {}

    private final Recipes recipes;
    private final Random random;

    QuestIdeas(Recipes recipes, Random random) {
        this.recipes = recipes;
        this.random = random;
    }

    /** @param taken o que já é missão ou acabou de ser trocado */
    Idea pick(ServerPlayer player, Set<String> visited, BiPredicate<Type, String> taken) {
        List<List<Idea>> kinds = new ArrayList<>(List.of(crafts(player), collections(player), dimensions(player, visited), biomes(player)));
        Collections.shuffle(kinds, random);
        // O que qualquer vila tem. São mais do que podem estar tomados ao mesmo tempo, então sempre sobra um.
        kinds.add(List.of(collect(Items.BREAD, 3), collect(Items.WHEAT, 8), collect(Items.EGG, 4), collect(Items.WHITE_WOOL, 2)));
        for (List<Idea> kind : kinds) {
            List<Idea> free = kind.stream().filter(idea -> !taken.test(idea.type(), idea.target())).toList();
            if (!free.isEmpty()) {
                return free.get(random.nextInt(free.size()));
            }
        }
        throw new IllegalStateException("Every idea is taken");
    }

    /** Receitas nunca feitas cujos ingredientes o jogador já teve. */
    private List<Idea> crafts(ServerPlayer player) {
        Set<Item> known = known(player);
        List<Idea> ideas = new ArrayList<>();
        recipes.index().forEach((item, ways) -> {
            if (Goals.crafted(player, item) == 0 && !known.contains(item) && ways.stream().anyMatch(way -> canMake(way, known))) {
                String id = id(item);
                ideas.add(new Idea(Type.CRAFT, id, 1, Goals.name(Type.CRAFT, id)));
            }
        });
        return ideas;
    }

    private static boolean canMake(Recipe<?> recipe, Set<Item> known) {
        try {
            List<Ingredient> ingredients = recipe.getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();
            return !ingredients.isEmpty() && ingredients.stream().allMatch(ingredient -> {
                for (ItemStack option : ingredient.getItems()) {
                    if (known.contains(option.getItem())) {
                        return true;
                    }
                }
                return false;
            });
        } catch (RuntimeException e) {
            // Uma receita de mod com defeito só fica de fora.
            return false;
        }
    }

    private static Set<Item> known(ServerPlayer player) {
        Set<Item> known = new LinkedHashSet<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (pickedUp(player, item) > 0 || Goals.crafted(player, item) > 0) {
                known.add(item);
            }
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            known.add(player.getInventory().getItem(slot).getItem());
        }
        known.remove(Items.AIR);
        return known;
    }

    private static List<Idea> collections(ServerPlayer player) {
        List<Idea> ideas = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = item.getDefaultInstance();
            if (pickedUp(player, item) + Goals.crafted(player, item) >= KNOWN_COUNT && stack.getMaxStackSize() == Item.DEFAULT_MAX_STACK_SIZE
                    && stack.getRarity() == Rarity.COMMON && !Goals.hasOwnUse(item)) {
                ideas.add(collect(item, COLLECT_COUNT));
            }
        }
        return ideas;
    }

    private static Idea collect(Item item, int count) {
        return new Idea(Type.COLLECT, id(item), count, count, Goals.name(Type.COLLECT, id(item)));
    }

    /** O Nether depois do primeiro diamante e o End depois da vara de blaze. */
    private static List<Idea> dimensions(ServerPlayer player, Set<String> visited) {
        List<Idea> ideas = new ArrayList<>();
        if (achieved(player, "story/mine_diamond") && !achieved(player, "story/enter_the_nether")) {
            dimension(player, Level.NETHER, visited, ideas);
        }
        if (achieved(player, "nether/obtain_blaze_rod") && !achieved(player, "story/enter_the_end")) {
            dimension(player, Level.END, visited, ideas);
        }
        return ideas;
    }

    private static void dimension(ServerPlayer player, ResourceKey<Level> dimension, Set<String> visited, List<Idea> ideas) {
        String id = dimension.location().toString();
        if (player.server.getLevel(dimension) != null && !visited.contains(id)) {
            ideas.add(new Idea(Type.VISIT_DIMENSION, id, 1, Goals.name(Type.VISIT_DIMENSION, id)));
        }
    }

    private static boolean achieved(ServerPlayer player, String id) {
        AdvancementHolder advancement = player.server.getAdvancements().get(ResourceLocation.withDefaultNamespace(id));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    /** Poucas amostras do gerador, sem carregar nem procurar terreno. */
    private static List<Idea> biomes(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        List<Idea> ideas = new ArrayList<>();
        if (level.dimension() != Level.OVERWORLD) {
            return ideas;
        }
        BlockPos here = player.blockPosition();
        int height = QuartPos.fromBlock(level.getSeaLevel());
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            for (int distance : BIOME_DISTANCES) {
                BlockPos there = here.relative(direction, distance);
                level.getUncachedNoiseBiome(QuartPos.fromBlock(there.getX()), height, QuartPos.fromBlock(there.getZ()))
                        .unwrapKey().map(key -> key.location().toString())
                        .filter(id -> !level.getBiome(here).is(ResourceLocation.parse(id)))
                        .filter(id -> ideas.stream().noneMatch(idea -> idea.target().equals(id)))
                        .ifPresent(id -> ideas.add(new Idea(Type.VISIT_BIOME, id, 1, Goals.name(Type.VISIT_BIOME, id),
                                Component.translatable("villagelink.direction." + direction.getName()))));
            }
        }
        return ideas;
    }

    private static int pickedUp(ServerPlayer player, Item item) {
        return player.getStats().getValue(Stats.ITEM_PICKED_UP.get(item));
    }

    private static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }
}
