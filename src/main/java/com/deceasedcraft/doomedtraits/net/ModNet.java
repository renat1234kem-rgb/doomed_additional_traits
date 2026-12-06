package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNet {
    private static final String VERSION = "1";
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
        CHANNEL.registerMessage(id++, C2SDoctorEndPacket.class, C2SDoctorEndPacket::encode, C2SDoctorEndPacket::decode, C2SDoctorEndPacket::handle);
        CHANNEL.registerMessage(id++, C2SPetFriendPacket.class, C2SPetFriendPacket::encode, C2SPetFriendPacket::decode, C2SPetFriendPacket::handle);
        CHANNEL.registerMessage(id++, S2CPetStartPacket.class, S2CPetStartPacket::encode, S2CPetStartPacket::decode, S2CPetStartPacket::handle);
        CHANNEL.registerMessage(id++, C2SPetResultPacket.class, C2SPetResultPacket::encode, C2SPetResultPacket::decode, C2SPetResultPacket::handle);
        CHANNEL.registerMessage(id++, C2SHitFriendPacket.class, C2SHitFriendPacket::encode, C2SHitFriendPacket::decode, C2SHitFriendPacket::handle);
        CHANNEL.registerMessage(id++, C2SGunResultPacket.class, C2SGunResultPacket::encode, C2SGunResultPacket::decode, C2SGunResultPacket::handle);
    }
}
