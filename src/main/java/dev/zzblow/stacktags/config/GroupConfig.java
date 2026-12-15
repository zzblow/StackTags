package dev.zzblow.stacktags.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/** A permission-gated set of lines. */
public final class GroupConfig {

    public final String name;
    public final int priority;
    public final String permission;
    public final List<LineConfig> lines;

    private GroupConfig(String name, int priority, String permission, List<LineConfig> lines) {
        this.name = name;
        this.priority = priority;
        this.permission = permission;
        this.lines = lines;
    }

    static GroupConfig parse(String name, ConfigurationSection s, float baseOffset, float viewRangeBlocks, Logger log) {
        int priority = s.getInt("priority", 0);
        String permission = s.getString("permission", "");
        List<LineConfig> lines = new ArrayList<>();
        MemoryConfiguration scratch = new MemoryConfiguration();
        List<Map<?, ?>> raw = s.getMapList("lines");
        for (int i = 0; i < raw.size(); i++) {
            String where = "groups." + name + ".lines[" + i + "]";
            ConfigurationSection lineSection = scratch.createSection("l" + i, raw.get(i));
            try {
                lines.add(LineConfig.parse(lineSection, viewRangeBlocks, log, where));
            } catch (IllegalArgumentException ex) {
                log.warning(where + ": " + ex.getMessage() + " - skipping this line.");
            }
        }
        layout(lines, baseOffset);
        return new GroupConfig(name, priority, permission == null ? "" : permission.trim(), List.copyOf(lines));
    }

    /** Lines are listed top to bottom; stack them upwards from the head. */
    private static void layout(List<LineConfig> lines, float baseOffset) {
        float y = baseOffset;
        for (int i = lines.size() - 1; i >= 0; i--) {
            LineConfig line = lines.get(i);
            // Item models are centred on the entity, text and block displays grow up from it.
            line.layoutY = line.type == LineConfig.Type.ITEM ? y + line.height * 0.5f : y;
            y += line.height;
        }
    }

    public boolean matches(Player player) {
        return permission.isEmpty() || player.hasPermission(permission);
    }
}
