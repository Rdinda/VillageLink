package dev.villagelink.gametest;

import com.google.gson.JsonParser;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.villagelink.VillageLink;
import dev.villagelink.VillageLinkServer;
import dev.villagelink.companion.Companion;
import dev.villagelink.companion.Companions;
import dev.villagelink.companion.Inbox;
import dev.villagelink.companion.Memories;
import dev.villagelink.quest.QuestLog;
import dev.villagelink.village.Reputation;
import dev.villagelink.village.Village;
import dev.villagelink.village.Village.Next;
import dev.villagelink.village.VillageData;
import dev.villagelink.village.VillageData.Kind;
import dev.villagelink.village.VillageData.Resident;
import dev.villagelink.world.PageApi;
import dev.villagelink.world.VillageInfoTool;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A vila. Quem conta aldeões e camas roda sozinho, porque a vila é maior que o espaço de um teste. */
@GameTestHolder(VillageLink.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillageGameTests {
    private static final String TEMPLATE = "gametest_empty";
    /** As duas metades de uma cama. A de cabeceira é a que o jogo conta. */
    private static final BlockPos FOOT = new BlockPos(3, 2, 2);
    private static final BlockPos HEAD = new BlockPos(3, 2, 3);
    private static final BlockPos OTHER_FOOT = new BlockPos(1, 2, 3);
    private static final BlockPos OTHER_HEAD = new BlockPos(1, 2, 4);

    private VillageGameTests() {}

    @GameTest(template = TEMPLATE, batch = "village_arrival")
    public static void aNeighborTakesTheFreeBed(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Village village = companions.village();
            village.tick();
            helper.assertValueEqual(village.next(), Next.REPUTATION, "ainda não conhecem o jogador");
            village.helped(10);
            helper.assertValueEqual(village.next(), Next.BED, "sem cama");
            bed(helper, FOOT, HEAD);
            village.update();
            helper.assertValueEqual(village.next(), Next.BED, "a primeira cama é do companheiro");
            helper.assertTrue(village.data().residents().isEmpty(), "ninguém ainda");
            bed(helper, OTHER_FOOT, OTHER_HEAD);
            village.setOpen(false);
            village.update();
            helper.assertValueEqual(village.next(), Next.CLOSED, "fechada");
            helper.assertTrue(village.data().residents().isEmpty(), "ninguém com a vila fechada");
            village.setOpen(true);
            village.update();

            Resident resident = village.data().residents().getFirst();
            Villager villager = (Villager) helper.getLevel().getEntity(resident.id());
            helper.assertValueEqual(villager.getCustomName().getString(), resident.name(), "nome");
            helper.assertValueEqual(villager.getVillagerData().getProfession(), VillagerProfession.NONE, "aprende uma profissão depois");
            BlockPos home = villager.getBrain().getMemory(MemoryModuleType.HOME).orElseThrow().pos();
            helper.assertTrue(home.equals(helper.absolutePos(HEAD)) || home.equals(helper.absolutePos(OTHER_HEAD)), "casa");
            helper.assertValueEqual(helper.getLevel().getPoiManager().getFreeTickets(home), 0, "a cama é só dele");
            helper.assertTrue(helper.getLevel().noCollision(villager), "em pé, com espaço");
            helper.assertFalse(helper.getLevel().getBlockState(villager.blockPosition().below()).isAir(), "em chão firme");
            helper.assertValueEqual(village.people().orElseThrow().size(), 2, "população");
            helper.assertTrue(companions.companion().memories().stream()
                    .anyMatch(memory -> memory.kind() == Memories.Kind.NEIGHBOR && memory.value().equals(resident.name())), "lembrança");
            village.update();
            helper.assertValueEqual(village.data().residents().size(), 1, "um de cada vez");
        });
    }

    @GameTest(template = TEMPLATE, batch = "village_own_bed")
    public static void nobodyTakesThePlayersBed(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Village village = companions.village();
            village.helped(10);
            bed(helper, FOOT, HEAD);
            bed(helper, OTHER_FOOT, OTHER_HEAD);
            player.setRespawnPosition(helper.getLevel().dimension(), helper.absolutePos(HEAD), 0, false, false);
            village.tick();
            helper.assertValueEqual(village.freeBeds(), 1, "a do jogador não conta");
            helper.assertTrue(village.data().residents().isEmpty(), "ninguém");
            player.setRespawnPosition(helper.getLevel().dimension(), null, 0, false, false);
        });
    }

    @GameTest(template = TEMPLATE, batch = "village_walled_bed")
    public static void nobodyArrivesInsideAWall(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Village village = companions.village();
            village.helped(10);
            for (BlockPos pos : BlockPos.betweenClosed(FOOT.offset(-1, -1, -1), HEAD.offset(1, 2, 1))) {
                helper.setBlock(pos, Blocks.STONE);
            }
            bed(helper, FOOT, HEAD);
            village.tick();
            helper.assertValueEqual(village.freeBeds(), 0, "sem espaço ao lado");
        });
    }

    /** Pelo caminho do jogo: abre a tela, confere o preço, troca, fecha e abre de novo. */
    @GameTest(template = TEMPLATE)
    public static void pricesFollowReputationAndTrades(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Village village = companions.village();
            village.tick();
            Villager merchant = merchant(helper);
            ServerLevel level = helper.getLevel();
            player.moveTo(merchant.position());
            Consumer<PlayerContainerEvent.Open> open = event -> {
                if (event.getEntity() == player && event.getContainer() instanceof MerchantMenu) {
                    village.price(player);
                }
            };
            Consumer<TradeWithVillagerEvent> trade = event -> {
                if (event.getEntity() == player) {
                    village.traded(event.getAbstractVillager(), event.getMerchantOffer());
                }
            };
            NeoForge.EVENT_BUS.addListener(PlayerContainerEvent.Open.class, open);
            NeoForge.EVENT_BUS.addListener(TradeWithVillagerEvent.class, trade);
            try {
                helper.assertValueEqual(costs(merchant, player), List.of(20, 10, 1), "sem reputação, o preço de sempre");
                village.helped(80);
                helper.assertValueEqual(costs(merchant, player), List.of(17, 9, 1), "com reputação");
                helper.assertValueEqual(costs(merchant, player), List.of(17, 9, 1), "não acumula");
                helper.assertValueEqual(merchant.getOffers().getFirst().getCostA().getCount(), 20, "fechado, o preço de sempre");

                merchant.mobInteract(player, InteractionHand.MAIN_HAND);
                int points = village.data().reputation().points();
                for (int i = 0; i < 12; i++) {
                    merchant.notifyTrade(merchant.getOffers().getFirst());
                }
                helper.assertValueEqual(merchant.getOffers().getFirst().getCostA().getCount(), 17, "não muda com a tela aberta");
                player.closeContainer();
                helper.assertValueEqual(village.data().reputation().points(), Math.min(100, points + 1), "uma troca por dia conta");
                // Trigo sobrando: −15% da reputação e +24% do mercado.
                helper.assertValueEqual(costs(merchant, player).getFirst(), 22, "o trigo vale menos");
                helper.assertTrue(level.getEntity(merchant.getUUID()) == merchant, "o mesmo aldeão");
            } finally {
                NeoForge.EVENT_BUS.unregister(open);
                NeoForge.EVENT_BUS.unregister(trade);
            }
        });
    }

    @GameTest(template = TEMPLATE)
    public static void reputationFallsWithViolence(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Village village = companions.village();
            village.tick();
            Villager neighbor = helper.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 2, 2);
            village.hurt(neighbor);
            village.hurt(neighbor);
            helper.assertValueEqual(village.data().reputation().points(), 15, "uma surra conta uma vez");
            village.killed(neighbor);
            helper.assertValueEqual(village.data().reputation().level(), Reputation.Level.DISTRUSTED, "nível");
            for (int i = 0; i < 5; i++) {
                village.defended(neighbor);
            }
            helper.assertValueEqual(village.data().reputation().points(), 3, "três monstros por dia");
            neighbor.setPos(neighbor.position().add(Village.RADIUS + 10, 0, 0));
            village.hurt(neighbor);
            village.killed(neighbor);
            helper.assertValueEqual(village.data().reputation().points(), 3, "longe da vila não conta");
        });
    }

    /** O comando usa o companheiro do mundo, não o do teste. */
    @GameTest(template = TEMPLATE, batch = "village_command")
    public static void theCommandShowsAndClosesTheVillage(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        try {
            Companions companions = VillageLinkServer.companions().orElseThrow();
            companions.adopt(helper.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 2, 1), "Tito");
            Village village = companions.village();
            Villager merchant = merchant(helper);
            village.tick();
            village.update();
            village.traded(merchant, wheat());
            village.traded(merchant, new MerchantOffer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.BREAD), 100, 0, 0.05F));
            String text = village.overview().getString();
            for (String part : List.of("Newcomer", "Residents: ", "Bread", "+2%", "Wheat", "-2%", "[Close the village")) {
                helper.assertTrue(text.contains(part), part + " em " + text);
            }
            helper.assertFalse(text.contains("villagelink."), "sem tradução: " + text);
            run(player, "/villagelink village close");
            helper.assertFalse(village.data().isOpen(), "fechada");
            helper.assertTrue(village.overview().getString().contains("[Open the village"), "oferece abrir");
            run(player, "/villagelink village open");
            helper.assertTrue(village.data().isOpen(), "aberta");
            run(player, "/villagelink village");
        } finally {
            player.server.getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** O servidor de testes não tem dono, então a permissão fica de fora. */
    private static void run(ServerPlayer player, String command) {
        try {
            var context = new CommandContextBuilder<>(player.server.getCommands().getDispatcher(), player.createCommandSourceStack(),
                    player.server.getCommands().getDispatcher().getRoot(), 0);
            if (QuestGameTests.node(player, command).getCommand().run(context.build(command)) != 1) {
                throw new IllegalStateException("Recusado: " + command);
            }
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Pelos eventos do jogo: o corpo muda, o morador é o mesmo. */
    @GameTest(template = TEMPLATE, batch = "village_zombie")
    public static void aZombieIsStillTheSameNeighbor(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Village village = companions.village();
            village.helped(10);
            bed(helper, FOOT, HEAD);
            bed(helper, OTHER_FOOT, OTHER_HEAD);
            village.tick();
            Resident resident = village.data().residents().getFirst();
            Consumer<EntityLeaveLevelEvent> leave = event -> {
                Entity.RemovalReason reason = event.getEntity().getRemovalReason();
                if (reason != null && reason.shouldDestroy()) {
                    village.left(event.getEntity().getUUID());
                }
            };
            Consumer<LivingConversionEvent.Post> convert = event -> village.converted(event.getEntity(), event.getOutcome());
            NeoForge.EVENT_BUS.addListener(EntityLeaveLevelEvent.class, leave);
            NeoForge.EVENT_BUS.addListener(LivingConversionEvent.Post.class, convert);
            try {
                Villager villager = (Villager) helper.getLevel().getEntity(resident.id());
                ZombieVillager zombie = villager.convertTo(EntityType.ZOMBIE_VILLAGER, false);
                EventHooks.onLivingConvert(villager, zombie);
                village.tick();
                helper.assertTrue(zombie.isPersistenceRequired(), "não some antes da cura");
                int points = village.data().reputation().points();
                village.defended(zombie);
                helper.assertValueEqual(village.data().reputation().points(), points, "matar o morador não é defesa");
                helper.assertValueEqual(village.data().residents(), List.of(new Resident(zombie.getUUID(), resident.name(), resident.day())),
                        "o mesmo morador");
                helper.assertValueEqual(village.data().events().getLast().kind(), Kind.TURNED, "acontecimento");
                ZombieVillager sick = zombie;
                Villager cured = sick.convertTo(EntityType.VILLAGER, false);
                EventHooks.onLivingConvert(sick, cured);
                village.tick();
                helper.assertTrue(village.data().resident(cured.getUUID()).isPresent(), "curado");
                helper.assertValueEqual(village.data().events().getLast().kind(), Kind.CURED, "acontecimento");
                Witch witch = cured.convertTo(EntityType.WITCH, false);
                EventHooks.onLivingConvert(cured, witch);
                witch.discard();
                village.tick();
                helper.assertTrue(village.data().residents().isEmpty(), "se foi");
                helper.assertValueEqual(village.data().events().getLast().kind(), Kind.DIED, "acontecimento");
            } finally {
                NeoForge.EVENT_BUS.unregister(leave);
                NeoForge.EVENT_BUS.unregister(convert);
            }
        });
    }

    @GameTest(template = TEMPLATE, batch = "village_save")
    public static void survivesSavingAndLoading(GameTestHelper helper) {
        play(helper, (companions, player) -> {
            Village village = companions.village();
            village.helped(12);
            bed(helper, FOOT, HEAD);
            bed(helper, OTHER_FOOT, OTHER_HEAD);
            village.tick();
            village.traded(merchant(helper), wheat());
            village.setOpen(false);
            VillageData before = village.data();
            CompoundTag saved = before.save(new CompoundTag(), helper.getLevel().registryAccess());
            VillageData after = VillageData.load(saved);
            helper.assertValueEqual(after.save(new CompoundTag(), helper.getLevel().registryAccess()), saved, "tudo igual");
            helper.assertValueEqual(after.residents(), before.residents(), "moradores");
            helper.assertValueEqual(after.residents().size(), 1, "um morador");
            helper.assertValueEqual(after.market().percents(), Map.of("minecraft:wheat", -2), "mercado");
            helper.assertValueEqual(after.reputation().points(), 33, "reputação");
            helper.assertFalse(after.isOpen(), "fechada");
        });
    }

    /** A página pode abrir e fechar a vila. A ferramenta da IA só lê. */
    @GameTest(template = TEMPLATE)
    public static void thePageAndTheAiSeeTheVillage(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Companions companions = companions(helper, player);
        companions.village().tick();
        PageApi page = new PageApi(player.server, companions);
        VillageInfoTool tool = new VillageInfoTool(player.server, companions);
        // Fora da thread do jogo, como nas conexões de verdade.
        CompletableFuture<String> seen = CompletableFuture.supplyAsync(() -> {
            try {
                page.post("arrivals", "close");
                String shown = new String(page.get("village", Map.of()).orElseThrow().body(), StandardCharsets.UTF_8);
                return shown + "\n" + tool.call(new com.google.gson.JsonObject());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen.isDone(), "respondeu");
            String[] answers = seen.join().split("\n");
            var town = JsonParser.parseString(answers[0]).getAsJsonObject().getAsJsonObject("town");
            helper.assertFalse(town.get("open").getAsBoolean(), "fechada");
            helper.assertFalse(answers[0].contains("villagelink."), "sem tradução: " + answers[0]);
            var info = JsonParser.parseString(answers[1]).getAsJsonObject();
            helper.assertValueEqual(info.getAsJsonObject("next_resident").get("status").getAsString(), "closed", "situação");
            helper.assertTrue(info.get("population").getAsInt() >= 1, "população");
            player.server.getPlayerList().remove(player);
        });
    }

    private static List<Integer> costs(Villager merchant, ServerPlayer player) {
        merchant.mobInteract(player, InteractionHand.MAIN_HAND);
        if (!(player.containerMenu instanceof MerchantMenu)) {
            throw new IllegalStateException("O comércio não abriu");
        }
        List<Integer> costs = merchant.getOffers().stream().map(offer -> offer.getCostA().getCount()).toList();
        player.closeContainer();
        return costs;
    }

    private static MerchantOffer wheat() {
        return new MerchantOffer(new ItemCost(Items.WHEAT, 20), new ItemStack(Items.EMERALD), 100, 0, 0.05F);
    }

    private static Villager merchant(GameTestHelper helper) {
        Villager villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 2, 2);
        villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.FARMER));
        MerchantOffers offers = new MerchantOffers();
        offers.add(wheat());
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 10), new ItemStack(Items.CAKE), 100, 0, 0.05F));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.BREAD), 100, 0, 0.05F));
        villager.setOffers(offers);
        return villager;
    }

    private static void bed(GameTestHelper helper, BlockPos foot, BlockPos head) {
        for (BlockPos pos : List.of(foot, head)) {
            helper.setBlock(pos.below(), Blocks.STONE);
            helper.getLevel().setBlock(helper.absolutePos(pos), Blocks.RED_BED.defaultBlockState()
                    .setValue(BedBlock.FACING, facing(helper)).setValue(BedBlock.PART, pos.equals(foot) ? BedPart.FOOT : BedPart.HEAD), 18);
        }
    }

    private static Direction facing(GameTestHelper helper) {
        BlockPos step = helper.absolutePos(HEAD).subtract(helper.absolutePos(FOOT));
        return Direction.fromDelta(step.getX(), step.getY(), step.getZ());
    }

    private interface Script {
        void run(Companions companions, ServerPlayer player);
    }

    private static void play(GameTestHelper helper, Script script) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 4, 1, 4)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        ServerPlayer player = player(helper);
        try {
            script.run(companions(helper, player), player);
        } finally {
            player.server.getPlayerList().remove(player);
            // As camas não podem sobrar para o próximo teste.
            for (BlockPos pos : List.of(FOOT, HEAD, OTHER_FOOT, OTHER_HEAD)) {
                helper.getLevel().setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(), 18);
            }
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper) {
        return helper.makeMockServerPlayerInLevel();
    }

    private static Companions companions(GameTestHelper helper, ServerPlayer player) {
        Companions companions = new Companions(player.server, new Companion(), new QuestLog(), new VillageData(), new Inbox(), () -> Optional.of(player));
        companions.adopt(helper.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 2, 1), "Tito");
        return companions;
    }
}
