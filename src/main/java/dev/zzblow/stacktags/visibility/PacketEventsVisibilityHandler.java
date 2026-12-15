package dev.zzblow.stacktags.visibility;

import com.github.retrooper.packetevents.PacketEvents;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps a map of tag entity id -> owner and drops the spawn packet when it is addressed to the owner.
 * Only loaded when PacketEvents is installed. PacketEvents is never shaded: we register one
 * listener on the server's existing instance.
 */
public final class PacketEventsVisibilityHandler implements VisibilityHandler {

    private final Map<Integer, UUID> ownerByEntityId = new ConcurrentHashMap<>();
    private final SelfTagPacketListener listener = new SelfTagPacketListener(ownerByEntityId);

    public PacketEventsVisibilityHandler() {
        PacketEvents.getAPI().getEventManager().registerListener(listener);
    }

    @Override
    public void beforeSpawn(Display display, Player owner, boolean hideFromOwner) {
        // Must be filled in before the entity is added: the tracker sends spawn packets immediately.
        if (hideFromOwner) {
            ownerByEntityId.put(display.getEntityId(), owner.getUniqueId());
        }
    }

    @Override
    public void afterSpawn(Display display, Player owner, boolean hideFromOwner) {
        // nothing to do
    }

    @Override
    public void afterRemove(Display display, Player owner) {
        ownerByEntityId.remove(display.getEntityId());
    }

    @Override
    public String name() {
        return "PacketEvents";
    }

    @Override
    public void shutdown() {
        PacketEvents.getAPI().getEventManager().unregisterListener(listener);
        ownerByEntityId.clear();
    }
}
