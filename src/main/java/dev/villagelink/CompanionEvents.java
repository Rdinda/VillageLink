package dev.villagelink;

import dev.villagelink.companion.Companions;
import dev.villagelink.world.Players;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Leva ao companheiro o que acontece no jogo. */
final class CompanionEvents {
    private static final int TICKS_PER_SECOND = 20;

    private CompanionEvents() {}

    static void register(IEventBus bus) {
        bus.addListener(CompanionEvents::onTick);
        bus.addListener(CompanionEvents::onChat);
        bus.addListener(CompanionEvents::onInteract);
        bus.addListener(CompanionEvents::onFatalDamage);
        bus.addListener(CompanionEvents::onDamage);
        bus.addListener(CompanionEvents::onDeath);
        bus.addListener(CompanionEvents::onConversion);
        bus.addListener(CompanionEvents::onLeave);
        bus.addListener(CompanionEvents::onChangedDimension);
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % TICKS_PER_SECOND == 0) {
            VillageLinkServer.companions().ifPresent(Companions::tick);
        }
    }

    /** Chega em outra thread quando há filtro de texto. */
    private static void onChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        if (isOwner(player)) {
            String text = event.getRawText();
            player.server.execute(() -> VillageLinkServer.companions().ifPresent(companions -> companions.chat(player, text)));
        }
    }

    /** Presente: agachado, com o item na mão. O cliente também cancela, para não comer o item em seguida. */
    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isSecondaryUseActive()
                || event.getItemStack().isEmpty() || hasOwnUse(event.getItemStack().getItem())) {
            return;
        }
        companionOf(event.getTarget()).ifPresent(companions -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                if (!isOwner(player)) {
                    return;
                }
                companions.receive(event.getItemStack());
            }
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        });
    }

    private static boolean hasOwnUse(Item item) {
        return item == Items.NAME_TAG || item == Items.LEAD || item instanceof SpawnEggItem;
    }

    /** Antes da morte, porque um aldeão que morre já perdeu a cama e o trabalho. O {@code /kill} e o vazio passam. */
    private static void onFatalDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof Villager villager
                && event.getNewDamage() >= villager.getHealth() + villager.getAbsorptionAmount()
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            companionOf(villager).ifPresent(companions -> {
                event.setNewDamage(0);
                if (event.getSource().getEntity() instanceof ServerPlayer) {
                    companions.hurt();
                }
                companions.faint(villager);
            });
        }
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof ServerPlayer && event.getNewDamage() > 0) {
            companionOf(event.getEntity()).ifPresent(Companions::hurt);
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (isOwner(player)) {
                VillageLinkServer.companions().ifPresent(Companions::playerDied);
            }
        } else if (event.getEntity() instanceof Villager villager
                // Só chega aqui o que outro mod matar sem passar pelo dano.
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            companionOf(villager).ifPresent(companions -> {
                event.setCanceled(true);
                companions.faint(villager);
            });
        }
    }

    /** Um raio o transformaria em bruxa. */
    private static void onConversion(LivingConversionEvent.Pre event) {
        if (companionOf(event.getEntity()).isPresent()) {
            event.setCanceled(true);
        }
    }

    private static void onLeave(EntityLeaveLevelEvent event) {
        Entity entity = event.getEntity();
        if (event.getLevel().isClientSide()) {
            return;
        }
        boolean destroyed = entity.getRemovalReason() != null && entity.getRemovalReason().shouldDestroy();
        companionOf(entity).ifPresent(companions -> {
            if (destroyed) {
                companions.lost();
            } else {
                companions.locate(entity);
            }
        });
    }

    private static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isOwner(player)) {
            VillageLinkServer.companions().ifPresent(companions -> companions.playerEntered(event.getTo().location().toString()));
        }
    }

    private static Optional<Companions> companionOf(Entity entity) {
        return VillageLinkServer.companions().filter(companions -> companions.companion().isBody(entity.getUUID()));
    }

    private static boolean isOwner(ServerPlayer player) {
        MinecraftServer server = player.server;
        return Players.owner(server).filter(owner -> owner == player).isPresent();
    }
}
