package com.worldbreaker;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public final class Probe {
    private Probe() {
    }

    public static void describe(Player player, Object target) {
        if (target == null) {
            return;
        }
        Class<?> clazz = target.getClass();
        player.sendSystemMessage(Component.literal("[WB] class: " + clazz.getName()));
        int count = 0;
        for (Class<?> current = clazz; current != null && current != Object.class && count < 70; current = current.getSuperclass()) {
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
                    value = "=<err>";
                }
                player.sendSystemMessage(Component.literal("[WB] " + current.getSimpleName() + "." + field.getName()
                        + " : " + field.getType().getSimpleName() + value));
                count++;
                if (count >= 70) {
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
                        || name.equals("discard") || name.toLowerCase().contains("health")
                        || name.toLowerCase().contains("kill")) {
                    methods.add(current.getSimpleName() + "::" + name + "/" + method.getParameterCount());
                }
            }
        }
        player.sendSystemMessage(Component.literal("[WB] methods: " + String.join(", ", methods)));
    }
}
