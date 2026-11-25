package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.server.PettingManager;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Клиент: результат мини-игры поглаживания. */
public final class C2SPetResultPacket {
    private final boolean success;

    public C2SPetResultPacket(boolean success) {
        this.success = success;
    }

    public static void encode(C2SPetResultPacket p, FriendlyByteBuf buf) {
        buf.writeBoolean(p.success);
    }

    public static C2SPetResultPacket decode(FriendlyByteBuf buf) {
        return new C2SPetResultPacket(buf.readBoolean());
    }

    public static void handle(C2SPetResultPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            if (ctx.get().getSender() != null) {
                PettingManager.result(ctx.get().getSender(), p.success);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
