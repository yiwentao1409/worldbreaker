package com.worldbreaker;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public class FinalEdgeItem extends Item {
    public static final double INTERACT_RADIUS = 32.0D;
    public static final double AURA_RADIUS = 64.0D;

    public FinalEdgeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            List<LivingEntity> failed = annihilateAround(player, INTERACT_RADIUS, false);
            if (!failed.isEmpty()) {
                List<String> names = new ArrayList<>();
                for (LivingEntity target : failed) {
                    names.add(target.getName().getString());
                }
                player.displayClientMessage(Component.literal("未能抹除: " + String.join(", ", names)), false);
                Probe.describe(player, failed.get(0));
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean done = Annihilator.annihilateWithRetry(target);
        if (!done && attacker instanceof Player player) {
            player.displayClientMessage(Component.literal("未能抹除: " + target.getName().getString()), false);
            Probe.describe(player, target);
        }
        return true;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide() || !(entity instanceof Player player)) {
            return;
        }
        if (player.tickCount % 5 != 0) {
            return;
        }
        annihilateAround(player, AURA_RADIUS, true);
    }

    private static List<LivingEntity> annihilateAround(Player player, double radius, boolean bossesOnly) {
        List<LivingEntity> failed = new ArrayList<>();
        AABB box = player.getBoundingBox().inflate(radius);
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (target == player || target instanceof Player) {
                continue;
            }
            if (bossesOnly && !Annihilator.isArchNemesis(target)) {
                continue;
            }
            if (!Annihilator.annihilateWithRetry(target)) {
                failed.add(target);
            }
        }
        return failed;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.worldbreaker.final_edge.desc").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.worldbreaker.final_edge.ability1").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.worldbreaker.final_edge.ability2").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.worldbreaker.final_edge.ability3").withStyle(ChatFormatting.GRAY));
    }
}
