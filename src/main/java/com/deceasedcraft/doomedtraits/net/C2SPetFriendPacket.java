package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.server.PettingManager;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Клиент: ПКМ в воздух пустой рукой - вдруг рядом друг, которого можно погладить. */
public final class C2SPetFriendPacket {
    public static void encode(C2SPetFriendPacket p, FriendlyByteBuf buf) {
    }

    public static C2SPetFriendPacket decode(FriendlyByteBuf buf) {
        return new C2SPetFriendPacket();
    }

    public static void handle(C2SPetFriendPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            if (ctx.get().getSender() != null) {
                PettingManager.tryPet(ctx.get().getSender());
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
