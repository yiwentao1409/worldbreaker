package com.worldbreaker;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class Annihilator {
    private static final Map<UUID, Integer> PENDING = new ConcurrentHashMap<>();

    private Annihilator() {
    }

    public static void annihilateWithRetry(LivingEntity target) {
        annihilate(target);
        if (!target.isRemoved()) {
            PENDING.put(target.getUUID(), 200);
        }
    }

    public static void tick(ServerLevel level) {
        if (PENDING.isEmpty()) {
            return;
        }
        var iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            Entity target = level.getEntity(entry.getKey());
            if (!(target instanceof LivingEntity living) || living.isRemoved()) {
                iterator.remove();
                continue;
            }
            annihilate(living);
            int left = entry.getValue() - 1;
            if (left <= 0 || living.isRemoved()) {
                iterator.remove();
            } else {
                entry.setValue(left);
            }
        }
    }

    public static boolean annihilate(LivingEntity target) {
        if (target.level().isClientSide() || target.isRemoved()) {
            return true;
        }
        try {
            target.setInvulnerable(false);
            target.invulnerableTime = 0;
        } catch (Throwable ignored) {
        }
        tryNativeKill(target);
        if (!target.isRemoved()) {
            try {
                target.hurt(target.damageSources().genericKill(), Float.MAX_VALUE);
            } catch (Throwable ignored) {
            }
        }
        if (!target.isRemoved() && target.isAlive()) {
            try {
                target.setHealth(0.0F);
            } catch (Throwable ignored) {
            }
            try {
                target.kill();
            } catch (Throwable ignored) {
            }
        }
        if (!target.isRemoved()) {
            try {
                target.remove(Entity.RemovalReason.KILLED);
            } catch (Throwable ignored) {
            }
        }
        if (!target.isRemoved()) {
            try {
                target.discard();
            } catch (Throwable ignored) {
            }
        }
        if (!target.isRemoved()) {
            forceSetRemoved(target);
        }
        return target.isRemoved();
    }

    private static void tryNativeKill(LivingEntity target) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        if (id == null || !id.getNamespace().equals("supersteve")) {
            return;
        }
        try {
            Class<?> util = Class.forName("plz.lizi.supersteve.api.SSUtil");
            for (Method method : util.getMethods()) {
                if (!method.getName().equals("killEntity") || method.getParameterCount() != 1) {
                    continue;
                }
                if (!method.getParameterTypes()[0].isAssignableFrom(target.getClass())) {
                    continue;
                }
                method.invoke(null, target);
                if (target.isRemoved()) {
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void forceSetRemoved(LivingEntity target) {
        try {
            Method method = Entity.class.getDeclaredMethod("setRemoved", Entity.RemovalReason.class);
            method.setAccessible(true);
            method.invoke(target, Entity.RemovalReason.KILLED);
        } catch (Throwable ignored) {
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
