package dev.zzblow.stacktags.visibility;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * SPAWN_ENTITY: cancels it for a tag entity when the receiver is the tag's owner (self-view off).
 * SET_PASSENGERS: a passenger packet replaces the whole rider list on the client. Cosmetics plugins
 * send their own list for a player, which would drop the tag lines and leave them floating where they
 * spawned. Any list for a tagged player gets the tag ids added back before it leaves the server.
 */
final class SelfTagPacketListener extends PacketListenerAbstract {

    private final Map<Integer, UUID> ownerByEntityId;
    private final Map<Integer, Set<Integer>> tagsByVehicle;

    SelfTagPacketListener(Map<Integer, UUID> ownerByEntityId, Map<Integer, Set<Integer>> tagsByVehicle) {
        // HIGHEST runs after the other modifying listeners, so we see the final rider list.
        super(PacketListenerPriority.HIGHEST);
        this.ownerByEntityId = ownerByEntityId;
        this.tagsByVehicle = tagsByVehicle;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Server.SET_PASSENGERS) {
            keepTagsRiding(event);
        } else if (type == PacketType.Play.Server.SPAWN_ENTITY && !ownerByEntityId.isEmpty()) {
            WrapperPlayServerSpawnEntity spawn = new WrapperPlayServerSpawnEntity(event);
            UUID owner = ownerByEntityId.get(spawn.getEntityId());
            if (owner != null && owner.equals(event.getUser().getUUID())) {
                event.setCancelled(true);
            }
        }
    }

    private void keepTagsRiding(PacketSendEvent event) {
        if (tagsByVehicle.isEmpty()) {
            return;
        }
        WrapperPlayServerSetPassengers packet = new WrapperPlayServerSetPassengers(event);
        Set<Integer> tags = tagsByVehicle.get(packet.getEntityId());
        if (tags == null || tags.isEmpty()) {
            return;
        }
        int[] riders = packet.getPassengers();
        int[] merged = merge(riders, tags);
        if (merged != riders) {
            packet.setPassengers(merged);
            event.markForReEncode(true);
        }
    }

    /** Riders plus any tag id not already in the list. Same array back if nothing was missing. */
    static int[] merge(int[] riders, Set<Integer> tags) {
        int[] out = Arrays.copyOf(riders, riders.length + tags.size());
        int n = riders.length;
        for (int id : tags) {
            boolean present = false;
            for (int r : riders) {
                if (r == id) {
                    present = true;
                    break;
                }
            }
            if (!present) {
                out[n++] = id;
            }
        }
        return n == riders.length ? riders : Arrays.copyOf(out, n);
    }
}
