package com.worldbreaker;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class Annihilator {
    private Annihilator() {
    }

    public static void annihilate(LivingEntity target) {
        if (target.level().isClientSide() || target.isRemoved()) {
            return;
        }
        target.setInvulnerable(false);
        try {
            target.hurt(target.damageSources().genericKill(), Float.MAX_VALUE);
        } catch (RuntimeException ignored) {
        }
        if (!target.isRemoved() && target.isAlive()) {
            target.setHealth(0.0F);
            try {
                target.kill();
            } catch (RuntimeException ignored) {
            }
        }
        if (!target.isRemoved()) {
            target.remove(Entity.RemovalReason.KILLED);
        }
    }

    public static boolean isArchNemesis(Entity entity) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        String key = id == null ? "" : id.toString().toLowerCase();
        if (key.contains("pig2") || key.contains("supersteve") || key.contains("super_steve")) {
            return true;
        }
        String name = entity.getName().getString().toLowerCase();
        return name.contains("pig2") || name.contains("super steve") || name.contains("supersteve")
                || name.contains("超级史蒂夫");
    }
}
