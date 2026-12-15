package dev.zzblow.stacktags.visibility;

import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Uses Player#hideEntity / showEntity. No extra dependency. */
public final class BukkitVisibilityHandler implements VisibilityHandler {

    private final Plugin plugin;

    public BukkitVisibilityHandler(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void beforeSpawn(Display display, Player owner, boolean hideFromOwner) {
        if (!hideFromOwner) {
            return;
        }
        // Hiding before the entity is added means the spawn packet is never sent to the owner.
        try {
            owner.hideEntity(plugin, display);
        } catch (RuntimeException ignored) {
            // afterSpawn will retry once the entity is in the world.
        }
    }

    @Override
    public void afterSpawn(Display display, Player owner, boolean hideFromOwner) {
        if (hideFromOwner) {
            owner.hideEntity(plugin, display); // no-op if already hidden
        }
    }

    @Override
    public void afterRemove(Display display, Player owner) {
        // Drops the hidden-entity entry Paper keeps for the owner. The entity is gone, so nothing is sent.
        if (owner.isOnline()) {
            owner.showEntity(plugin, display);
        }
    }

    @Override
    public String name() {
        return "Bukkit";
    }
}
