package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNet {
    /** Версию надо менять при любом изменении набора или формата пакетов. */
    private static final String VERSION = "3";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(DoomedTraitsAdditions.MOD_ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals
    );
    private static boolean registered;

    private ModNet() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        int id = 0;
        CHANNEL.registerMessage(id++, C2SDraftPacket.class, C2SDraftPacket::encode, C2SDraftPacket::decode, C2SDraftPacket::handle);
        CHANNEL.registerMessage(id++, S2CFxPacket.class, S2CFxPacket::encode, S2CFxPacket::decode, S2CFxPacket::handle);
        CHANNEL.registerMessage(id++, S2CMask2Packet.class, S2CMask2Packet::encode, S2CMask2Packet::decode, S2CMask2Packet::handle);
        CHANNEL.registerMessage(id++, S2CDoctorViewPacket.class, S2CDoctorViewPacket::encode, S2CDoctorViewPacket::decode, S2CDoctorViewPacket::handle);
        CHANNEL.registerMessage(id++, S2CCoopPacket.class, S2CCoopPacket::encode, S2CCoopPacket::decode, S2CCoopPacket::handle);
        CHANNEL.registerMessage(id++, C2SActionPacket.class, C2SActionPacket::encode, C2SActionPacket::decode, C2SActionPacket::handle);
        CHANNEL.registerMessage(id++, S2CPetStartPacket.class, S2CPetStartPacket::encode, S2CPetStartPacket::decode, S2CPetStartPacket::handle);
    }
}
