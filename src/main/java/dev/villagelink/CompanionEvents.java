package dev.villagelink;

import dev.villagelink.companion.Companions;
import dev.villagelink.quest.Goals;
import dev.villagelink.village.Village;
import dev.villagelink.world.Players;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.MerchantMenu;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Leva ao companheiro e à vila o que acontece no jogo. */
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
        bus.addListener(CompanionEvents::onConverted);
        bus.addListener(CompanionEvents::onLeave);
        bus.addListener(CompanionEvents::onOpenTrades);
        bus.addListener(CompanionEvents::onTrade);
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

    /** Presente ou entrega de uma missão: agachado, com o item na mão. O cliente também cancela, para não comer o item em seguida. */
    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isSecondaryUseActive()
                || event.getItemStack().isEmpty() || Goals.hasOwnUse(event.getItemStack().getItem())) {
            return;
        }
        companionOf(event.getTarget()).ifPresent(companions -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                if (!isOwner(player)) {
                    return;
                }
                if (!companions.quests().deliver(player, event.getItemStack())) {
                    companions.receive(event.getItemStack());
                }
            }
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        });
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
                    companions.village().hurt(villager);
                }
                companions.faint(villager);
            });
        }
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof ServerPlayer && event.getNewDamage() > 0) {
            companionOf(event.getEntity()).ifPresent(Companions::hurt);
            if (event.getEntity() instanceof Villager villager) {
                village().ifPresent(village -> village.hurt(villager));
            }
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
        if (!event.isCanceled() && event.getSource().getEntity() instanceof ServerPlayer player && isOwner(player)) {
            if (event.getEntity() instanceof Villager villager) {
                village().ifPresent(village -> village.killed(villager));
            } else if (event.getEntity() instanceof Enemy) {
                village().ifPresent(village -> village.defended(event.getEntity()));
            }
        }
    }

    /** Um raio o transformaria em bruxa. */
    private static void onConversion(LivingConversionEvent.Pre event) {
        if (companionOf(event.getEntity()).isPresent()) {
            event.setCanceled(true);
        }
    }

    private static void onConverted(LivingConversionEvent.Post event) {
        village().ifPresent(village -> village.converted(event.getEntity(), event.getOutcome()));
    }

    /** O jogo envia os preços à tela logo depois deste evento. */
    private static void onOpenTrades(PlayerContainerEvent.Open event) {
        if (event.getContainer() instanceof MerchantMenu && event.getEntity() instanceof ServerPlayer player && isOwner(player)) {
            village().ifPresent(village -> village.price(player));
        }
    }

    private static void onTrade(TradeWithVillagerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isOwner(player)) {
            village().ifPresent(village -> village.traded(event.getAbstractVillager(), event.getMerchantOffer()));
        }
    }

    private static void onLeave(EntityLeaveLevelEvent event) {
        Entity entity = event.getEntity();
        if (event.getLevel().isClientSide()) {
            return;
        }
        boolean destroyed = entity.getRemovalReason() != null && entity.getRemovalReason().shouldDestroy();
        if (destroyed) {
            village().ifPresent(village -> village.left(entity.getUUID()));
        }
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

    private static Optional<Village> village() {
        return VillageLinkServer.companions().map(Companions::village);
    }

    private static Optional<Companions> companionOf(Entity entity) {
        return VillageLinkServer.companions().filter(companions -> companions.companion().isBody(entity.getUUID()));
    }

    private static boolean isOwner(ServerPlayer player) {
        MinecraftServer server = player.server;
        return Players.owner(server).filter(owner -> owner == player).isPresent();
    }
}
