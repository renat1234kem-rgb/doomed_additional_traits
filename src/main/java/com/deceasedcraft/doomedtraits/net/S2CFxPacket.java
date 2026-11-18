package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.client.HallucinationClient;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Сервер -> клиент: визуальный эффект галлюцинации. */
public final class S2CFxPacket {
    public static final int INVERT = 0;
    public static final int IMAGE = 1;
    public static final int RED_FLASH = 2;
    public static final int VIGNETTE = 3;
    public static final int SHAKE = 4;
    public static final int HEAD_SNAP = 5;
    public static final int FAKE_VITALS = 6;
    public static final int GUN = 7;
    public static final int BLACKOUT = 8;

    private final int type;
    private final int duration;
    private final int arg;

    public S2CFxPacket(int type, int duration, int arg) {
        this.type = type;
        this.duration = duration;
        this.arg = arg;
    }

    public static void encode(S2CFxPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.type);
        buf.writeVarInt(p.duration);
        buf.writeInt(p.arg);
    }

    public static S2CFxPacket decode(FriendlyByteBuf buf) {
        return new S2CFxPacket(buf.readVarInt(), buf.readVarInt(), buf.readInt());
    }

    public static void handle(S2CFxPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HallucinationClient.handle(p.type, p.duration, p.arg)));
        ctx.get().setPacketHandled(true);
    }
}
