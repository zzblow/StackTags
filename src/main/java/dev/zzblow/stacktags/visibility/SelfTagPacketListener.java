package dev.zzblow.stacktags.visibility;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;

import java.util.Map;
import java.util.UUID;

/**
 * Cancels SPAWN_ENTITY for a tag entity when the receiver is the tag's owner. Later packets for that
 * entity (metadata, passengers) are ignored by the client because it never knew the entity.
 */
final class SelfTagPacketListener extends PacketListenerAbstract {

    private final Map<Integer, UUID> ownerByEntityId;

    SelfTagPacketListener(Map<Integer, UUID> ownerByEntityId) {
        super(PacketListenerPriority.NORMAL);
        this.ownerByEntityId = ownerByEntityId;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.SPAWN_ENTITY || ownerByEntityId.isEmpty()) {
            return;
        }
        WrapperPlayServerSpawnEntity spawn = new WrapperPlayServerSpawnEntity(event);
        UUID owner = ownerByEntityId.get(spawn.getEntityId());
        if (owner != null && owner.equals(event.getUser().getUUID())) {
            event.setCancelled(true);
        }
    }
}
