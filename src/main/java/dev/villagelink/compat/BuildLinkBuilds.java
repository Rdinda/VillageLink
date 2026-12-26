package dev.villagelink.compat;

import dev.villagelink.VillageLink;
import java.util.Optional;
import net.neoforged.fml.ModList;

/**
 * O que aconteceu com uma prévia do BuildLink, se ele estiver instalado. Por reflexão, para os dois mods não dependerem
 * um do outro. Uma versão incompatível só desliga as missões de construir.
 */
public final class BuildLinkBuilds {
    public enum State {
        PENDING, APPLIED,
        /** Recusada, desfeita, substituída ou esquecida. */
        GONE,
        /** Sem o BuildLink, ou com a conexão dele desligada. */
        UNKNOWN
    }

    private static boolean incompatible;

    private BuildLinkBuilds() {}

    public static State state(int id) {
        if (incompatible || !ModList.get().isLoaded("buildlink")) {
            return State.UNKNOWN;
        }
        try {
            Optional<?> connection = (Optional<?>) Class.forName("dev.buildlink.BuildLinkServer").getMethod("connection").invoke(null);
            if (connection.isEmpty()) {
                return State.UNKNOWN;
            }
            Object proposals = connection.get().getClass().getMethod("proposals").invoke(connection.get());
            Optional<?> state = (Optional<?>) proposals.getClass().getMethod("state", int.class).invoke(proposals, id);
            return state.map(found -> switch (((Enum<?>) found).name()) {
                case "PENDING" -> State.PENDING;
                case "APPLIED" -> State.APPLIED;
                default -> State.GONE;
            }).orElse(State.GONE);
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            incompatible = true;
            VillageLink.LOGGER.error("This BuildLink version is not supported, so there will be no building quests", e);
            return State.UNKNOWN;
        }
    }
}
