package dev.zzblow.stacktags;

import dev.zzblow.stacktags.command.StackTagsCommand;
import dev.zzblow.stacktags.config.PluginConfig;
import dev.zzblow.stacktags.hook.PlaceholderResolver;
import dev.zzblow.stacktags.listener.PlayerTagListener;
import dev.zzblow.stacktags.tag.TagManager;
import dev.zzblow.stacktags.tag.VanillaNametagHider;
import dev.zzblow.stacktags.task.GlobalTagTickTask;
import dev.zzblow.stacktags.util.Schedulers;
import dev.zzblow.stacktags.util.UpdateChecker;
import dev.zzblow.stacktags.visibility.BukkitVisibilityHandler;
import dev.zzblow.stacktags.visibility.PacketEventsVisibilityHandler;
import dev.zzblow.stacktags.visibility.VisibilityHandler;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.logging.Level;

public final class StackTagsPlugin extends JavaPlugin {

    /** Plugin id from bstats.org (https://bstats.org/plugin/bukkit/StackTags). 0 turns metrics off. */
    private static final int BSTATS_ID = 36140;

    private volatile PluginConfig settings;
    private UpdateChecker updateChecker;
    private PlaceholderResolver placeholders;
    private VisibilityHandler visibility;
    private VanillaNametagHider nametagHider;
    private TagManager tags;
    private BukkitTask globalTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.settings = PluginConfig.load(getConfig(), getLogger());
        this.placeholders = new PlaceholderResolver();
        this.visibility = createVisibility(settings.visibilityMode);
        this.nametagHider = new VanillaNametagHider(this);
        nametagHider.enable(settings);
        this.tags = new TagManager(this);
        tags.removeOrphans();

        getServer().getPluginManager().registerEvents(new PlayerTagListener(this), this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register("stacktags", "StackTags commands", List.of("st"), new StackTagsCommand(this)));

        if (!Schedulers.FOLIA) {
            globalTask = Bukkit.getScheduler().runTaskTimer(this, new GlobalTagTickTask(tags, getLogger()), 1L, 1L);
        }

        // Players already online (plugin reloaded at runtime).
        for (Player player : Bukkit.getOnlinePlayers()) {
            Schedulers.runFor(this, player, () -> tags.track(player));
        }

        if (BSTATS_ID > 0) {
            new Metrics(this, BSTATS_ID);
        }
        this.updateChecker = new UpdateChecker(this);
        if (settings.updateCheck) {
            updateChecker.start();
        }

        getLogger().info("Enabled v" + getPluginMeta().getVersion() + " (text pages supported). Visibility: " + visibility.name()
                + ", PlaceholderAPI: " + (placeholders.hasPlaceholderApi() ? "yes" : "no")
                + ", scheduler: " + (Schedulers.FOLIA ? "Folia (per-player)" : "Paper (shared task)")
                + ", groups: " + settings.groups.size());
    }

    @Override
    public void onDisable() {
        if (globalTask != null) {
            globalTask.cancel();
            globalTask = null;
        }
        if (tags != null) {
            tags.shutdown();
        }
        if (nametagHider != null) {
            nametagHider.disable();
        }
        if (visibility != null) {
            try {
                visibility.shutdown();
            } catch (RuntimeException | LinkageError ex) {
                getLogger().log(Level.FINE, "Visibility shutdown failed", ex);
            }
        }
    }

    /** Reloads config.yml and rebuilds every tag. Returns the number of tags rebuilt. */
    public int reload() {
        reloadConfig();
        PluginConfig next = PluginConfig.load(getConfig(), getLogger());
        if (next.visibilityMode != settings.visibilityMode) {
            getLogger().warning("visibility-mode changed - restart the server to apply it.");
        }
        boolean teamChanged = next.hideVanillaNametag != settings.hideVanillaNametag
                || !next.teamName.equals(settings.teamName);
        this.settings = next;
        if (teamChanged) {
            nametagHider.enable(next);
            for (Player player : Bukkit.getOnlinePlayers()) {
                nametagHider.add(player);
            }
        }
        return tags.rebuildAll();
    }

    private VisibilityHandler createVisibility(PluginConfig.VisibilityMode mode) {
        boolean packetEvents = getServer().getPluginManager().isPluginEnabled("packetevents");
        if (mode == PluginConfig.VisibilityMode.PACKETEVENTS && !packetEvents) {
            getLogger().warning("visibility-mode is PACKETEVENTS but PacketEvents is not installed - using Bukkit.");
        }
        if (packetEvents && mode != PluginConfig.VisibilityMode.BUKKIT) {
            try {
                return new PacketEventsVisibilityHandler();
            } catch (Throwable ex) {
                getLogger().log(Level.WARNING, "PacketEvents hook failed - using Bukkit visibility.", ex);
            }
        }
        return new BukkitVisibilityHandler(this);
    }

    public PluginConfig settings() {
        return settings;
    }

    public PlaceholderResolver placeholders() {
        return placeholders;
    }

    public VisibilityHandler visibility() {
        return visibility;
    }

    public VanillaNametagHider nametagHider() {
        return nametagHider;
    }

    public TagManager tags() {
        return tags;
    }

    public UpdateChecker updateChecker() {
        return updateChecker;
    }
}
