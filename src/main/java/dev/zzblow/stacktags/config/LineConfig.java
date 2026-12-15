package dev.zzblow.stacktags.config;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;

import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

/** One line of a stacked tag, parsed from config. Immutable apart from {@link #layoutY}. */
public final class LineConfig {

    public enum Type { TEXT, ITEM, BLOCK }

    public final Type type;

    // text
    public final String text;
    /** Optional pages that a text line cycles through. Empty = just {@link #text}. */
    public final List<String> pages;
    public final int pageInterval;
    public final int refresh;
    public final boolean shadow;
    public final boolean seeThrough;
    public final boolean defaultBackground;
    public final int backgroundArgb;
    public final int opacity;
    public final int lineWidth;
    public final TextDisplay.TextAlignment alignment;

    // item / block
    public final Material material;
    public final ItemDisplay.ItemDisplayTransform itemTransform;
    public final BlockData blockData;

    // shared
    public final float scaleX;
    public final float scaleY;
    public final float scaleZ;
    public final float height;
    public final float offsetX;
    public final float offsetY;
    public final float offsetZ;
    public final Display.Billboard billboard;
    public final float viewRange; // already in display units (blocks / 64)
    public final boolean fullBright;
    public final AnimationConfig animation;

    /** Y position inside the stack, filled in by {@link GroupConfig}. */
    float layoutY;

    private LineConfig(Type type, ConfigurationSection s, float defaultViewRangeBlocks, Logger log, String where) {
        this.type = type;

        this.pages = List.copyOf(s.getStringList("pages"));
        this.pageInterval = Math.max(1, s.getInt("page-interval", 100));
        this.text = s.getString("text", pages.isEmpty() ? "" : pages.get(0));
        if (type == Type.TEXT && text.isBlank() && pages.isEmpty()) {
            log.warning(where + ": text line has no 'text' or 'pages' - it will be invisible.");
        }
        this.refresh = Math.max(0, s.getInt("refresh", 0));
        this.shadow = s.getBoolean("shadow", false);
        this.seeThrough = s.getBoolean("see-through", false);
        String bg = s.getString("background", "default").trim();
        if (bg.equalsIgnoreCase("default")) {
            this.defaultBackground = true;
            this.backgroundArgb = 0x40000000;
        } else {
            this.defaultBackground = false;
            this.backgroundArgb = parseArgb(bg, log, where);
        }
        this.opacity = Math.max(26, Math.min(255, s.getInt("opacity", 255)));
        this.lineWidth = Math.max(1, s.getInt("line-width", 200));
        this.alignment = parseEnum(TextDisplay.TextAlignment.class, s.getString("alignment"),
                TextDisplay.TextAlignment.CENTER, log, where + " alignment");

        Material mat = null;
        if (type == Type.ITEM) {
            String name = s.getString("material", "STONE");
            mat = Material.matchMaterial(name);
            if (mat == null || !mat.isItem()) {
                throw new IllegalArgumentException("unknown item material '" + name + "'");
            }
        }
        this.material = mat;
        this.itemTransform = parseEnum(ItemDisplay.ItemDisplayTransform.class, s.getString("item-transform"),
                ItemDisplay.ItemDisplayTransform.FIXED, log, where + " item-transform");

        BlockData data = null;
        if (type == Type.BLOCK) {
            String raw = s.getString("block", "minecraft:stone");
            try {
                data = Bukkit.createBlockData(raw);
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("invalid block data '" + raw + "'");
            }
        }
        this.blockData = data;

        float[] scale = readVector(s, "scale", 1f);
        this.scaleX = scale[0];
        this.scaleY = scale[1];
        this.scaleZ = scale[2];
        float[] offset = readVector(s, "offset", 0f);
        if (!s.isList("offset") && !s.isConfigurationSection("offset")) {
            // A single number means a vertical offset only.
            offset[0] = 0f;
            offset[1] = (float) s.getDouble("offset", 0.0);
            offset[2] = 0f;
        }
        this.offsetX = offset[0];
        this.offsetY = offset[1];
        this.offsetZ = offset[2];

        float defaultHeight = switch (type) {
            case TEXT -> 0.27f * scaleY * (1 + countNewlines(text));
            case ITEM -> 0.5f * scaleY + 0.06f;
            case BLOCK -> scaleY + 0.06f;
        };
        this.height = (float) s.getDouble("height", defaultHeight);

        Display.Billboard defaultBillboard = type == Type.TEXT ? Display.Billboard.CENTER : Display.Billboard.VERTICAL;
        this.billboard = parseEnum(Display.Billboard.class, s.getString("billboard"), defaultBillboard, log, where + " billboard");
        this.viewRange = (float) Math.max(0.0, s.getDouble("view-range", defaultViewRangeBlocks)) / 64f;
        this.fullBright = s.getBoolean("full-bright", type != Type.TEXT);
        this.animation = AnimationConfig.parse(s.getConfigurationSection("animation"), log, where + " animation");
    }

    public static LineConfig parse(ConfigurationSection s, float defaultViewRangeBlocks, Logger log, String where) {
        String rawType = s.getString("type", "text");
        Type type;
        try {
            type = Type.valueOf(rawType.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("unknown line type '" + rawType + "'");
        }
        return new LineConfig(type, s, defaultViewRangeBlocks, log, where);
    }

    public float layoutY() {
        return layoutY;
    }

    /** Opacity as the signed byte the TextDisplay API expects (255 -> -1). */
    public byte opacityByte() {
        return (byte) opacity;
    }

    private static int countNewlines(String s) {
        int n = 0;
        int idx = 0;
        while ((idx = s.indexOf("<newline>", idx)) >= 0) {
            n++;
            idx += 9;
        }
        idx = 0;
        while ((idx = s.indexOf("<br>", idx)) >= 0) {
            n++;
            idx += 4;
        }
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '\n') {
                n++;
            }
        }
        return n;
    }

    private static float[] readVector(ConfigurationSection s, String key, float def) {
        float[] out = {def, def, def};
        if (s.isList(key)) {
            List<Double> list = s.getDoubleList(key);
            for (int i = 0; i < 3 && i < list.size(); i++) {
                out[i] = list.get(i).floatValue();
            }
        } else if (s.isConfigurationSection(key)) {
            ConfigurationSection v = s.getConfigurationSection(key);
            out[0] = (float) v.getDouble("x", def);
            out[1] = (float) v.getDouble("y", def);
            out[2] = (float) v.getDouble("z", def);
        } else if (s.contains(key)) {
            float f = (float) s.getDouble(key, def);
            out[0] = f;
            out[1] = f;
            out[2] = f;
        }
        return out;
    }

    private static int parseArgb(String raw, Logger log, String where) {
        if (raw.equalsIgnoreCase("none") || raw.equalsIgnoreCase("transparent")) {
            return 0;
        }
        String hex = raw.startsWith("#") ? raw.substring(1) : raw;
        try {
            if (hex.length() == 6) {
                return 0xFF000000 | Integer.parseUnsignedInt(hex, 16);
            }
            if (hex.length() == 8) {
                return (int) Long.parseLong(hex, 16);
            }
        } catch (NumberFormatException ignored) {
            // fall through
        }
        log.warning(where + ": invalid background '" + raw + "', using #40000000.");
        return 0x40000000;
    }

    static <E extends Enum<E>> E parseEnum(Class<E> type, String raw, E def, Logger log, String where) {
        if (raw == null || raw.isBlank()) {
            return def;
        }
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            log.warning(where + ": unknown value '" + raw + "', using " + def.name().toLowerCase(Locale.ROOT) + ".");
            return def;
        }
    }
}
