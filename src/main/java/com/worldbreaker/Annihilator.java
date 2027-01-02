package com.worldbreaker;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class Annihilator {
    private static final Map<UUID, Integer> PENDING = new ConcurrentHashMap<>();
    private static final Set<UUID> REPORTED = ConcurrentHashMap.newKeySet();

    private Annihilator() {
    }

    public static boolean annihilateWithRetry(LivingEntity target) {
        boolean done = annihilate(target);
        if (!done) {
            PENDING.put(target.getUUID(), 200);
        }
        return done;
    }

    public static void tick(ServerLevel level) {
        if (PENDING.isEmpty()) {
            return;
        }
        var iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            Entity target = level.getEntity(entry.getKey());
            if (!(target instanceof LivingEntity living)) {
                iterator.remove();
                continue;
            }
            boolean done = annihilate(living);
            int left = entry.getValue() - 1;
            if (done || left <= 0) {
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
        boolean detached = hardRemove(target);
        if (target.level() instanceof ServerLevel serverLevel) {
            detachFromLevel(serverLevel, target);
        }
        boolean done = detached || target.isRemoved();
        if (!done) {
            report(target);
        }
        return done;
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

    private static boolean hardRemove(LivingEntity target) {
        boolean detached = false;
        try {
            Field removalField = findField(Entity.class, f -> f.getType() == Entity.RemovalReason.class);
            if (removalField != null) {
                removalField.setAccessible(true);
                removalField.set(target, Entity.RemovalReason.KILLED);
            }
        } catch (Throwable ignored) {
        }
        try {
            Field callbackField = findField(Entity.class,
                    f -> f.getType().getName().endsWith("EntityInLevelCallback"));
            if (callbackField != null) {
                callbackField.setAccessible(true);
                Object callback = callbackField.get(target);
                if (callback != null) {
                    for (Method method : callback.getClass().getMethods()) {
                        if (method.getName().equals("onRemove") && method.getParameterCount() == 1) {
                            method.setAccessible(true);
                            method.invoke(callback, Entity.RemovalReason.KILLED);
                            detached = true;
                            break;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return detached;
    }

    private static void detachFromLevel(ServerLevel level, LivingEntity target) {
        invokeEntityManager(level, target, "stopTicking");
        invokeEntityManager(level, target, "stopTracking");
        try {
            ClientboundRemoveEntitiesPacket packet = new ClientboundRemoveEntitiesPacket(target.getId());
            for (ServerPlayer player : level.players()) {
                player.connection.send(packet);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void invokeEntityManager(ServerLevel level, Entity target, String methodName) {
        try {
            Field field = ServerLevel.class.getDeclaredField("entityManager");
            field.setAccessible(true);
            Object manager = field.get(level);
            if (manager == null) {
                return;
            }
            for (Method method : manager.getClass().getMethods()) {
                if (method.getName().equals(methodName) && method.getParameterCount() == 1
                        && method.getParameterTypes()[0].isInstance(target)) {
                    method.setAccessible(true);
                    method.invoke(manager, target);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void report(LivingEntity target) {
        if (!(target.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!REPORTED.add(target.getUUID())) {
            return;
        }
        List<String> lines = new ArrayList<>();
        Class<?> clazz = target.getClass();
        lines.add("[WB] class=" + clazz.getName());
        lines.add("[WB] isRemoved=" + target.isRemoved() + " alive=" + target.isAlive()
                + " health=" + target.getHealth() + " maxHealth=" + target.getMaxHealth());
        int count = 0;
        for (Class<?> current = clazz; current != null && current != Object.class && count < 60; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (field.isSynthetic() || Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                String value = "";
                try {
                    field.setAccessible(true);
                    Class<?> type = field.getType();
                    if (type.isPrimitive() || type == String.class || type.isEnum()) {
                        value = "=" + field.get(target);
                    }
                } catch (Throwable error) {
                    value = "=<e>";
                }
                lines.add("[WB] " + current.getSimpleName() + "." + field.getName() + ":"
                        + field.getType().getSimpleName() + value);
                count++;
                if (count >= 60) {
                    break;
                }
            }
        }
        List<String> methods = new ArrayList<>();
        for (Class<?> current = clazz; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                String name = method.getName();
                if (name.equals("remove") || name.equals("setRemoved") || name.equals("isRemoved")
                        || name.equals("hurt") || name.equals("kill") || name.equals("die")
                        || name.equals("discard") || name.toLowerCase().contains("health")) {
                    methods.add(current.getSimpleName() + "::" + name + "/" + method.getParameterCount());
                }
            }
        }
        lines.add("[WB] methods=" + String.join(",", methods));
        for (ServerPlayer player : serverLevel.players()) {
            for (String line : lines) {
                player.sendSystemMessage(Component.literal(line));
            }
        }
    }

    private static Field findField(Class<?> start, Predicate<Field> test) {
        for (Class<?> current = start; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (test.test(field)) {
                    return field;
                }
            }
        }
        return null;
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
