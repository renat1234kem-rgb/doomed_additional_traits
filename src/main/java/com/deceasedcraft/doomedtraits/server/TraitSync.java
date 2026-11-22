package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.net.ModNet;
import com.deceasedcraft.doomedtraits.net.S2CMask2Packet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/** Раз в секунду проверяет, изменился ли набор ДЕЙСТВУЮЩИХ наших черт, и присылает его клиенту. */
public final class TraitSync {
    private static final Map<UUID, Integer> SENT = new ConcurrentHashMap<>();

    private TraitSync() {
    }

    public static void tick(ServerPlayer sp, DoomedData d) {
        int mask2 = 0;
        for (com.deceasedcraft.doomedtraits.AddTrait t : com.deceasedcraft.doomedtraits.AddTrait.values()) {
            if (AddTraits.active(d, t)) {
                mask2 |= t.bit();
            }
        }
        Integer last = SENT.get(sp.getUUID());
        if (last == null || last != mask2 || sp.tickCount % 600 == 0) {
            SENT.put(sp.getUUID(), mask2);
            ModNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new S2CMask2Packet(mask2));
        }
    }

    public static void forget(UUID id) {
        SENT.remove(id);
    }
}
