package dev.villagelink;

import dev.villagelink.companion.Companion;
import dev.villagelink.companion.Companions;
import dev.villagelink.companion.Inbox;
import dev.villagelink.http.LocalServer;
import dev.villagelink.http.Tickets;
import dev.villagelink.mcp.McpProtocol;
import dev.villagelink.quest.QuestLog;
import dev.villagelink.village.VillageData;
import dev.villagelink.world.CompanionStateTool;
import dev.villagelink.world.ListenTool;
import dev.villagelink.world.PageApi;
import dev.villagelink.world.PlayerProgressTool;
import dev.villagelink.world.ProposeQuestTool;
import dev.villagelink.world.RememberTool;
import dev.villagelink.world.SayTool;
import dev.villagelink.world.SearchContentTool;
import dev.villagelink.world.VillageInfoTool;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** Mantém o companheiro e a conexão da IA enquanto houver um mundo singleplayer aberto. */
public final class VillageLinkServer {
    private static final String INSTRUCTIONS =
            "You give life to a villager companion in the Minecraft world the player has open. When the player asks you to "
                    + "be the companion, read companion_state, then loop: call listen, answer with say, and call listen "
                    + "again. Stay in character: the traits, mood, friendship and memories in companion_state shape what you "
                    + "say. Speak the player's own language, briefly, as a villager who lives in that world, and never invent "
                    + "shared memories. Save what matters with remember. When the player asks for a quest, or "
                    + "when it fits the story, read player_progress, confirm the target with search_content and call "
                    + "propose_quest with a small next step for that player. Only the player accepts or refuses. The game "
                    + "sets the reward. Read village_info to talk about the neighbors, the prices and what the player "
                    + "can do for the village to grow. You cannot give items or change the world, so do not promise it.";

    /** Vale enquanto o jogo estiver aberto e nunca vai para o disco, onde a IA poderia lê-la. */
    private static final String PAGE_TOKEN = ConnectionSettings.randomToken();

    private static volatile Companions companions;
    private static volatile Connection connection;

    private VillageLinkServer() {}

    public record Connection(LocalServer server, String mcpToken, String pageToken) {}

    /** Vazio sem um mundo singleplayer aberto. Existe mesmo que a conexão não abra. */
    public static Optional<Companions> companions() {
        return Optional.ofNullable(companions);
    }

    public static Optional<Connection> connection() {
        return Optional.ofNullable(connection);
    }

    static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        if (server.isDedicatedServer()) {
            return;
        }
        Companions opened = new Companions(server,
                server.overworld().getDataStorage().computeIfAbsent(Companion.FACTORY, Companion.FILE),
                server.overworld().getDataStorage().computeIfAbsent(QuestLog.FACTORY, QuestLog.FILE),
                server.overworld().getDataStorage().computeIfAbsent(VillageData.FACTORY, VillageData.FILE), new Inbox());
        companions = opened;
        try {
            ConnectionSettings settings = ConnectionSettings.loadOrCreate(ConnectionSettings.defaultFile());
            String version = ModList.get().getModFileById(VillageLink.MOD_ID).versionString();
            McpProtocol protocol = new McpProtocol(version, INSTRUCTIONS,
                    List.of(new CompanionStateTool(server, opened), new ListenTool(opened.inbox()),
                            new SayTool(server, opened), new RememberTool(server, opened),
                            new SearchContentTool(server, opened), new PlayerProgressTool(server, opened),
                            new ProposeQuestTool(server, opened), new VillageInfoTool(server, opened)));
            int port = Integer.getInteger("villagelink.port", settings.port());
            LocalServer http = new LocalServer(port, settings.token(), PAGE_TOKEN, protocol,
                    new PageApi(server, opened), new Tickets());
            connection = new Connection(http, settings.token(), PAGE_TOKEN);
            VillageLink.LOGGER.info("AI connection available at {}", http.mcpUrl());
        } catch (IOException e) {
            // O companheiro continua no modo clássico; /villagelink informa que a conexão está desligada.
            VillageLink.LOGGER.error("Could not open the AI connection", e);
        }
    }

    static void onServerStopping(ServerStoppingEvent event) {
        Companions closing = companions;
        companions = null;
        if (closing != null) {
            closing.inbox().close();
        }
        Connection current = connection;
        connection = null;
        if (current != null) {
            current.server().close();
        }
    }
}
