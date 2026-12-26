package dev.villagelink.gametest;

import com.google.gson.JsonObject;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.context.ParsedArgument;
import com.mojang.brigadier.tree.CommandNode;
import dev.villagelink.Problem;
import dev.villagelink.VillageLink;
import dev.villagelink.VillageLinkServer;
import dev.villagelink.companion.Companion;
import dev.villagelink.companion.Companions;
import dev.villagelink.companion.Inbox;
import dev.villagelink.companion.Memories.Kind;
import dev.villagelink.companion.Mood;
import dev.villagelink.quest.Quest;
import dev.villagelink.quest.Quest.Type;
import dev.villagelink.quest.QuestLog;
import dev.villagelink.quest.Quests;
import dev.villagelink.village.VillageData;
import dev.villagelink.world.PageApi;
import dev.villagelink.world.PlayerProgressTool;
import java.lang.reflect.InvocationTargetException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** As missões, com um jogador e um companheiro próprios em cada teste. */
@GameTestHolder(VillageLink.MOD_ID)
@PrefixGameTestTemplate(false)
public final class QuestGameTests {
    private static final String TEMPLATE = "gametest_empty";

    private QuestGameTests() {}

    @GameTest(template = TEMPLATE)
    public static void deliversEvenAfterThreeGifts(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Quests quests = companions.quests();
            for (int i = 0; i < 3; i++) {
                companions.receive(new ItemStack(Items.APPLE));
            }
            int friendship = companions.companion().friendship().points();
            Quest quest = quests.propose(player, Type.COLLECT, "bread", 20, "Festa", "Traz pão?");
            helper.assertFalse(quests.deliver(player, new ItemStack(Items.BREAD)), "ainda não aceita");
            quests.accept(player, quest.id());
            ItemStack bread = new ItemStack(Items.BREAD, 12);
            helper.assertTrue(quests.deliver(player, bread) && bread.isEmpty(), "entrega parcial");
            helper.assertValueEqual(quests.accepted().getFirst().progress(), 12, "progresso");
            helper.assertFalse(quests.deliver(player, new ItemStack(Items.APPLE)), "outro item continua sendo presente");
            bread = new ItemStack(Items.BREAD, 12);
            quests.deliver(player, bread);
            helper.assertValueEqual(bread.getCount(), 4, "só fica com o que falta");
            helper.assertTrue(quests.accepted().isEmpty(), "concluída");
            helper.assertValueEqual(companions.companion().friendship().points(), friendship + 2, "amizade");
            helper.assertValueEqual(player.totalExperience, 20, "experiência");
            helper.assertTrue(companions.companion().memories().stream()
                    .anyMatch(memory -> memory.kind() == Kind.QUEST && memory.value().equals("Festa")), "lembrança");
        });
    }

    /** O shift-clique fabrica várias de uma vez, e o que foi feito antes de aceitar não conta. */
    @GameTest(template = TEMPLATE)
    public static void countsShiftClickedCrafts(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Quests quests = companions.quests();
            craftPlanks(player, 1);
            Quest quest = quests.propose(player, Type.CRAFT, "minecraft:oak_planks", 24, "Tábuas", "Faz tábuas?");
            quests.accept(player, quest.id());
            craftPlanks(player, 5);
            quests.tick(player);
            helper.assertValueEqual(quests.accepted().getFirst().progress(), 20, "progresso");
            craftPlanks(player, 1);
            quests.tick(player);
            helper.assertTrue(quests.accepted().isEmpty(), "concluída");
        });
    }

    /** O jogador vai longe, então a missão anda mesmo sem o companheiro carregado. */
    @GameTest(template = TEMPLATE, batch = "biome")
    public static void visitsWithTheCompanionUnloaded(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Quests quests = companions.quests();
            Quest quest = quests.propose(player, Type.VISIT_BIOME, "minecraft:cherry_grove", 9, "Flores", "Vai lá?");
            helper.assertValueEqual(quest.count(), 1, "visita não tem quantidade");
            quests.accept(player, quest.id());
            companions.tick();
            helper.assertValueEqual(quests.accepted().size(), 1, "ainda não chegou");
            companions.body().orElseThrow().remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
            helper.assertTrue(companions.body().isEmpty() && companions.companion().hasBody(), "descarregado");
            BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
            player.teleportTo(pos.getX(), pos.getY(), pos.getZ());
            helper.setBiome(Biomes.CHERRY_GROVE);
            companions.tick();
            helper.assertTrue(quests.accepted().isEmpty(), "concluída");
        });
    }

    @GameTest(template = TEMPLATE)
    public static void refusingOnlyChangesTheMood(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Quests quests = companions.quests();
            int friendship = companions.companion().friendship().points();
            Quest first = quests.propose(player, Type.COLLECT, "minecraft:bread", 1, "Pão", "Pão?");
            quests.another(player, first.id());
            Quest second = quests.proposal().orElseThrow();
            helper.assertFalse(second.target().equals("minecraft:bread"), "outra");
            refused(helper, "quest_gone", () -> quests.accept(player, first.id()));
            quests.refuse(second.id());
            helper.assertTrue(quests.proposal().isEmpty(), "sem proposta");
            helper.assertValueEqual(companions.companion().friendship().points(), friendship, "amizade");
            helper.assertTrue(companions.mood() == Mood.GLOOMY || companions.mood() == Mood.SCARED, "humor: " + companions.mood());
        });
    }

    @GameTest(template = TEMPLATE)
    public static void refusesImpossibleQuests(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Quests quests = companions.quests();
            refused(helper, "quest_target", () -> quests.propose(player, Type.COLLECT, "create:wrench", 1, "a", "b"));
            refused(helper, "quest_target", () -> quests.propose(player, Type.COLLECT, "Not an ID", 1, "a", "b"));
            refused(helper, "quest_target", () -> quests.propose(player, Type.VISIT_DIMENSION, "minecraft:moon", 1, "a", "b"));
            refused(helper, "quest_target", () -> quests.propose(player, Type.VISIT_STRUCTURE, "minecraft:moon", 1, "a", "b"));
            refused(helper, "quest_recipe", () -> quests.propose(player, Type.CRAFT, "minecraft:bedrock", 1, "a", "b"));
            refused(helper, "quest_item", () -> quests.propose(player, Type.COLLECT, "minecraft:name_tag", 1, "a", "b"));
            refused(helper, "quest_count", () -> quests.propose(player, Type.COLLECT, "minecraft:bread", 257, "a", "b"));
            refused(helper, "quest_reached", () -> quests.propose(player, Type.VISIT_DIMENSION, "minecraft:overworld", 1, "a", "b"));
            refused(helper, "quest_build", () -> quests.propose(player, Type.BUILD, "999", 1, "a", "b"));
            refused(helper, "too_long", () -> quests.propose(player, Type.COLLECT, "minecraft:bread", 1, "a".repeat(61), "b"));
            helper.assertTrue(quests.proposal().isEmpty(), "nada foi proposto");
            for (String item : List.of("bread", "apple", "stick")) {
                quests.accept(player, quests.propose(player, Type.COLLECT, item, 1, "a", "b").id());
                if (item.equals("bread")) {
                    refused(helper, "quest_repeated", () -> quests.propose(player, Type.COLLECT, "minecraft:bread", 5, "a", "b"));
                }
            }
            refused(helper, "quest_full", () -> quests.propose(player, Type.COLLECT, "minecraft:dirt", 1, "a", "b"));
            refused(helper, "quest_full", () -> quests.ask(player));
            quests.abandon(quests.accepted().getFirst().id());
            quests.propose(player, Type.COLLECT, "minecraft:dirt", 1, "a", "b");
            refused(helper, "quest_pending", () -> quests.propose(player, Type.COLLECT, "minecraft:sand", 1, "a", "b"));
        });
    }

    /** Sem IA, uma por dia do jogo quando o jogador está perto, e nunca no dia do encontro. */
    @GameTest(template = TEMPLATE)
    public static void offersOneQuestADayWithoutAnAi(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Quests quests = companions.quests();
            quests.tick(player);
            helper.assertTrue(quests.proposal().isEmpty(), "não no dia do encontro");
            quests.ask(player);
            Quest quest = quests.proposal().orElseThrow();
            helper.assertTrue(quest.title().isEmpty(), "missão do próprio mod");
            for (int i = 0; i < Quests.MAX_ACCEPTED; i++) {
                quests.another(player, quests.proposal().orElseThrow().id());
                quests.accept(player, quests.proposal().orElseThrow().id());
                if (quests.canAsk()) {
                    quests.ask(player);
                }
            }
            helper.assertValueEqual(quests.accepted().size(), Quests.MAX_ACCEPTED, "nunca falta uma ideia");
            helper.assertFalse(companions.companion().lines().getLast().text().contains("villagelink."), "fala traduzida");
        });
    }

    /** As ideias saem do que o jogador já teve nas mãos. */
    @GameTest(template = TEMPLATE)
    public static void ownQuestsAreWithinReach(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Quests quests = companions.quests();
            player.awardStat(Stats.ITEM_PICKED_UP.get(Items.OAK_LOG), 20);
            boolean collected = false;
            boolean crafted = false;
            for (int i = 0; i < 60; i++) {
                quests.ask(player);
                Quest quest = quests.proposal().orElseThrow();
                collected |= quest.type() == Type.COLLECT && quest.target().equals("minecraft:oak_log");
                crafted |= quest.type() == Type.CRAFT;
                helper.assertFalse(quest.type() == Type.VISIT_DIMENSION, "o Nether ainda está longe");
                helper.assertTrue(quest.type() != Type.CRAFT
                        || List.of("minecraft:oak_planks", "minecraft:oak_wood", "minecraft:charcoal").contains(quest.target()), quest.target());
                quests.refuse(quest.id());
            }
            helper.assertTrue(collected && crafted, "coletar e fabricar");
        });
    }

    /** A IA que não responde ao pedido é substituída sem nenhum tick, porque o jogo pode estar pausado. */
    @GameTest(template = TEMPLATE)
    public static void aLateAiGivesWayToAnOwnQuest(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            PageApi page = new PageApi(helper.getLevel().getServer(), companions);
            companions.inbox().listen(Duration.ZERO);
            page.post("quest", "ask");
            helper.assertTrue(companions.quests().proposal().isEmpty() && !companions.quests().canAsk(), "espera a IA");
            helper.assertValueEqual(companions.inbox().listen(Duration.ZERO).messages(), List.of("(The player asks for a quest)"), "pedido");
            companions.quests().giveUp(player);
            Quest quest = companions.quests().proposal().orElseThrow();
            String village = new String(page.get("village", Map.of()).orElseThrow().body(), java.nio.charset.StandardCharsets.UTF_8);
            helper.assertTrue(village.contains("\"proposed\":{\"id\":" + quest.id()), village);
            page.post("quest", "accept " + quest.id());
            helper.assertValueEqual(companions.quests().accepted().size(), 1, "aceita pela página");
            page.post("quest", "abandon " + quest.id());
            helper.assertTrue(companions.quests().accepted().isEmpty(), "desistiu pela página");
        });
    }

    @GameTest(template = TEMPLATE)
    public static void survivesSavingAndLoading(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        QuestLog log = new QuestLog();
        Companions companions = companions(helper, log, player);
        Quests quests = companions.quests();
        quests.accept(player, quests.propose(player, Type.COLLECT, "minecraft:bread", 8, "Pão", "Pão?").id());
        quests.deliver(player, new ItemStack(Items.BREAD, 3));
        quests.propose(player, Type.VISIT_STRUCTURE, "minecraft:village_plains", 1, "Vizinhos", "Vai lá?");
        quests.tick(player);
        CompoundTag saved = log.save(new CompoundTag(), helper.getLevel().registryAccess());
        QuestLog loaded = QuestLog.load(saved);
        helper.assertValueEqual(loaded.accepted(), log.accepted(), "aceitas");
        helper.assertValueEqual(loaded.proposal(), log.proposal(), "proposta");
        helper.assertValueEqual(companions(helper, loaded, player).quests().visited(), quests.visited(), "dimensões");
        saved.getList("accepted", 10).getCompound(0).putString("type", "DANCE");
        helper.assertTrue(QuestLog.load(saved).accepted().isEmpty(), "a ilegível sai");
        helper.assertTrue(QuestLog.load(saved).proposal().isPresent(), "e as outras ficam");
        leave(player);
        helper.succeed();
    }

    /** Um mundo da primeira etapa não tem missões nem o humor de uma recusa. */
    @GameTest(template = TEMPLATE)
    public static void opensAWorldFromTheFirstStage(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            CompoundTag saved = companions.companion().save(new CompoundTag(), helper.getLevel().registryAccess());
            saved.remove("disappointed_until");
            Companion loaded = Companion.load(saved);
            helper.assertValueEqual(loaded.name(), "Tito", "nome");
            helper.assertValueEqual(loaded.memories(), companions.companion().memories(), "lembranças");
        });
    }

    @GameTest(template = TEMPLATE)
    public static void describesTheProgress(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            craftPlanks(player, 2);
            companions.quests().tick(player);
            JsonObject json = PlayerProgressTool.describe(player, companions);
            helper.assertValueEqual(json.getAsJsonObject("crafted").getAsJsonObject("items").get("minecraft:oak_planks").getAsInt(), 8, "fabricados");
            helper.assertValueEqual(json.getAsJsonArray("dimensions_visited").toString(), "[\"minecraft:overworld\"]", "dimensões");
            helper.assertTrue(json.getAsJsonObject("advancements").get("total").getAsInt() > 50, "conquistas");
            helper.assertTrue(json.getAsJsonObject("advancements").getAsJsonArray("within_reach").toString().contains("minecraft:story/root"),
                    "primeira conquista");
            helper.assertValueEqual(json.has("ftb_quests"), ModList.get().isLoaded("ftbquests"), "FTB Quests");
            if (json.has("ftb_quests")) {
                VillageLink.LOGGER.info("FTB Quests: {}", json.get("ftb_quests"));
            }
        });
    }

    /** Cada botão do chat leva a um comando que existe e que faz o que diz. */
    @GameTest(template = TEMPLATE, batch = "buttons")
    public static void theChatButtonsWork(GameTestHelper helper) throws Exception {
        ServerPlayer player = player(helper);
        try {
            Companions companions = VillageLinkServer.companions().orElseThrow();
            companions.adopt(helper.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 2, 1), "Tito");
            Quests quests = companions.quests();
            helper.assertValueEqual(press(player, quests), 1, "pedir");
            helper.assertValueEqual(press(player, quests), 3, "aceitar, recusar e pedir outra");
            helper.assertValueEqual(quests.accepted().size(), 1, "aceita");
            helper.assertValueEqual(press(player, quests), 2, "desistir e pedir");
            helper.assertTrue(quests.accepted().isEmpty(), "desistiu");
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    /** Aperta o primeiro botão. Devolve quantos havia. O servidor de testes não tem dono, então a permissão fica de fora. */
    private static int press(ServerPlayer player, Quests quests) throws Exception {
        List<String> commands = new ArrayList<>();
        quests.overview().visit((style, text) -> {
            if (style.getClickEvent() != null) {
                commands.add(style.getClickEvent().getValue());
            }
            return Optional.empty();
        }, Style.EMPTY);
        for (String command : commands) {
            node(player, command);
        }
        String[] words = commands.getFirst().substring(1).split(" ");
        var context = new CommandContextBuilder<>(player.server.getCommands().getDispatcher(), player.createCommandSourceStack(),
                player.server.getCommands().getDispatcher().getRoot(), 0);
        if (words.length > 3) {
            context.withArgument("id", new ParsedArgument<>(0, 0, Integer.parseInt(words[3])));
        }
        node(player, commands.getFirst()).getCommand().run(context.build(commands.getFirst()));
        return commands.size();
    }

    private static CommandNode<CommandSourceStack> node(ServerPlayer player, String command) {
        CommandNode<CommandSourceStack> node = player.server.getCommands().getDispatcher().getRoot();
        for (String word : command.substring(1).split(" ")) {
            node = Optional.ofNullable(node.getChild(word.matches("\\d+") ? "id" : word)).orElseThrow(() -> new IllegalStateException(command));
        }
        return node;
    }

    /** Só roda com o BuildLink em run-gametest/mods. */
    @GameTest(template = TEMPLATE, batch = "buildlink")
    public static void buildsWithBuildLink(GameTestHelper helper) {
        if (!ModList.get().isLoaded("buildlink")) {
            helper.succeed();
            return;
        }
        play(helper, (companions, player) -> {
            Quests quests = companions.quests();
            int rejected = preview(helper);
            quests.accept(player, quests.propose(player, Type.BUILD, "" + rejected, 1, "Torre", "Vamos construir?").id());
            helper.assertValueEqual(quests.accepted().size(), 1, "espera a prévia");
            buildLink("reject", rejected);
            quests.tick(player);
            helper.assertTrue(quests.accepted().isEmpty() && player.totalExperience == 0, "recusada não vale nada");
            int approved = preview(helper);
            quests.accept(player, quests.propose(player, Type.BUILD, "" + approved, 1, "Torre", "Vamos construir?").id());
            buildLink("approve", approved);
            quests.tick(player);
            helper.assertValueEqual(player.totalExperience, 20, "experiência");
            refused(helper, "quest_build", () -> quests.propose(player, Type.BUILD, "" + approved, 1, "Torre", "De novo?"));
        });
    }

    private static int preview(GameTestHelper helper) throws ReflectiveOperationException {
        Object proposals = proposals();
        Object proposal = proposals.getClass().getMethod("propose", String.class, ServerLevel.class, Map.class).invoke(proposals, "Torre",
                helper.getLevel(), Map.of(helper.absolutePos(new BlockPos(2, 3, 2)), Blocks.STONE.defaultBlockState()));
        return (int) proposal.getClass().getMethod("id").invoke(proposal);
    }

    private static void buildLink(String action, int id) throws ReflectiveOperationException {
        proposals().getClass().getMethod(action, int.class).invoke(proposals(), id);
    }

    private static Object proposals() throws ReflectiveOperationException {
        Object connection = ((Optional<?>) Class.forName("dev.buildlink.BuildLinkServer").getMethod("connection").invoke(null)).orElseThrow();
        return connection.getClass().getMethod("proposals").invoke(connection);
    }

    private static void craftPlanks(ServerPlayer player, int logs) {
        player.inventoryMenu.getSlot(1).set(new ItemStack(Items.OAK_LOG, logs));
        player.inventoryMenu.clicked(0, 0, ClickType.QUICK_MOVE, player);
    }

    private interface Script {
        void run(Companions companions, ServerPlayer player) throws Exception;
    }

    private static void play(GameTestHelper helper, Script script) {
        ServerPlayer player = player(helper);
        try {
            script.run(companions(helper, new QuestLog(), player), player);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper) {
        return helper.makeMockServerPlayerInLevel();
    }

    private static void leave(ServerPlayer player) {
        player.server.getPlayerList().remove(player);
    }

    private static Companions companions(GameTestHelper helper, QuestLog log, ServerPlayer player) {
        Companions companions = new Companions(helper.getLevel().getServer(), new Companion(), log, new VillageData(), new Inbox(), () -> Optional.of(player));
        companions.adopt(helper.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 2, 1), "Tito");
        return companions;
    }

    private static void refused(GameTestHelper helper, String problem, Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException | IllegalStateException e) {
            String key = Problem.describe(e).getContents().toString();
            helper.assertTrue(key.contains("villagelink.problem." + problem), problem + ": " + key);
            return;
        }
        helper.fail("Devia recusar: " + problem);
    }
}
