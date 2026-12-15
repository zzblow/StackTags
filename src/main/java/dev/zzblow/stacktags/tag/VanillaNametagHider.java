package dev.zzblow.stacktags.tag;

import dev.zzblow.stacktags.StackTagsPlugin;
import dev.zzblow.stacktags.config.PluginConfig;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

/** Hides the vanilla nametag with a main-scoreboard team set to nametag visibility NEVER. */
public final class VanillaNametagHider {

    private final StackTagsPlugin plugin;
    private Team team;

    public VanillaNametagHider(StackTagsPlugin plugin) {
        this.plugin = plugin;
    }

    public void enable(PluginConfig cfg) {
        disable();
        if (!cfg.hideVanillaNametag) {
            return;
        }
        try {
            Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
            Team t = board.getTeam(cfg.teamName);
            if (t == null) {
                t = board.registerNewTeam(cfg.teamName);
            }
            t.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
            this.team = t;
        } catch (Throwable ex) {
            // Folia does not support the main scoreboard.
            plugin.getLogger().warning("Could not set up the nametag team (" + ex.getClass().getSimpleName()
                    + "). Vanilla nametags will stay visible; hide them with another plugin.");
            this.team = null;
        }
    }

    public void add(Player player) {
        Team t = team;
        if (t != null) {
            try {
                t.addEntry(player.getName());
            } catch (RuntimeException ignored) {
                // team unregistered by someone else
            }
        }
    }

    public void remove(Player player) {
        Team t = team;
        if (t != null) {
            try {
                t.removeEntry(player.getName());
            } catch (RuntimeException ignored) {
                // team unregistered by someone else
            }
        }
    }

    public void disable() {
        Team t = team;
        team = null;
        if (t != null) {
            try {
                t.unregister();
            } catch (RuntimeException ignored) {
                // already gone
            }
        }
    }
}
