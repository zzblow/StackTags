package dev.zzblow.stacktags.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

/**
 * Thin wrapper so the same code runs on Paper and Folia.
 * On Folia, anything that touches an entity runs on that entity's scheduler (its owning region).
 */
public final class Schedulers {

    public static final boolean FOLIA = classExists("io.papermc.paper.threadedregions.RegionizedServer");

    private Schedulers() {
    }

    /** Run now if we are already allowed to touch the entity, otherwise on its thread next tick. */
    public static void runFor(Plugin plugin, Entity entity, Runnable task) {
        if (FOLIA) {
            if (Bukkit.isOwnedByCurrentRegion(entity)) {
                task.run();
            } else {
                entity.getScheduler().run(plugin, t -> task.run(), null);
            }
        } else if (Bukkit.isPrimaryThread()) {
            task.run();
        } else {
            Bukkit.getScheduler().runTask(plugin, task);
        }
    }

    public static void runLater(Plugin plugin, Entity entity, Runnable task, long delayTicks) {
        long delay = Math.max(1L, delayTicks);
        if (FOLIA) {
            entity.getScheduler().runDelayed(plugin, t -> task.run(), null, delay);
        } else {
            Bukkit.getScheduler().runTaskLater(plugin, task, delay);
        }
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException ex) {
            return false;
        }
    }
}
