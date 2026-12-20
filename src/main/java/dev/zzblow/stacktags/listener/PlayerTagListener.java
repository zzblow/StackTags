package dev.zzblow.stacktags.listener;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import dev.zzblow.stacktags.StackTagsPlugin;
import dev.zzblow.stacktags.tag.PlayerTag;
import dev.zzblow.stacktags.util.Schedulers;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Lifecycle events. Everything here fires on the player's own thread. */
public final class PlayerTagListener implements Listener {

    private final StackTagsPlugin plugin;

    public PlayerTagListener(StackTagsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.tags().track(event.getPlayer());
        plugin.updateChecker().notify(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.tags().untrack(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        PlayerTag tag = plugin.tags().get(event.getPlayer());
        if (tag != null) {
            tag.despawnFor(0); // shouldShow() keeps it away while dead
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerPostRespawnEvent event) {
        recheckLater(event.getPlayer(), plugin.settings().respawnDelay);
    }

    /**
     * Passengers and teleports do not mix: remove the entities before the player moves and spawn
     * them again at the destination.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (!plugin.settings().respawnOnTeleport) {
            return;
        }
        PlayerTag tag = plugin.tags().get(event.getPlayer());
        if (tag == null) {
            return;
        }
        int delay = plugin.settings().respawnDelay;
        tag.despawnFor(delay);
        recheckLater(event.getPlayer(), delay + 1L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        PlayerTag tag = plugin.tags().get(event.getPlayer());
        if (tag != null) {
            int delay = plugin.settings().respawnDelay;
            tag.despawnFor(delay);
            recheckLater(event.getPlayer(), delay + 1L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        PlayerTag tag = plugin.tags().get(event.getPlayer());
        if (tag != null) {
            tag.onSneakToggle(event.isSneaking());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent event) {
        recheckLater(event.getPlayer(), 1L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPotion(EntityPotionEffectEvent event) {
        if (event.getEntity() instanceof Player player
                && (isInvisibility(event.getOldEffect()) || isInvisibility(event.getNewEffect()))) {
            recheckLater(player, 1L);
        }
    }

    private static boolean isInvisibility(PotionEffect effect) {
        return effect != null && effect.getType().equals(PotionEffectType.INVISIBILITY);
    }

    private void recheckLater(Player player, long delay) {
        Schedulers.runLater(plugin, player, () -> {
            PlayerTag tag = plugin.tags().get(player);
            if (tag != null) {
                tag.checkState();
            }
        }, delay);
    }
}
