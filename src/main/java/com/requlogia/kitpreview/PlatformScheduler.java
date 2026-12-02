package com.requlogia.kitpreview;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.function.Consumer;

public final class PlatformScheduler {
    private static final boolean FOLIA = detectFolia();
    private static final Method GET_ENTITY_SCHEDULER = FOLIA ? requiredMethod(Entity.class, "getScheduler") : null;
    private static final Method ENTITY_RUN = FOLIA
            ? requiredMethod(GET_ENTITY_SCHEDULER.getReturnType(), "run", Plugin.class, Consumer.class, Runnable.class)
            : null;
    private static final Method OWNED_BY_REGION = FOLIA
            ? requiredMethod(Bukkit.class, "isOwnedByCurrentRegion", Entity.class) : null;

    private PlatformScheduler() {
    }

    public static boolean isFolia() {
        return FOLIA;
    }

    public static void runEntity(Plugin plugin, Entity entity, Runnable task) {
        if (FOLIA) {
            try {
                Object scheduler = GET_ENTITY_SCHEDULER.invoke(entity);
                Consumer<Object> adapter = ignored -> task.run();
                ENTITY_RUN.invoke(scheduler, plugin, adapter, null);
                return;
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Could not schedule KitPreview work on the entity region", exception);
            }
        }
        plugin.getServer().getScheduler().runTask(plugin, task);
    }

    public static void runEntityOrNow(Plugin plugin, Entity entity, Runnable task) {
        if (isOwnedByCurrentThread(entity)) {
            task.run();
        } else {
            runEntity(plugin, entity, task);
        }
    }

    public static boolean isOwnedByCurrentThread(Entity entity) {
        if (!FOLIA) {
            return Bukkit.isPrimaryThread();
        }
        try {
            return Boolean.TRUE.equals(OWNED_BY_REGION.invoke(null, entity));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not check ownership of the entity region", exception);
        }
    }

    private static boolean detectFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    private static Method requiredMethod(Class<?> owner, String name, Class<?>... parameters) {
        try {
            return owner.getMethod(name, parameters);
        } catch (NoSuchMethodException exception) {
            throw new IllegalStateException("This Folia build is missing " + owner.getName() + "." + name, exception);
        }
    }
}
