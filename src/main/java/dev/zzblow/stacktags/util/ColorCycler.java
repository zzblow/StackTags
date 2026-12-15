package dev.zzblow.stacktags.util;

import dev.zzblow.stacktags.config.AnimationConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.util.HSVLike;

import java.util.List;

/**
 * Builds every frame of a rainbow/gradient cycle up front, so the animation task only swaps a
 * reference each step. Frames are rebuilt only when the underlying text changes.
 */
public final class ColorCycler {

    private ColorCycler() {
    }

    public static Component[] frames(String plain, AnimationConfig a) {
        int[] cps = plain.codePoints().toArray();
        int n = cps.length;
        Component[] out = new Component[a.colorFrames];
        for (int f = 0; f < out.length; f++) {
            float shift = (float) f / out.length;
            TextComponent.Builder b = Component.text();
            for (TextDecoration d : a.decorations) {
                b.decoration(d, true);
            }
            for (int i = 0; i < n; i++) {
                float pos = n <= 1 ? 0f : (float) i / n;
                float t = pos * a.colorSpread - shift;
                t -= (float) Math.floor(t);
                b.append(Component.text(new String(cps, i, 1), sample(a, t)));
            }
            out[f] = b.build();
        }
        return out;
    }

    private static TextColor sample(AnimationConfig a, float t) {
        if (a.colorMode == AnimationConfig.ColorMode.RAINBOW) {
            return TextColor.color(HSVLike.hsvLike(t, 1f, 1f));
        }
        List<TextColor> colors = a.colors;
        int k = colors.size();
        float scaled = t * k;
        int idx = Math.min(k - 1, (int) scaled);
        float frac = scaled - idx;
        return TextColor.lerp(frac, colors.get(idx), colors.get((idx + 1) % k));
    }
}
