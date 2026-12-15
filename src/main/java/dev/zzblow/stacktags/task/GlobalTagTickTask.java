package dev.zzblow.stacktags.task;

import dev.zzblow.stacktags.tag.PlayerTag;
import dev.zzblow.stacktags.tag.TagManager;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Paper: the one shared task that drives refreshes and animations for every tag.
 * Index loop over a copy-on-write list, so a tick allocates nothing.
 */
public final class GlobalTagTickTask implements Runnable {

    private final TagManager tags;
    private final Logger logger;

    public GlobalTagTickTask(TagManager tags, Logger logger) {
        this.tags = tags;
        this.logger = logger;
    }

    @Override
    public void run() {
        List<PlayerTag> list = tags.tickList();
        for (int i = 0, n = list.size(); i < n; i++) {
            PlayerTag tag;
            try {
                tag = list.get(i);
            } catch (IndexOutOfBoundsException ex) {
                return; // list shrank mid-iteration (cannot happen on the main thread, kept for safety)
            }
            try {
                tag.tick();
            } catch (RuntimeException ex) {
                logger.log(Level.WARNING, "Error ticking tag of " + tag.player().getName(), ex);
            }
        }
    }
}
