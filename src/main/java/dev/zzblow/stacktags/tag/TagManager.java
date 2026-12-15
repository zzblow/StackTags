package dev.zzblow.stacktags.tag;

import dev.zzblow.stacktags.StackTagsPlugin;
import dev.zzblow.stacktags.task.PlayerTagTickTask;
import dev.zzblow.stacktags.util.Schedulers;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Owns every {@link PlayerTag}. */
public final class TagManager {

    private final StackTagsPlugin plugin;
    private final Map<UUID, PlayerTag> tags = new ConcurrentHashMap<>();
    /** Iterated by the shared Paper task. Copy-on-write: joins/quits are rare, ticks are not. */
    private final List<PlayerTag> tickList = new CopyOnWriteArrayList<>();
    /** Survives quit/rejoin until restart. */
    private final Set<UUID> hiddenByCommand = ConcurrentHashMap.newKeySet();

    public TagManager(StackTagsPlugin plugin) {
        this.plugin = plugin;
    }

    public List<PlayerTag> tickList() {
        return tickList;
    }

    public PlayerTag get(Player player) {
        return tags.get(player.getUniqueId());
    }

    public int size() {
        return tags.size();
    }

    /** Must run on the player's thread. */
    public void track(Player player) {
        untrack(player);
        PlayerTag tag = new PlayerTag(plugin, player);
        tag.hiddenFlag(hiddenByCommand.contains(player.getUniqueId()));
        tags.put(player.getUniqueId(), tag);
        if (Schedulers.FOLIA) {
            tag.ownTask(player.getScheduler().runAtFixedRate(plugin, new PlayerTagTickTask(tag), null, 1L, 1L));
        } else {
            tickList.add(tag);
        }
        plugin.nametagHider().add(player);
        // Give the client a moment to finish joining before spawning entities on it.
        Schedulers.runLater(plugin, player, tag::checkState, plugin.settings().respawnDelay);
    }

    /** Must run on the player's thread. */
    public void untrack(Player player) {
        PlayerTag tag = tags.remove(player.getUniqueId());
        if (tag != null) {
            tickList.remove(tag);
            tag.destroy();
        }
        plugin.nametagHider().remove(player);
    }

    public void forEach(java.util.function.Consumer<PlayerTag> action) {
        tags.values().forEach(action);
    }

    /** Schedules a rebuild of every tag on its owner's thread. */
    public int rebuildAll() {
        int n = 0;
        for (PlayerTag tag : tags.values()) {
            rebuild(tag.player());
            n++;
        }
        return n;
    }

    public void rebuild(Player player) {
        Schedulers.runFor(plugin, player, () -> {
            PlayerTag tag = get(player);
            if (tag != null) {
                tag.rebuild();
            }
        });
    }

    public boolean isHidden(Player player) {
        return hiddenByCommand.contains(player.getUniqueId());
    }

    public void setHidden(Player player, boolean hidden) {
        if (hidden) {
            hiddenByCommand.add(player.getUniqueId());
        } else {
            hiddenByCommand.remove(player.getUniqueId());
        }
        Schedulers.runFor(plugin, player, () -> {
            PlayerTag tag = get(player);
            if (tag != null) {
                tag.setHiddenByCommand(hidden);
            }
        });
    }

    /** Plugin disable. On Paper this runs on the main thread, so entities can be removed directly. */
    public void shutdown() {
        for (PlayerTag tag : tags.values()) {
            if (Schedulers.FOLIA) {
                // Cannot touch entities from here on Folia. They are non-persistent, so they will not be saved.
                try {
                    if (Bukkit.isOwnedByCurrentRegion(tag.player())) {
                        tag.destroy();
                    }
                } catch (RuntimeException ignored) {
                    // shutting down
                }
            } else {
                tag.destroy();
            }
        }
        tags.clear();
        tickList.clear();
    }

    /** Removes tag entities left over from a previous load (for example after /reload). Paper only. */
    public void removeOrphans() {
        if (Schedulers.FOLIA) {
            return;
        }
        int removed = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Display display : world.getEntitiesByClass(Display.class)) {
                if (display.getScoreboardTags().contains(TagLine.ENTITY_TAG)) {
                    display.remove();
                    removed++;
                }
            }
        }
        if (removed > 0) {
            plugin.getLogger().info("Removed " + removed + " leftover tag entities.");
        }
    }
}
