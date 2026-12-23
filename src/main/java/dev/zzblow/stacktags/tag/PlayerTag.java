package dev.zzblow.stacktags.tag;

import dev.zzblow.stacktags.StackTagsPlugin;
import dev.zzblow.stacktags.config.GroupConfig;
import dev.zzblow.stacktags.config.LineConfig;
import dev.zzblow.stacktags.config.PluginConfig;
import dev.zzblow.stacktags.visibility.VisibilityHandler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * The stack of lines for one player. Every method must run on the player's thread
 * (the main thread on Paper, the player's region on Folia).
 */
public final class PlayerTag {

    private final StackTagsPlugin plugin;
    private final Player player;
    private final List<TagLine<?>> lines = new ArrayList<>();

    private GroupConfig group;
    private boolean groupResolved;
    private boolean spawned;
    private boolean sneaking;
    private float lastScale = 1f;
    private boolean hiddenByCommand;
    private int age;
    private int suppressUntil;
    private volatile boolean destroyed;
    private ScheduledTask ownTask;

    PlayerTag(StackTagsPlugin plugin, Player player) {
        this.plugin = plugin;
        this.player = player;
    }

    public Player player() {
        return player;
    }

    void ownTask(ScheduledTask task) {
        this.ownTask = task;
    }

    /** Called once per tick by the shared task (Paper) or the player's own task (Folia). */
    public void tick() {
        if (destroyed) {
            return;
        }
        age++;
        PluginConfig cfg = plugin.settings();
        if (age % cfg.groupCheckInterval == 0 && groupResolved && cfg.selectGroup(player) != group) {
            rebuild();
            return;
        }
        if (age % cfg.stateCheckInterval == 0) {
            checkState(cfg);
        }
        if (!spawned) {
            return;
        }
        List<TagLine<?>> l = lines;
        for (int i = 0, n = l.size(); i < n; i++) {
            l.get(i).tick(age);
        }
    }

    /** Spawn, despawn or repair the tag so it matches the player's current state. */
    public void checkState(PluginConfig cfg) {
        if (destroyed) {
            return;
        }
        if (!shouldShow(cfg)) {
            if (spawned) {
                despawn();
            }
            return;
        }
        if (!spawned) {
            spawn(cfg);
            return;
        }
        for (int i = 0, n = lines.size(); i < n; i++) {
            if (!lines.get(i).isAttachedTo(player)) {
                despawn();
                spawn(cfg);
                return;
            }
        }
        boolean nowSneaking = player.isSneaking();
        if (nowSneaking != sneaking) {
            applySneak(nowSneaking, cfg);
        }
        float scale = playerScale(cfg);
        if (scale != lastScale) {
            lastScale = scale;
            for (int i = 0, n = lines.size(); i < n; i++) {
                lines.get(i).setPlayerScale(scale);
            }
        }
    }

    public void checkState() {
        checkState(plugin.settings());
    }

    /** Re-pick the group and respawn everything. */
    public void rebuild() {
        if (destroyed) {
            return;
        }
        groupResolved = false;
        despawn();
        checkState(plugin.settings());
    }

    /** Remove the entities now and keep them away for a few ticks (teleports, world changes). */
    public void despawnFor(int ticks) {
        despawn();
        suppressUntil = age + Math.max(0, ticks);
    }

    public void onSneakToggle(boolean nowSneaking) {
        PluginConfig cfg = plugin.settings();
        if (!spawned) {
            return;
        }
        if (cfg.sneakMode == PluginConfig.SneakMode.HIDE) {
            if (nowSneaking) {
                despawn();
            }
            // unsneak: picked up by the next state check (player.isSneaking() is still the old value here)
            return;
        }
        applySneak(nowSneaking, cfg);
    }

    public void setHiddenByCommand(boolean hidden) {
        this.hiddenByCommand = hidden;
        checkState(plugin.settings());
    }

    void hiddenFlag(boolean hidden) {
        this.hiddenByCommand = hidden;
    }

    public boolean isHiddenByCommand() {
        return hiddenByCommand;
    }

    public void destroy() {
        destroyed = true;
        despawn();
        ScheduledTask task = ownTask;
        ownTask = null;
        if (task != null) {
            task.cancel();
        }
    }

    private boolean shouldShow(PluginConfig cfg) {
        if (hiddenByCommand || age < suppressUntil || !player.isOnline() || player.isDead()) {
            return false;
        }
        if (!groupResolved) {
            group = cfg.selectGroup(player);
            groupResolved = true;
        }
        if (group == null || group.lines.isEmpty()) {
            return false;
        }
        if (cfg.hideInSpectator && player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        if (cfg.hideWhenInvisible && (player.isInvisible() || player.hasPotionEffect(PotionEffectType.INVISIBILITY))) {
            return false;
        }
        if (cfg.hideWhenVanished && isVanished()) {
            return false;
        }
        return cfg.sneakMode != PluginConfig.SneakMode.HIDE || !player.isSneaking();
    }

    /**
     * SuperVanish, PremiumVanish, EssentialsX, CMI and most other vanish plugins set the
     * "vanished" metadata on the player. Checked on the state poll, so no hard dependency.
     */
    private boolean isVanished() {
        for (MetadataValue value : player.getMetadata("vanished")) {
            if (value.asBoolean()) {
                return true;
            }
        }
        return false;
    }

    /** The player's scale attribute (/attribute ... minecraft:scale), or 1 when following it is off. */
    private float playerScale(PluginConfig cfg) {
        if (!cfg.followPlayerScale) {
            return 1f;
        }
        AttributeInstance attr = player.getAttribute(Attribute.SCALE);
        return attr == null ? 1f : (float) attr.getValue();
    }

    private void spawn(PluginConfig cfg) {
        float scale = playerScale(cfg);
        lastScale = scale;
        Location at = player.getLocation();
        at.setYaw(0f);
        at.setPitch(0f);
        VisibilityHandler visibility = plugin.visibility();
        boolean hideFromOwner = !cfg.selfView;
        for (LineConfig lc : group.lines) {
            TagLine<?> line = TagLine.create(plugin, lc);
            try {
                line.setPlayerScale(scale);
                line.spawn(player, at, visibility, hideFromOwner);
                lines.add(line);
            } catch (RuntimeException ex) {
                line.remove(visibility);
                plugin.getLogger().log(Level.WARNING, "Could not spawn a " + lc.type + " line for " + player.getName(), ex);
            }
        }
        spawned = true;
        sneaking = false;
        if (player.isSneaking()) {
            applySneak(true, cfg);
        }
    }

    private void despawn() {
        if (lines.isEmpty()) {
            spawned = false;
            return;
        }
        VisibilityHandler visibility = plugin.visibility();
        for (int i = 0, n = lines.size(); i < n; i++) {
            try {
                lines.get(i).remove(visibility);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.FINE, "Failed to remove a tag line", ex);
            }
        }
        lines.clear();
        spawned = false;
    }

    private void applySneak(boolean nowSneaking, PluginConfig cfg) {
        sneaking = nowSneaking;
        if (cfg.sneakMode != PluginConfig.SneakMode.DIM) {
            return;
        }
        for (int i = 0, n = lines.size(); i < n; i++) {
            lines.get(i).setDimmed(nowSneaking, cfg);
        }
    }
}
