package dev.zzblow.stacktags.config;

import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Optional per-line animation. Motion (bob, pulse, rotate) is stepped every {@link #period} ticks
 * and smoothed on the client with display interpolation. Colour cycling uses precomputed frames.
 */
public final class AnimationConfig {

    public enum ColorMode { NONE, RAINBOW, GRADIENT }

    public final int period;
    public final float bob;
    public final float pulse;
    public final boolean rotate;
    public final float rotateStep;

    public final ColorMode colorMode;
    public final List<TextColor> colors;
    public final int colorInterval;
    public final int colorFrames;
    public final float colorSpread;
    public final Set<TextDecoration> decorations;

    private AnimationConfig(ConfigurationSection s, Logger log, String where) {
        this.period = Math.max(2, s.getInt("period", 20));
        this.bob = (float) Math.max(0.0, s.getDouble("bob", 0.0));
        this.pulse = (float) Math.max(0.0, Math.min(0.9, s.getDouble("pulse", 0.0)));
        this.rotate = s.getBoolean("rotate", false);
        float step = (float) s.getDouble("rotate-step", 90.0);
        if (step <= 0f || step >= 180f) {
            log.warning(where + ": rotate-step must be between 0 and 180, using 90.");
            step = 90f;
        }
        this.rotateStep = step;

        ColorMode mode;
        try {
            mode = ColorMode.valueOf(s.getString("color", "none").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            log.warning(where + ": unknown animation colour '" + s.getString("color") + "', disabling it.");
            mode = ColorMode.NONE;
        }

        List<TextColor> parsed = new ArrayList<>();
        for (String hex : s.getStringList("colors")) {
            TextColor c = TextColor.fromHexString(hex.trim());
            if (c == null) {
                log.warning(where + ": invalid colour '" + hex + "', skipping it.");
            } else {
                parsed.add(c);
            }
        }
        if (mode == ColorMode.GRADIENT && parsed.size() < 2) {
            log.warning(where + ": gradient needs at least two colours, falling back to red/white.");
            parsed.clear();
            parsed.add(TextColor.color(0xFF3B3B));
            parsed.add(TextColor.color(0xFFFFFF));
        }
        this.colorMode = mode;
        this.colors = List.copyOf(parsed);
        this.colorInterval = Math.max(1, s.getInt("color-interval", 2));
        this.colorFrames = Math.max(2, Math.min(256, s.getInt("color-frames", 24)));
        this.colorSpread = (float) Math.max(0.01, s.getDouble("color-spread", 1.0));

        Set<TextDecoration> decos = EnumSet.noneOf(TextDecoration.class);
        for (String name : s.getStringList("decorations")) {
            TextDecoration d = TextDecoration.NAMES.value(name.toLowerCase(Locale.ROOT));
            if (d == null) {
                log.warning(where + ": unknown decoration '" + name + "'.");
            } else {
                decos.add(d);
            }
        }
        this.decorations = Set.copyOf(decos);
    }

    public static AnimationConfig parse(ConfigurationSection s, Logger log, String where) {
        if (s == null) {
            return null;
        }
        AnimationConfig a = new AnimationConfig(s, log, where);
        return a.hasMotion() || a.hasColor() ? a : null;
    }

    public boolean hasMotion() {
        return bob > 0f || pulse > 0f || rotate;
    }

    public boolean hasColor() {
        return colorMode != ColorMode.NONE;
    }
}
