package dev.zzblow.stacktags.visibility;

import com.github.retrooper.packetevents.PacketEvents;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps a map of tag entity id -> owner and drops the spawn packet when it is addressed to the owner.
 * Also remembers which tag entities ride which player, so passenger packets from other plugins
 * (cosmetics that send their own rider list) cannot knock the tag off on the viewer's client.
 * Only loaded when PacketEvents is installed. PacketEvents is never shaded: we register one
 * listener on the server's existing instance.
 */
public final class PacketEventsVisibilityHandler implements VisibilityHandler {

    private final Map<Integer, UUID> ownerByEntityId = new ConcurrentHashMap<>();
    private final Map<Integer, Set<Integer>> tagsByVehicle = new ConcurrentHashMap<>();
    private final SelfTagPacketListener listener = new SelfTagPacketListener(ownerByEntityId, tagsByVehicle);

    public PacketEventsVisibilityHandler() {
        PacketEvents.getAPI().getEventManager().registerListener(listener);
    }

    @Override
    public void beforeSpawn(Display display, Player owner, boolean hideFromOwner) {
        // Must be filled in before the entity is added: the tracker sends spawn packets immediately.
        if (hideFromOwner) {
            ownerByEntityId.put(display.getEntityId(), owner.getUniqueId());
        }
        tagsByVehicle.computeIfAbsent(owner.getEntityId(), k -> ConcurrentHashMap.newKeySet())
                .add(display.getEntityId());
    }

    @Override
    public void afterSpawn(Display display, Player owner, boolean hideFromOwner) {
        // nothing to do
    }

    @Override
    public void afterRemove(Display display, Player owner) {
        ownerByEntityId.remove(display.getEntityId());
        tagsByVehicle.computeIfPresent(owner.getEntityId(), (k, ids) -> {
            ids.remove(display.getEntityId());
            return ids.isEmpty() ? null : ids;
        });
    }

    @Override
    public String name() {
        return "PacketEvents";
    }

    @Override
    public void shutdown() {
        PacketEvents.getAPI().getEventManager().unregisterListener(listener);
        ownerByEntityId.clear();
        tagsByVehicle.clear();
    }
}
