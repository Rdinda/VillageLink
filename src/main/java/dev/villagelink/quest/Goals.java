package dev.villagelink.quest;

import dev.villagelink.Problem;
import dev.villagelink.compat.BuildLinkBuilds;
import dev.villagelink.quest.Quest.Type;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.structure.Structure;

/** O que cada tipo de missão pede: se o alvo serve, como se chama, quanto vale e se já foi alcançado. */
public final class Goals {
    /** Como uma missão sem título fica nas lembranças: {@code collect 8 minecraft:bread}. */
    private static final Pattern NOTE = Pattern.compile("([a-z_]+) (\\d{1,3}) (\\S+)");
    private static final int MAX_EFFORT = 5;
    private static final int COUNT_PER_EFFORT = 16;

    private Goals() {}

    /** Recusa um alvo que não existe ou uma missão que não daria para concluir. */
    static void check(MinecraftServer server, ServerPlayer player, Recipes recipes, Type type, String target, int count) {
        if (count < 1 || count > Quest.MAX_COUNT) {
            throw Problem.invalid("quest_count", Quest.MAX_COUNT);
        }
        if (type == Type.BUILD) {
            if (BuildLinkBuilds.state(build(target)) != BuildLinkBuilds.State.PENDING) {
                throw Problem.invalid("quest_build", target);
            }
            return;
        }
        ResourceLocation id = Optional.ofNullable(ResourceLocation.tryParse(target)).orElseThrow(() -> unknown(target));
        boolean exists = switch (type) {
            case COLLECT, CRAFT -> item(target).isPresent();
            case VISIT_DIMENSION -> server.getLevel(ResourceKey.create(Registries.DIMENSION, id)) != null;
            case VISIT_BIOME -> server.registryAccess().registryOrThrow(Registries.BIOME).containsKey(id);
            case VISIT_STRUCTURE -> server.registryAccess().registryOrThrow(Registries.STRUCTURE).containsKey(id);
            case BUILD -> true;
        };
        if (!exists) {
            throw unknown(target);
        }
        if (type == Type.COLLECT && hasOwnUse(item(target).orElseThrow())) {
            throw Problem.invalid("quest_item", target);
        }
        if (type == Type.CRAFT && !recipes.makes(item(target).orElseThrow())) {
            throw Problem.invalid("quest_recipe", target);
        }
        if (reached(player, type, target)) {
            throw Problem.invalid("quest_reached", target);
        }
    }

    private static IllegalArgumentException unknown(String target) {
        return Problem.invalid("quest_target", target);
    }

    /** O jogador está no lugar pedido. Uma estrutura conta quando ele entra nela. */
    static boolean reached(ServerPlayer player, Type type, String target) {
        ResourceLocation id = ResourceLocation.tryParse(target);
        if (id == null) {
            return false;
        }
        return switch (type) {
            case VISIT_DIMENSION -> player.level().dimension().location().equals(id);
            case VISIT_BIOME -> player.level().getBiome(player.blockPosition()).is(id);
            case VISIT_STRUCTURE -> {
                Structure structure = player.server.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
                yield structure != null && player.serverLevel().structureManager()
                        .getStructureWithPieceAt(player.blockPosition(), structure).isValid();
            }
            default -> false;
        };
    }

    /** O jogo conta aqui a bancada, a fornalha, a ferraria e o cortador, também com shift. */
    public static int crafted(ServerPlayer player, Item item) {
        return player.getStats().getValue(Stats.ITEM_CRAFTED.get(item));
    }

    static Optional<Item> item(String id) {
        return Optional.ofNullable(ResourceLocation.tryParse(id)).filter(BuiltInRegistries.ITEM::containsKey)
                .map(BuiltInRegistries.ITEM::get).filter(item -> item != Items.AIR);
    }

    /** Itens que já fazem algo ao clicar em um aldeão, e por isso não dá para entregar. */
    public static boolean hasOwnUse(Item item) {
        return item == Items.NAME_TAG || item == Items.LEAD || item instanceof SpawnEggItem;
    }

    static int build(String target) {
        try {
            return Integer.parseInt(target);
        } catch (NumberFormatException e) {
            throw Problem.invalid("quest_build", target);
        }
    }

    /** De 1 a 5. É o que define a recompensa, e nem a IA nem o jogador o escolhem. */
    static int effort(Type type, String target, int count) {
        return switch (type) {
            case COLLECT, CRAFT -> Math.min(MAX_EFFORT, 1 + count / COUNT_PER_EFFORT
                    + item(target).map(item -> item.getDefaultInstance().getRarity().ordinal()).orElse(0));
            case BUILD -> 2;
            case VISIT_BIOME -> 3;
            case VISIT_DIMENSION, VISIT_STRUCTURE -> MAX_EFFORT;
        };
    }

    /** O nome que o jogador vê, ou um tirado do ID quando o mod não traduz. */
    public static MutableComponent name(Type type, String target) {
        ResourceLocation id = ResourceLocation.tryParse(target);
        if (id == null) {
            return Component.literal(target);
        }
        return switch (type) {
            case COLLECT, CRAFT -> item(target).map(item -> Component.translatable(item.getDescriptionId()))
                    .orElseGet(() -> Component.literal(target));
            case VISIT_DIMENSION -> place("dimension", id);
            case VISIT_BIOME -> place("biome", id);
            case VISIT_STRUCTURE -> place("structure", id);
            case BUILD -> Component.literal(target);
        };
    }

    private static MutableComponent place(String kind, ResourceLocation id) {
        String readable = Arrays.stream(id.getPath().split("[_/]+")).filter(word -> !word.isEmpty())
                .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1)).collect(Collectors.joining(" "));
        return Component.translatableWithFallback(Util.makeDescriptionId(kind, id), readable);
    }

    public static MutableComponent objective(Type type, String target, int count) {
        String key = "villagelink.quest.goal." + type.key();
        return type.countsItems() ? Component.translatable(key, count, name(type, target))
                : Component.translatable(key, name(type, target));
    }

    public static Component title(Quest quest) {
        return quest.title().isEmpty() ? objective(quest.type(), quest.target(), quest.count()) : Component.literal(quest.title());
    }

    static String note(Quest quest) {
        return quest.title().isEmpty() ? quest.type().key() + " " + quest.count() + " " + quest.target() : quest.title();
    }

    /** O inverso de {@link #note}, no idioma do jogo. */
    public static Component describeNote(String note) {
        Matcher parts = NOTE.matcher(note);
        return parts.matches()
                ? Type.of(parts.group(1)).<Component>map(type -> objective(type, parts.group(3), Integer.parseInt(parts.group(2))))
                        .orElseGet(() -> Component.literal(note))
                : Component.literal(note);
    }
}
