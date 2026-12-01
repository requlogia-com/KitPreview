package com.requlogia.kitpreview;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.function.Consumer;

public final class PlatformScheduler {
    private static final boolean FOLIA = detectFolia();
    private static final Method GET_ENTITY_SCHEDULER = findMethod(Entity.class, "getScheduler");
    private static final Method ENTITY_RUN = findEntityRun();
    private static final Method OWNED_BY_REGION = findMethod(Bukkit.class, "isOwnedByCurrentRegion", Entity.class);

    private PlatformScheduler() {
    }

    public static boolean isFolia() {
        return FOLIA;
    }

    public static void runEntity(Plugin plugin, Entity entity, Runnable task) {
        if (FOLIA && GET_ENTITY_SCHEDULER != null && ENTITY_RUN != null) {
            try {
                Object scheduler = GET_ENTITY_SCHEDULER.invoke(entity);
                Consumer<Object> adapter = ignored -> task.run();
                ENTITY_RUN.invoke(scheduler, plugin, adapter, null);
                return;
            } catch (ReflectiveOperationException ignored) {
                // Fall back to the Bukkit scheduler if region scheduling could not be invoked.
            }
        }
        plugin.getServer().getScheduler().runTask(plugin, task);
    }

    public static void runEntityOrNow(Plugin plugin, Entity entity, Runnable task) {
        if (FOLIA) {
            runEntity(plugin, entity, task);
            return;
        }
        if (Bukkit.isPrimaryThread()) {
            task.run();
        } else {
            plugin.getServer().getScheduler().runTask(plugin, task);
        }
    }

    public static boolean isOwnedByCurrentThread(Entity entity) {
        if (!FOLIA || OWNED_BY_REGION == null) {
            return Bukkit.isPrimaryThread();
        }
        try {
            return Boolean.TRUE.equals(OWNED_BY_REGION.invoke(null, entity));
        } catch (ReflectiveOperationException exception) {
            return false;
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

    private static Method findMethod(Class<?> owner, String name, Class<?>... parameters) {
        try {
            return owner.getMethod(name, parameters);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    private static Method findEntityRun() {
        if (GET_ENTITY_SCHEDULER == null) {
            return null;
        }
        try {
            return GET_ENTITY_SCHEDULER.getReturnType().getMethod("run", Plugin.class, Consumer.class, Runnable.class);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }
}
