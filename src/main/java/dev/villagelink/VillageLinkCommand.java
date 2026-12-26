package dev.villagelink;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.villagelink.companion.Companions;
import dev.villagelink.quest.Quests;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /villagelink}: mostra o companheiro e a conexão, abre a página e copia o comando que configura a IA.
 * {@code /villagelink name}: dá nome ao companheiro. {@code /villagelink quest}: mostra as missões e decide sobre elas. Só
 * para o dono do mundo. {@code /villagelink village}: mostra a vila e a abre ou fecha a moradores novos.
 */
final class VillageLinkCommand {
    private VillageLinkCommand() {}

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(VillageLink.MOD_ID)
                .requires(source -> source.getPlayer() != null
                        && source.getServer().isSingleplayerOwner(source.getPlayer().getGameProfile()))
                .executes(VillageLinkCommand::show)
                .then(Commands.literal("name").then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(VillageLinkCommand::name)))
                .then(Commands.literal("quest")
                        .executes(context -> run(context, (player, companions) -> {
                            companions.requireBody();
                            context.getSource().sendSuccess(companions.quests()::overview, false);
                        }))
                        .then(Commands.literal("ask")
                                .executes(context -> run(context, (player, companions) -> companions.quests().ask(player))))
                        .then(decision("accept", Quests::accept))
                        .then(decision("refuse", (quests, player, id) -> quests.refuse(id)))
                        .then(decision("another", Quests::another))
                        .then(decision("abandon", (quests, player, id) -> quests.abandon(id))))
                .then(Commands.literal("village")
                        .executes(VillageLinkCommand::village)
                        .then(Commands.literal("open").executes(context -> setOpen(context, true)))
                        .then(Commands.literal("close").executes(context -> setOpen(context, false)))));
    }

    private interface Action {
        void run(ServerPlayer player, Companions companions);
    }

    private interface Decision {
        void run(Quests quests, ServerPlayer player, int id);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> decision(String name, Decision decision) {
        return Commands.literal(name).then(Commands.argument("id", IntegerArgumentType.integer(1))
                .executes(context -> run(context, (player, companions) ->
                        decision.run(companions.quests(), player, IntegerArgumentType.getInteger(context, "id")))));
    }

    private static int name(CommandContext<CommandSourceStack> context) {
        return run(context, (player, companions) -> {
            companions.name(player, StringArgumentType.getString(context, "name"));
            context.getSource().sendSuccess(() -> Component.translatable("villagelink.named", companions.companion().name())
                    .withStyle(ChatFormatting.GRAY), false);
        });
    }

    private static int village(CommandContext<CommandSourceStack> context) {
        return run(context, (player, companions) -> player.sendSystemMessage(companions.village().overview()));
    }

    private static int setOpen(CommandContext<CommandSourceStack> context, boolean open) {
        return run(context, (player, companions) -> {
            companions.village().setOpen(open);
            player.sendSystemMessage(companions.village().overview());
        });
    }

    private static int run(CommandContext<CommandSourceStack> context, Action action) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        var companions = VillageLinkServer.companions();
        if (player == null || companions.isEmpty()) {
            return 0;
        }
        try {
            action.run(player, companions.get());
            return Command.SINGLE_SUCCESS;
        } catch (IllegalStateException | IllegalArgumentException e) {
            source.sendFailure(Problem.describe(e));
            return 0;
        }
    }

    private static int show(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        VillageLinkServer.companions().map(Companions::companion).ifPresent(companion -> source.sendSuccess(() ->
                companion.hasBody()
                        ? Component.translatable("villagelink.companion", companion.name(), companion.friendship().points())
                        : Component.translatable("villagelink.companion.none"), false));
        VillageLinkServer.connection().ifPresentOrElse(connection -> {
            String url = connection.server().mcpUrl();
            // O token vai só para a área de transferência, para não aparecer em telas gravadas.
            String setup = "claude mcp add --scope user --transport http villagelink " + url
                    + " --header \"Authorization: Bearer " + connection.mcpToken() + "\"";
            Component open = button("villagelink.page.open",
                    new ClickEvent(ClickEvent.Action.OPEN_URL, connection.server().pageUrl()));
            Component copy = button("villagelink.connection.copy",
                    new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, setup));
            source.sendSuccess(() -> Component.translatable("villagelink.connection.on", url)
                    .append("\n").append(open).append("\n").append(copy)
                    .append("\n").append(Component.translatable("villagelink.connection.ask").withStyle(ChatFormatting.GRAY)), false);
        }, () -> source.sendFailure(Component.translatable("villagelink.connection.off")));
        return Command.SINGLE_SUCCESS;
    }

    private static MutableComponent button(String key, ClickEvent click) {
        return Component.translatable(key).withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                .withClickEvent(click)
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable(key + ".hint"))));
    }
}
