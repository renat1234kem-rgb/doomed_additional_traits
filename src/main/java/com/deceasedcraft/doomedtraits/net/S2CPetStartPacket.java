package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.client.PettingScreen;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Сервер: открыть мини-игру «погладить друга». */
public final class S2CPetStartPacket {
    public static void encode(S2CPetStartPacket p, FriendlyByteBuf buf) {
    }

    public static S2CPetStartPacket decode(FriendlyByteBuf buf) {
        return new S2CPetStartPacket();
    }

    public static void handle(S2CPetStartPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> PettingScreen::open));
        ctx.get().setPacketHandled(true);
    }
}
