package dev.villagelink.world;

import com.google.gson.JsonObject;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** O dono do mundo aberto. */
public final class Players {
    private Players() {}

    public static Optional<ServerPlayer> owner(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream()
                .filter(player -> server.isSingleplayerOwner(player.getGameProfile()))
                .findFirst();
    }

    static JsonObject describe(ServerPlayer player) {
        JsonObject json = new JsonObject();
        json.addProperty("dimension", player.level().dimension().location().toString());
        json.addProperty("x", player.getBlockX());
        json.addProperty("y", player.getBlockY());
        json.addProperty("z", player.getBlockZ());
        json.addProperty("facing", player.getDirection().getName());
        return json;
    }
}
