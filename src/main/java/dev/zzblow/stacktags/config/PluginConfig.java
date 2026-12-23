package dev.zzblow.stacktags.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/** Immutable snapshot of config.yml. Swapped atomically on reload. */
public final class PluginConfig {

    public enum VisibilityMode { AUTO, BUKKIT, PACKETEVENTS }

    public enum SneakMode { DIM, HIDE, NONE }

    public final VisibilityMode visibilityMode;
    public final boolean selfView;
    public final boolean hideVanillaNametag;
    public final String teamName;
    public final float baseOffset;
    public final float viewRangeBlocks;
    public final SneakMode sneakMode;
    public final int sneakTextOpacity;
    public final boolean sneakHideNonText;
    public final boolean hideWhenInvisible;
    public final boolean hideInSpectator;
    public final boolean hideWhenVanished;
    public final boolean followPlayerScale;
    public final boolean respawnOnTeleport;
    public final int respawnDelay;
    public final int stateCheckInterval;
    public final int groupCheckInterval;
    public final boolean legacyColors;
    public final boolean updateCheck;

    /** Sorted by priority, highest first. */
    public final List<GroupConfig> groups;

    public final String prefix;
    public final Map<String, String> messages;
    public final List<String> help;

    private PluginConfig(FileConfiguration c, Logger log) {
        ConfigurationSection s = c.getConfigurationSection("settings");
        if (s == null) {
            s = c.createSection("settings");
        }
        this.visibilityMode = LineConfig.parseEnum(VisibilityMode.class, s.getString("visibility-mode"),
                VisibilityMode.AUTO, log, "settings.visibility-mode");
        this.selfView = s.getBoolean("self-view", false);
        this.hideVanillaNametag = s.getBoolean("hide-vanilla-nametag", true);
        String team = s.getString("team-name", "zz_stacktags");
        this.teamName = team.length() > 64 ? team.substring(0, 64) : team;
        this.baseOffset = (float) s.getDouble("base-offset", 0.3);
        this.viewRangeBlocks = (float) Math.max(1.0, s.getDouble("view-range", 48.0));
        this.sneakMode = LineConfig.parseEnum(SneakMode.class, s.getString("sneak-mode"), SneakMode.DIM, log, "settings.sneak-mode");
        this.sneakTextOpacity = Math.max(26, Math.min(255, s.getInt("sneak-text-opacity", 90)));
        this.sneakHideNonText = s.getBoolean("sneak-hide-non-text", true);
        this.hideWhenInvisible = s.getBoolean("hide-when-invisible", true);
        this.hideInSpectator = s.getBoolean("hide-in-spectator", true);
        this.hideWhenVanished = s.getBoolean("hide-when-vanished", true);
        this.followPlayerScale = s.getBoolean("follow-player-scale", true);
        this.respawnOnTeleport = s.getBoolean("respawn-on-teleport", true);
        this.respawnDelay = Math.max(1, s.getInt("respawn-delay", 2));
        this.stateCheckInterval = Math.max(1, s.getInt("state-check-interval", 5));
        this.groupCheckInterval = Math.max(1, s.getInt("group-check-interval", 100));
        this.legacyColors = s.getBoolean("legacy-colors", true);
        this.updateCheck = s.getBoolean("update-check", true);

        List<GroupConfig> parsed = new ArrayList<>();
        ConfigurationSection groupsSection = c.getConfigurationSection("groups");
        if (groupsSection != null) {
            for (String key : groupsSection.getKeys(false)) {
                ConfigurationSection g = groupsSection.getConfigurationSection(key);
                if (g != null) {
                    parsed.add(GroupConfig.parse(key, g, baseOffset, viewRangeBlocks, log));
                }
            }
        }
        if (parsed.isEmpty()) {
            log.warning("No groups configured - nobody will get a tag.");
        }
        parsed.sort(Comparator.comparingInt((GroupConfig g) -> g.priority).reversed());
        this.groups = List.copyOf(parsed);

        ConfigurationSection m = c.getConfigurationSection("messages");
        Map<String, String> msgs = new HashMap<>();
        List<String> helpLines = List.of();
        String pre = "";
        if (m != null) {
            pre = m.getString("prefix", "");
            helpLines = m.getStringList("help");
            for (String key : m.getKeys(false)) {
                if (m.isString(key)) {
                    msgs.put(key, m.getString(key));
                }
            }
        }
        this.prefix = pre;
        this.messages = Map.copyOf(msgs);
        this.help = List.copyOf(helpLines);
    }

    public static PluginConfig load(FileConfiguration c, Logger log) {
        return new PluginConfig(c, log);
    }

    public GroupConfig selectGroup(Player player) {
        for (int i = 0, n = groups.size(); i < n; i++) {
            GroupConfig g = groups.get(i);
            if (g.matches(player)) {
                return g;
            }
        }
        return null;
    }
}
