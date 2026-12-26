package dev.villagelink.gametest;

import dev.villagelink.VillageLink;
import dev.villagelink.companion.Companion;
import dev.villagelink.companion.Companions;
import dev.villagelink.companion.Inbox;
import dev.villagelink.companion.Memories.Kind;
import dev.villagelink.companion.Mood;
import dev.villagelink.quest.QuestLog;
import dev.villagelink.village.VillageData;
import dev.villagelink.world.PageApi;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A vida do companheiro. Cada teste tem o próprio, separado do que o mundo guarda. */
@GameTestHolder(VillageLink.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CompanionGameTests {
    private static final String TEMPLATE = "gametest_empty";

    private CompanionGameTests() {}

    @GameTest(template = TEMPLATE)
    public static void survivesSavingAndLoading(GameTestHelper helper) {
        Companions companions = companion(helper);
        companions.receive(new ItemStack(Items.BREAD));
        companions.remember("Gosta de torres");
        companions.hear("oi");
        companions.tick();
        Companion before = companions.companion();
        Companion after = Companion.load(before.save(new CompoundTag(), helper.getLevel().registryAccess()));
        helper.assertValueEqual(after.name(), "Tito", "nome");
        helper.assertValueEqual(after.traits(), before.traits(), "traços");
        helper.assertValueEqual(after.friendship().points(), before.friendship().points(), "amizade");
        helper.assertValueEqual(after.memories(), before.memories(), "lembranças");
        helper.assertValueEqual(after.lines(), before.lines(), "conversa");
        helper.assertValueEqual(after.position(), before.position(), "posição");
        helper.assertTrue(after.isBody(companions.body().orElseThrow().getUUID()), "corpo");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void answersWithoutAnAi(GameTestHelper helper) {
        Companions companions = companion(helper);
        int before = companions.companion().lines().size();
        companions.hear("oi");
        companions.tick();
        List<Companion.Line> lines = companions.companion().lines();
        helper.assertValueEqual(lines.size(), before + 2, "a pergunta e a resposta");
        helper.assertTrue(lines.get(before).player(), "primeiro o jogador");
        helper.assertFalse(lines.getLast().text().contains("villagelink."), "sem tradução: " + lines.getLast().text());
        companions.tick();
        helper.assertValueEqual(companions.companion().lines().size(), before + 2, "responde uma vez só");
        helper.succeed();
    }

    /** Com o jogo pausado não há ticks, só as consultas da página. */
    @GameTest(template = TEMPLATE)
    public static void answersThePageWhilePaused(GameTestHelper helper) throws Exception {
        Companions companions = companion(helper);
        PageApi page = new PageApi(helper.getLevel().getServer(), companions);
        page.post("talk", "oi");
        page.get("village", Map.of());
        helper.assertFalse(companions.companion().lines().getLast().player(), "a última fala é dele");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void leavesTheAnswerToTheAi(GameTestHelper helper) throws InterruptedException {
        Companions companions = companion(helper);
        companions.inbox().listen(Duration.ZERO);
        int before = companions.companion().lines().size();
        companions.hear("oi");
        companions.tick();
        helper.assertValueEqual(companions.companion().lines().size(), before + 1, "espera a IA");
        helper.assertValueEqual(companions.inbox().listen(Duration.ZERO).messages(), List.of("oi"), "a IA recebe a mensagem");
        companions.say("§cOlá,\n viajante!");
        helper.assertValueEqual(companions.companion().lines().getLast().text(), "Olá, viajante!", "só texto puro");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void acceptsThreeGiftsADay(GameTestHelper helper) {
        Companions companions = companion(helper);
        ItemStack bread = new ItemStack(Items.BREAD, 5);
        for (int i = 0; i < 3; i++) {
            helper.assertTrue(companions.receive(bread), "aceita");
        }
        helper.assertFalse(companions.receive(bread), "chega por hoje");
        helper.assertValueEqual(bread.getCount(), 2, "o que ele recusa fica com o jogador");
        helper.assertValueEqual(companions.companion().friendship().points(), 19, "amizade");
        helper.assertValueEqual(companions.mood(), Mood.HAPPY, "humor");
        helper.assertValueEqual(memories(companions, Kind.GIFT), 1L, "uma lembrança por dia");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void countsABeatingOnce(GameTestHelper helper) {
        Companions companions = companion(helper);
        companions.hurt();
        companions.hurt();
        helper.assertValueEqual(companions.companion().friendship().points(), 0, "amizade");
        helper.assertValueEqual(companions.mood(), Mood.HURT, "humor");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void aNameTagRenames(GameTestHelper helper) {
        Companions companions = companion(helper);
        companions.body().orElseThrow().setCustomName(Component.literal("Nico"));
        companions.tick();
        helper.assertValueEqual(companions.companion().name(), "Nico", "nome");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void memoriesPassToTheNextVillager(GameTestHelper helper) {
        Companions companions = companion(helper);
        companions.remember("Gosta de torres");
        companions.lost();
        helper.assertFalse(companions.companion().hasBody(), "sem corpo");
        helper.assertTrue(companions.companion().exists(), "ainda lembrado");
        Villager next = helper.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 2, 2);
        companions.adopt(next, "Tito");
        helper.assertTrue(companions.companion().isBody(next.getUUID()), "outro corpo");
        helper.assertValueEqual(memories(companions, Kind.NOTE), 1L, "as mesmas lembranças");
        helper.assertValueEqual(memories(companions, Kind.MET), 1L, "um só encontro");
        helper.succeed();
    }

    private static long memories(Companions companions, Kind kind) {
        return companions.companion().memories().stream().filter(memory -> memory.kind() == kind).count();
    }

    private static Companions companion(GameTestHelper helper) {
        Companions companions = new Companions(helper.getLevel().getServer(), new Companion(), new QuestLog(), new VillageData(), new Inbox());
        companions.adopt(helper.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 2, 1), "Tito");
        return companions;
    }
}
