package dev.villagelink.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.villagelink.VillageLink;
import dev.villagelink.VillageLinkServer;
import dev.villagelink.companion.Companions;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** O companheiro do mundo aberto, por HTTP e pelos eventos do jogo. Um lote por teste, porque ele é um só. */
@GameTestHolder(VillageLink.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ConnectionGameTests {
    private static final String TEMPLATE = "gametest_empty";
    /** O servidor de testes não espera entre ticks, então o limite precisa ser folgado. */
    private static final int TIMEOUT_TICKS = 1_000_000;

    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    private ConnectionGameTests() {}

    /** O jogador fala pela página, a IA ouve, responde e guarda uma lembrança; a página mostra tudo. */
    @GameTest(template = TEMPLATE, timeoutTicks = TIMEOUT_TICKS, batch = "conversation")
    public static void talksThroughTheAi(GameTestHelper helper) {
        adopt(helper);
        var connection = VillageLinkServer.connection().orElseThrow();
        CompletableFuture<String> heard = tool("listen", "{}");
        // A página responde durante a escuta, e a chave da IA não vale nela.
        CompletableFuture<String> village = CompletableFuture
                .runAsync(ConnectionGameTests::waitForListener)
                .thenCompose(done -> page("talk", connection.mcpToken(), "não sou o jogador"))
                .thenCompose(refused -> {
                    check(refused.statusCode() == 401, "a IA não fala pelo jogador");
                    return page("talk", connection.pageToken(), "Olá, Tito!");
                })
                .thenCompose(accepted -> {
                    check(accepted.statusCode() == 204, "a página fala: " + accepted.body());
                    return heard;
                })
                .thenCompose(messages -> {
                    check(messages.equals("{\"messages\":[\"Olá, Tito!\"]}"), messages);
                    return tool("say", "{\"text\":\"Bom dia!\"}");
                })
                .thenCompose(said -> tool("remember", "{\"fact\":\"Prometeu uma torre\"}"))
                .thenCompose(saved -> page("village", connection.pageToken(), null))
                .thenApply(HttpResponse::body);
        helper.succeedWhen(() -> {
            helper.assertTrue(village.isDone(), "sem resposta");
            JsonObject companion = JsonParser.parseString(village.join()).getAsJsonObject().getAsJsonObject("companion");
            helper.assertValueEqual(companion.get("name").getAsString(), "Tito", "nome");
            String lines = companion.get("lines").toString();
            helper.assertTrue(lines.contains("Olá, Tito!") && lines.contains("Bom dia!"), lines);
            helper.assertTrue(companion.get("memories").toString().contains("Prometeu uma torre"), "lembrança");
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = TIMEOUT_TICKS, batch = "silence")
    public static void listeningEndsWithoutMessages(GameTestHelper helper) {
        adopt(helper);
        CompletableFuture<String> heard = tool("listen", "{}");
        helper.succeedWhen(() -> {
            helper.assertTrue(heard.isDone(), "sem resposta");
            helper.assertValueEqual(heard.join(), "{\"messages\":[]}", "nada foi dito");
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = TIMEOUT_TICKS, batch = "state")
    public static void describesTheCompanion(GameTestHelper helper) {
        adopt(helper);
        CompletableFuture<String> state = tool("companion_state", "{}");
        CompletableFuture<String> refused = tool("say", "{\"text\":\"" + "x".repeat(Companions.MAX_SPEECH + 1) + "\"}");
        helper.succeedWhen(() -> {
            helper.assertTrue(state.isDone() && refused.isDone(), "sem resposta");
            JsonObject json = JsonParser.parseString(state.join()).getAsJsonObject();
            helper.assertValueEqual(json.get("name").getAsString(), "Tito", "nome");
            helper.assertValueEqual(json.get("profession").getAsString(), "minecraft:none", "profissão");
            helper.assertValueEqual(json.getAsJsonArray("traits").size(), 2, "traços");
            helper.assertTrue(json.getAsJsonObject("position").get("current").getAsBoolean(), "posição atual");
            helper.assertTrue(refused.join().contains("over 500 characters"), refused.join());
        });
    }

    /** O jogador do teste não é o dono do mundo, então só a consulta e as recusas passam por aqui. */
    @GameTest(template = TEMPLATE, timeoutTicks = TIMEOUT_TICKS, batch = "search")
    public static void searchesThePackAndKeepsDecisionsFromTheAi(GameTestHelper helper) {
        adopt(helper);
        CompletableFuture<String> items = tool("search_content", "{\"kind\":\"item\",\"query\":\"crafting table\",\"mod\":\"minecraft\"}");
        CompletableFuture<String> dimensions = tool("search_content", "{\"kind\":\"dimension\"}");
        CompletableFuture<String> structures = tool("search_content", "{\"kind\":\"structure\",\"query\":\"village\",\"limit\":2}");
        CompletableFuture<String> mods = tool("search_content", "{}");
        CompletableFuture<HttpResponse<String>> refused = page("quest", VillageLinkServer.connection().orElseThrow().mcpToken(), "ask");
        helper.succeedWhen(() -> {
            helper.assertTrue(items.isDone() && dimensions.isDone() && structures.isDone() && mods.isDone() && refused.isDone(), "sem resposta");
            helper.assertValueEqual(items.join(), "{\"total\":1,\"results\":[{\"id\":\"minecraft:crafting_table\",\"name\":\"Crafting Table\",\"craftable\":true}]}", "item");
            helper.assertTrue(dimensions.join().contains("\"id\":\"minecraft:overworld\",\"name\":\"Overworld\""), dimensions.join());
            helper.assertTrue(structures.join().contains("\"total\":5") && structures.join().contains("\"name\":\"Village Desert\""), structures.join());
            helper.assertTrue(mods.join().contains("\"id\":\"minecraft\""), mods.join());
            helper.assertValueEqual(refused.join().statusCode(), 401, "a IA não decide pelo jogador");
        });
    }

    @GameTest(template = TEMPLATE, batch = "faint")
    public static void faintsInsteadOfDying(GameTestHelper helper) {
        Villager villager = adopt(helper);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 2, 2);
        villager.hurt(helper.getLevel().damageSources().mobAttack(zombie), 1000);
        helper.assertTrue(villager.isAlive() && !villager.isRemoved(), "continua vivo");
        helper.assertTrue(companions().companion().isBody(villager.getUUID()), "continua o companheiro");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "home")
    public static void faintingKeepsTheBed(GameTestHelper helper) {
        Villager villager = adopt(helper);
        helper.setBlock(0, 2, 2, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.PART, BedPart.HEAD));
        BlockPos bed = helper.absolutePos(new BlockPos(0, 2, 2));
        PoiManager places = helper.getLevel().getPoiManager();
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(places.take(type -> type.is(PoiTypes.HOME), (type, pos) -> pos.equals(bed), bed, 1).isPresent(), "cama livre");
            villager.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(helper.getLevel().dimension(), bed));
            villager.hurt(helper.getLevel().damageSources().lava(), 1000);
            helper.assertValueEqual(places.getFreeTickets(bed), 0, "a cama continua dele");
            helper.assertTrue(villager.isAlive() && villager.blockPosition().closerThan(bed, 1.5), "acorda em casa");
            helper.assertValueEqual(companions().companion().position(), villager.blockPosition(), "posição");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "kill")
    public static void killRemovesTheBodyButNotTheMemories(GameTestHelper helper) {
        Villager villager = adopt(helper);
        villager.kill();
        helper.succeedWhen(() -> {
            helper.assertFalse(companions().companion().hasBody(), "sem corpo");
            helper.assertValueEqual(companions().companion().name(), "Tito", "nome");
        });
    }

    private static Villager adopt(GameTestHelper helper) {
        Villager villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 2, 1);
        companions().adopt(villager, "Tito");
        return villager;
    }

    private static Companions companions() {
        return VillageLinkServer.companions().orElseThrow();
    }

    private static void waitForListener() {
        while (!companions().inbox().isAttended()) {
            Thread.onSpinWait();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private static CompletableFuture<HttpResponse<String>> page(String path, String token, String body) {
        URI uri = URI.create("http://127.0.0.1:" + VillageLinkServer.connection().orElseThrow().server().port() + "/api/" + path);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).header("Authorization", "Bearer " + token);
        return CLIENT.sendAsync((body == null ? request : request.POST(BodyPublishers.ofString(body))).build(), BodyHandlers.ofString());
    }

    /** O texto que a IA recebe. */
    private static CompletableFuture<String> tool(String name, String arguments) {
        var connection = VillageLinkServer.connection().orElseThrow();
        HttpRequest request = HttpRequest.newBuilder(URI.create(connection.server().mcpUrl()))
                .header("Authorization", "Bearer " + connection.mcpToken())
                .POST(BodyPublishers.ofString("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\""
                        + name + "\",\"arguments\":" + arguments + "}}"))
                .build();
        return CLIENT.sendAsync(request, BodyHandlers.ofString())
                .thenApply(response -> JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonObject("result")
                        .getAsJsonArray("content").get(0).getAsJsonObject().get("text").getAsString());
    }
}
