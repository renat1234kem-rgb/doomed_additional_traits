package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.client.ClientDoctor;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Сервер: открыть (или закрыть) панель здоровья пациента у доктора. */
public final class S2CDoctorViewPacket {
    private final boolean open;
    private final String name;

    public S2CDoctorViewPacket(boolean open, String name) {
        this.open = open;
        this.name = name == null ? "" : name;
    }

    public static void encode(S2CDoctorViewPacket p, FriendlyByteBuf buf) {
        buf.writeBoolean(p.open);
        buf.writeUtf(p.name);
    }

    public static S2CDoctorViewPacket decode(FriendlyByteBuf buf) {
        return new S2CDoctorViewPacket(buf.readBoolean(), buf.readUtf());
    }

    public static void handle(S2CDoctorViewPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientDoctor.handle(p.open, p.name)));
        ctx.get().setPacketHandled(true);
    }
}
