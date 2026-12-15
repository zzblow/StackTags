package dev.zzblow.stacktags.task;

import dev.zzblow.stacktags.tag.PlayerTag;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;

import java.util.function.Consumer;

/**
 * Folia: one entity-scheduler task per player, because a single global task cannot touch entities
 * that live in other regions. It follows the player across regions.
 */
public final class PlayerTagTickTask implements Consumer<ScheduledTask> {

    private final PlayerTag tag;

    public PlayerTagTickTask(PlayerTag tag) {
        this.tag = tag;
    }

    @Override
    public void accept(ScheduledTask task) {
        tag.tick();
    }
}
