package com.worldbreaker;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WorldbreakerMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ArtifactEvents {
    private ArtifactEvents() {
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || !isFinalEdge(player.getMainHandItem())) {
            return;
        }
        if (event.getTarget() instanceof LivingEntity target) {
            event.setCanceled(true);
            boolean done = Annihilator.annihilateWithRetry(target);
            if (!done) {
                player.displayClientMessage(Component.literal("未能抹除: " + target.getName().getString()), false);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide() && carriesFinalEdge(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide() && carriesFinalEdge(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide() && carriesFinalEdge(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide() && carriesFinalEdge(player)) {
            event.setCanceled(true);
            player.setHealth(player.getMaxHealth());
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide()) {
            return;
        }
        Player player = event.player;
        if (!carriesFinalEdge(player)) {
            return;
        }
        if (player.getHealth() < player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
        if (player.isOnFire()) {
            player.clearFire();
        }
        if (player.getAirSupply() < 300) {
            player.setAirSupply(300);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel serverLevel) {
            Annihilator.tick(serverLevel);
        }
    }

    private static boolean isFinalEdge(ItemStack stack) {
        return stack.is(WorldbreakerMod.FINAL_EDGE.get());
    }

    private static boolean carriesFinalEdge(Player player) {
        for (ItemStack stack : player.getInventory().items) {
            if (isFinalEdge(stack)) {
                return true;
            }
        }
        return isFinalEdge(player.getOffhandItem());
    }
}
