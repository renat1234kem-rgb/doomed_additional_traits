package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.server.DoctorView;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Клиент: доктор закрыл панель пациента. */
public final class C2SDoctorEndPacket {
    public static void encode(C2SDoctorEndPacket p, FriendlyByteBuf buf) {
    }

    public static C2SDoctorEndPacket decode(FriendlyByteBuf buf) {
        return new C2SDoctorEndPacket();
    }

    public static void handle(C2SDoctorEndPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            if (ctx.get().getSender() != null) {
                DoctorView.end(ctx.get().getSender(), false);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
