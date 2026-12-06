package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.server.PettingManager;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Клиент: ЛКМ в воздух - вдруг игрок бьёт друга. */
public final class C2SHitFriendPacket {
    public static void encode(C2SHitFriendPacket p, FriendlyByteBuf buf) {
    }

    public static C2SHitFriendPacket decode(FriendlyByteBuf buf) {
        return new C2SHitFriendPacket();
    }

    public static void handle(C2SHitFriendPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            if (ctx.get().getSender() != null) {
                PettingManager.hitFriend(ctx.get().getSender());
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
