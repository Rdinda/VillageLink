package dev.villagelink;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/** Ponto de entrada do mod. O ID precisa ser igual ao {@code mod_id} em gradle.properties. */
@Mod(VillageLink.MOD_ID)
public final class VillageLink {
    public static final String MOD_ID = "villagelink";
    public static final Logger LOGGER = LogUtils.getLogger();

    public VillageLink(IEventBus modBus, ModContainer container) {
        LOGGER.info("VillageLink {} loaded", container.getModInfo().getVersion());
        NeoForge.EVENT_BUS.addListener(VillageLinkServer::onServerStarted);
        NeoForge.EVENT_BUS.addListener(VillageLinkServer::onServerStopping);
        NeoForge.EVENT_BUS.addListener(VillageLinkCommand::register);
        CompanionEvents.register(NeoForge.EVENT_BUS);
    }
}
