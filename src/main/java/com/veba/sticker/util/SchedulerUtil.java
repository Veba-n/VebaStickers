package com.veba.sticker.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Universal task scheduler supporting Folia (Regionized/Entity/Async Schedulers),
 * Paper, and legacy Spigot/Bukkit without compile-time Folia API coupling.
 */
public final class SchedulerUtil {

    private static final boolean FOLIA;

    static {
        boolean detected = false;
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            detected = true;
        } catch (Throwable ignored) {
            try {
                Bukkit.class.getMethod("getGlobalRegionScheduler");
                // Paper itself exposes getGlobalRegionScheduler since 1.20+, so confirm RegionizedServer for Folia
                detected = false;
            } catch (Throwable ignored2) {
                detected = false;
            }
        }
        FOLIA = detected;
    }

    private SchedulerUtil() {}

    public static boolean isFolia() {
        return FOLIA;
    }

    public interface TaskHandle {
        void cancel();
    }

    private static void cancelReflective(@Nullable Object scheduledTask) {
        if (scheduledTask == null) return;
        try {
            Method m = scheduledTask.getClass().getMethod("cancel");
            m.invoke(scheduledTask);
        } catch (Throwable ignored) {}
    }

    @NotNull
    public static TaskHandle runGlobal(@NotNull Plugin plugin, @NotNull Runnable task) {
        if (FOLIA) {
            try {
                Object global = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
                Consumer<Object> consumer = t -> task.run();
                Method runMethod = findMethod(global.getClass(), "run", Plugin.class, Consumer.class);
                Object handle = runMethod.invoke(global, plugin, consumer);
                return () -> cancelReflective(handle);
            } catch (Throwable ignored) {}
        }
        BukkitTask bt = plugin.getServer().getScheduler().runTask(plugin, task);
        return bt::cancel;
    }

    @NotNull
    public static TaskHandle runGlobalLater(@NotNull Plugin plugin, @NotNull Runnable task, long delayTicks) {
        long safeDelay = Math.max(1L, delayTicks);
        if (FOLIA) {
            try {
                Object global = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
                Consumer<Object> consumer = t -> task.run();
                Method m = findMethod(global.getClass(), "runDelayed", Plugin.class, Consumer.class, long.class);
                Object handle = m.invoke(global, plugin, consumer, safeDelay);
                return () -> cancelReflective(handle);
            } catch (Throwable ignored) {}
        }
        BukkitTask bt = plugin.getServer().getScheduler().runTaskLater(plugin, task, delayTicks);
        return bt::cancel;
    }

    @NotNull
    public static TaskHandle runAsync(@NotNull Plugin plugin, @NotNull Runnable task) {
        if (FOLIA) {
            try {
                Object async = Bukkit.class.getMethod("getAsyncScheduler").invoke(null);
                Consumer<Object> consumer = t -> task.run();
                Method m = findMethod(async.getClass(), "runNow", Plugin.class, Consumer.class);
                Object handle = m.invoke(async, plugin, consumer);
                return () -> cancelReflective(handle);
            } catch (Throwable ignored) {}
        }
        BukkitTask bt = plugin.getServer().getScheduler().runTaskAsynchronously(plugin, task);
        return bt::cancel;
    }

    @NotNull
    public static TaskHandle runAsyncLater(@NotNull Plugin plugin, @NotNull Runnable task, long delayTicks) {
        long safeMs = Math.max(1L, delayTicks) * 50L;
        if (FOLIA) {
            try {
                Object async = Bukkit.class.getMethod("getAsyncScheduler").invoke(null);
                Consumer<Object> consumer = t -> task.run();
                Method m = findMethod(async.getClass(), "runDelayed", Plugin.class, Consumer.class, long.class, TimeUnit.class);
                Object handle = m.invoke(async, plugin, consumer, safeMs, TimeUnit.MILLISECONDS);
                return () -> cancelReflective(handle);
            } catch (Throwable ignored) {}
        }
        BukkitTask bt = plugin.getServer().getScheduler().runTaskLaterAsynchronously(plugin, task, delayTicks);
        return bt::cancel;
    }

    @NotNull
    public static TaskHandle runEntity(@NotNull Plugin plugin, @NotNull Entity entity, @NotNull Runnable task) {
        if (FOLIA) {
            try {
                Object entitySched = entity.getClass().getMethod("getScheduler").invoke(entity);
                Consumer<Object> consumer = t -> task.run();
                Method m = findMethod(entitySched.getClass(), "run", Plugin.class, Consumer.class, Runnable.class);
                Object handle = m.invoke(entitySched, plugin, consumer, null);
                return () -> cancelReflective(handle);
            } catch (Throwable ignored) {}
        }
        BukkitTask bt = plugin.getServer().getScheduler().runTask(plugin, task);
        return bt::cancel;
    }

    @NotNull
    public static TaskHandle runSender(@NotNull Plugin plugin, @NotNull org.bukkit.command.CommandSender sender, @NotNull Runnable task) {
        if (sender instanceof Entity) {
            return runEntity(plugin, (Entity) sender, task);
        }
        return runGlobal(plugin, task);
    }

    @NotNull
    public static TaskHandle runEntityLater(@NotNull Plugin plugin, @NotNull Entity entity, @NotNull Runnable task, long delayTicks) {
        long safeDelay = Math.max(1L, delayTicks);
        if (FOLIA) {
            try {
                Object entitySched = entity.getClass().getMethod("getScheduler").invoke(entity);
                Consumer<Object> consumer = t -> task.run();
                Method m = findMethod(entitySched.getClass(), "runDelayed", Plugin.class, Consumer.class, Runnable.class, long.class);
                Object handle = m.invoke(entitySched, plugin, consumer, null, safeDelay);
                return () -> cancelReflective(handle);
            } catch (Throwable ignored) {}
        }
        BukkitTask bt = plugin.getServer().getScheduler().runTaskLater(plugin, task, delayTicks);
        return bt::cancel;
    }

    @NotNull
    public static TaskHandle runEntityTimer(@NotNull Plugin plugin, @NotNull Entity entity,
                                            long initialDelayTicks, long periodTicks,
                                            @NotNull Consumer<TaskHandle> callback) {
        long safeDelay = Math.max(1L, initialDelayTicks);
        long safePeriod = Math.max(1L, periodTicks);
        if (FOLIA) {
            try {
                Object entitySched = entity.getClass().getMethod("getScheduler").invoke(entity);
                final Object[] handleRef = new Object[1];
                TaskHandle wrapped = () -> cancelReflective(handleRef[0]);
                Consumer<Object> consumer = t -> callback.accept(wrapped);
                Method m = findMethod(entitySched.getClass(), "runAtFixedRate",
                        Plugin.class, Consumer.class, Runnable.class, long.class, long.class);
                handleRef[0] = m.invoke(entitySched, plugin, consumer, null, safeDelay, safePeriod);
                return wrapped;
            } catch (Throwable ignored) {}
        }
        final BukkitTask[] btRef = new BukkitTask[1];
        TaskHandle wrapped = () -> {
            if (btRef[0] != null) btRef[0].cancel();
        };
        btRef[0] = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> callback.accept(wrapped), initialDelayTicks, periodTicks);
        return wrapped;
    }

    public static void teleportEntity(@NotNull Entity entity, @NotNull Location location) {
        if (FOLIA) {
            try {
                Method m = entity.getClass().getMethod("teleportAsync", Location.class);
                m.invoke(entity, location);
                return;
            } catch (Throwable ignored) {}
        }
        entity.teleport(location);
    }

    private static Method findMethod(Class<?> clazz, String name, Class<?>... paramTypes) throws NoSuchMethodException {
        try {
            Method m = clazz.getMethod(name, paramTypes);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException e) {
            for (Method candidate : clazz.getMethods()) {
                if (candidate.getName().equals(name) && candidate.getParameterCount() == paramTypes.length) {
                    candidate.setAccessible(true);
                    return candidate;
                }
            }
            throw e;
        }
    }
}
