package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.client.ClientTraits;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Сервер сообщает клиенту набор наших черт (нужен для эффектов, которые рисует клиент). */
public final class S2CMask2Packet {
    private final int mask2;

    public S2CMask2Packet(int mask2) {
        this.mask2 = mask2;
    }

    public static void encode(S2CMask2Packet p, FriendlyByteBuf buf) {
        buf.writeInt(p.mask2);
    }

    public static S2CMask2Packet decode(FriendlyByteBuf buf) {
        return new S2CMask2Packet(buf.readInt());
    }

    public static void handle(S2CMask2Packet p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientTraits.set(p.mask2)));
        ctx.get().setPacketHandled(true);
    }
}
