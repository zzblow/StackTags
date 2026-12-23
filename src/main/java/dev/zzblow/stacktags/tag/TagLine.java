package dev.zzblow.stacktags.tag;

import dev.zzblow.stacktags.StackTagsPlugin;
import dev.zzblow.stacktags.config.AnimationConfig;
import dev.zzblow.stacktags.config.LineConfig;
import dev.zzblow.stacktags.config.PluginConfig;
import dev.zzblow.stacktags.visibility.VisibilityHandler;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * One display entity riding the player. Position in the stack is a transformation translation, so
 * the entity itself never needs to be teleported: the client moves passengers with the player.
 */
public abstract class TagLine<D extends Display> {

    public static final String ENTITY_TAG = "stacktags";

    protected final StackTagsPlugin plugin;
    protected final LineConfig cfg;
    protected Player owner;
    protected D entity;

    private int motionStep;
    private int nextMotionAt;
    /** The owner's scale attribute; the whole line (size and height in the stack) is multiplied by it. */
    private float playerScale = 1f;

    protected TagLine(StackTagsPlugin plugin, LineConfig cfg) {
        this.plugin = plugin;
        this.cfg = cfg;
    }

    public static TagLine<?> create(StackTagsPlugin plugin, LineConfig cfg) {
        return switch (cfg.type) {
            case TEXT -> new TextTagLine(plugin, cfg);
            case ITEM -> new ItemTagLine(plugin, cfg);
            case BLOCK -> new BlockTagLine(plugin, cfg);
        };
    }

    protected abstract Class<D> entityClass();

    /** Type-specific setup, run inside the spawn consumer before the entity enters the world. */
    protected abstract void configure(D display);

    /** Per-tick work besides motion (text refresh, colour frames). */
    protected void onTick(int age) {
    }

    /** Sneak dimming. Non-text lines can be hidden by dropping the view range to zero. */
    public void setDimmed(boolean dimmed, PluginConfig settings) {
        if (entity != null && settings.sneakHideNonText) {
            entity.setViewRange(dimmed ? 0f : cfg.viewRange);
        }
    }

    public final void spawn(Player owner, Location at, VisibilityHandler visibility, boolean hideFromOwner) {
        this.owner = owner;
        this.motionStep = 0;
        this.nextMotionAt = 0;
        this.entity = at.getWorld().spawn(at, entityClass(), d -> {
            d.setPersistent(false);
            d.addScoreboardTag(ENTITY_TAG);
            d.setBillboard(cfg.billboard);
            d.setViewRange(cfg.viewRange);
            d.setShadowRadius(0f);
            d.setShadowStrength(0f);
            if (cfg.fullBright) {
                d.setBrightness(new Display.Brightness(15, 15));
            }
            d.setTeleportDuration(0);
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(0);
            d.setTransformation(buildTransformation());
            configure(d);
            visibility.beforeSpawn(d, owner, hideFromOwner);
        });
        owner.addPassenger(entity);
        visibility.afterSpawn(entity, owner, hideFromOwner);
    }

    public final void remove(VisibilityHandler visibility) {
        D e = entity;
        entity = null;
        if (e != null) {
            e.remove();
            if (owner != null) {
                visibility.afterRemove(e, owner);
            }
        }
        owner = null;
    }

    /** False if something dismounted or killed the entity behind our back. */
    public final boolean isAttachedTo(Player player) {
        if (entity == null || !entity.isValid()) {
            return false;
        }
        Entity vehicle = entity.getVehicle();
        return vehicle != null && vehicle.getEntityId() == player.getEntityId();
    }

    /** Resizes the line to the owner's scale. Before spawn it only stores the value. */
    public final void setPlayerScale(float scale) {
        if (scale == playerScale) {
            return;
        }
        playerScale = scale;
        if (entity != null) {
            entity.setInterpolationDelay(0);
            entity.setInterpolationDuration(5);
            entity.setTransformation(buildTransformation());
        }
    }

    public final void tick(int age) {
        if (entity == null) {
            return;
        }
        onTick(age);
        AnimationConfig a = cfg.animation;
        if (a == null || !a.hasMotion() || age < nextMotionAt) {
            return;
        }
        nextMotionAt = age + a.period;
        motionStep++;
        // Delay 0 starts interpolating towards the new transformation as soon as the client gets it.
        entity.setInterpolationDelay(0);
        entity.setInterpolationDuration(a.period);
        entity.setTransformation(buildTransformation());
    }

    /**
     * Builds the transformation for the current motion step. New vectors every call on purpose: the
     * server may keep references to what we pass in, so reusing scratch objects is unsafe. This runs
     * once per motion step per line, not every tick.
     */
    private Transformation buildTransformation() {
        AnimationConfig a = cfg.animation;
        float mul = 1f;
        float dy = 0f;
        float degrees = 0f;
        if (a != null) {
            float sign = (motionStep & 1) == 0 ? 1f : -1f;
            if (a.pulse > 0f) {
                mul += a.pulse * sign;
            }
            if (a.bob > 0f) {
                dy = a.bob * sign;
            }
            if (a.rotate) {
                degrees = (a.rotateStep * motionStep) % 360f;
            }
        }
        float ps = playerScale;
        float sx = cfg.scaleX * mul * ps;
        float sy = cfg.scaleY * mul * ps;
        float sz = cfg.scaleZ * mul * ps;
        Quaternionf left = new Quaternionf();
        if (degrees != 0f) {
            left.rotateY((float) Math.toRadians(degrees));
        }
        Vector3f translation = new Vector3f(cfg.offsetX * ps, (cfg.layoutY() + cfg.offsetY + dy) * ps, cfg.offsetZ * ps);
        adjustTranslation(translation, left, sx, sz);
        return new Transformation(translation, left, new Vector3f(sx, sy, sz), new Quaternionf());
    }

    /** Hook for block lines, whose model origin is a corner rather than the centre. */
    protected void adjustTranslation(Vector3f translation, Quaternionf rotation, float sx, float sz) {
    }
}
