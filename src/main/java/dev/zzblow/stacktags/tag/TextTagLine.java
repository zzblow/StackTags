package dev.zzblow.stacktags.tag;

import dev.zzblow.stacktags.StackTagsPlugin;
import dev.zzblow.stacktags.config.AnimationConfig;
import dev.zzblow.stacktags.config.LineConfig;
import dev.zzblow.stacktags.config.PluginConfig;
import dev.zzblow.stacktags.util.ColorCycler;
import dev.zzblow.stacktags.util.LegacyColors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Color;
import org.bukkit.entity.TextDisplay;

final class TextTagLine extends TagLine<TextDisplay> {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private String lastRaw;
    private Component[] frames;
    private int frame;
    private int lastRefresh;
    private int page;
    private boolean dimmed;

    TextTagLine(StackTagsPlugin plugin, LineConfig cfg) {
        super(plugin, cfg);
    }

    @Override
    protected Class<TextDisplay> entityClass() {
        return TextDisplay.class;
    }

    @Override
    protected void configure(TextDisplay d) {
        lastRaw = null;
        frames = null;
        frame = 0;
        lastRefresh = 0;
        page = 0;
        dimmed = false;
        d.setShadowed(cfg.shadow);
        d.setSeeThrough(cfg.seeThrough);
        d.setLineWidth(cfg.lineWidth);
        d.setAlignment(cfg.alignment);
        d.setTextOpacity(cfg.opacityByte());
        applyBackground(d, false);
        refreshText(d);
    }

    @Override
    protected void onTick(int age) {
        int pageCount = cfg.pages.size();
        if (pageCount > 1 && age % cfg.pageInterval == 0) {
            page = (page + 1) % pageCount;
            refreshText(entity); // only sends a packet if the new page renders differently
        }
        if (cfg.refresh > 0 && age - lastRefresh >= cfg.refresh) {
            lastRefresh = age;
            refreshText(entity);
        }
        Component[] f = frames;
        AnimationConfig a = cfg.animation;
        if (f != null && age % a.colorInterval == 0) {
            frame = (frame + 1) % f.length;
            entity.text(f[frame]);
        }
    }

    /** Resolves placeholders and only touches the entity (and sends a packet) if the text changed. */
    private void refreshText(TextDisplay d) {
        String source = cfg.pages.isEmpty() ? cfg.text : cfg.pages.get(page);
        String raw = plugin.placeholders().resolve(owner, source);
        if (raw.equals(lastRaw)) {
            return;
        }
        lastRaw = raw;
        String mm = plugin.settings().legacyColors ? LegacyColors.toMiniMessage(raw) : raw;
        Component parsed = MM.deserialize(mm);
        AnimationConfig a = cfg.animation;
        if (a != null && a.hasColor()) {
            frames = ColorCycler.frames(PlainTextComponentSerializer.plainText().serialize(parsed), a);
            if (frame >= frames.length) {
                frame = 0;
            }
            d.text(frames[frame]);
        } else {
            frames = null;
            d.text(parsed);
        }
    }

    @Override
    public void setDimmed(boolean dim, PluginConfig settings) {
        if (entity == null || dim == dimmed) {
            return;
        }
        dimmed = dim;
        entity.setSeeThrough(!dim && cfg.seeThrough);
        entity.setTextOpacity(dim ? (byte) settings.sneakTextOpacity : cfg.opacityByte());
        applyBackground(entity, dim);
    }

    private void applyBackground(TextDisplay d, boolean dim) {
        if (cfg.defaultBackground) {
            d.setDefaultBackground(true);
            return;
        }
        d.setDefaultBackground(false);
        int argb = cfg.backgroundArgb;
        if (dim) {
            int alpha = (argb >>> 24) / 2;
            argb = (alpha << 24) | (argb & 0x00FFFFFF);
        }
        d.setBackgroundColor(Color.fromARGB(argb));
    }
}
