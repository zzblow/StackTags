package dev.zzblow.stacktags.visibility;

import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

/**
 * Decides who receives a tag entity. Global hiding (sneak HIDE, invisible, spectator, dead,
 * /stacktags hide) removes the entities outright; distance is handled by the display view range.
 * What is left per viewer is keeping the owner from seeing their own tag.
 */
public interface VisibilityHandler {

    /** Called inside the spawn consumer, before the entity is added to the world. */
    void beforeSpawn(Display display, Player owner, boolean hideFromOwner);

    /** Called right after the entity was added to the world. */
    void afterSpawn(Display display, Player owner, boolean hideFromOwner);

    /** Called right after the entity was removed. */
    void afterRemove(Display display, Player owner);

    String name();

    default void shutdown() {
    }
}
