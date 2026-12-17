package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.client.ClientCoop;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.mattlives.doomedmatu.body.BodyPart;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Сервер -> клиент: всё для совместного лечения (курсоры, занятые части тела, границы пересылки данных пациента). */
public final class S2CCoopPacket {
    public enum Kind {
        /** Курсор второго игрока на панели. */
        CURSOR,
        /** Второй игрок закрыл панель: убрать его курсор. */
        GONE,
        /** Какие части тела пациента сейчас лечат. */
        BUSY,
        /** Дальше идут данные пациента (доктору): не подменять ими свои. */
        PATIENT_BEGIN,
        PATIENT_END
    }

    public final Kind kind;
    public final UUID id;
    public final String name;
    public final float x;
    public final float y;
    public final Map<BodyPart, String> busy;
    /** PATIENT_BEGIN: id сущности пациента (по нему лежат его раны и визуальные данные). */
    public final int entityId;

    private S2CCoopPacket(Kind kind, UUID id, String name, float x, float y, Map<BodyPart, String> busy) {
        this(kind, id, name, x, y, busy, -1);
    }

    private S2CCoopPacket(Kind kind, UUID id, String name, float x, float y, Map<BodyPart, String> busy, int entityId) {
        this.entityId = entityId;
        this.kind = kind;
        this.id = id;
        this.name = name;
        this.x = x;
        this.y = y;
        this.busy = busy;
    }

    public static S2CCoopPacket cursor(UUID id, String name, float x, float y) {
        return new S2CCoopPacket(Kind.CURSOR, id, name, x, y, Map.of());
    }

    public static S2CCoopPacket gone(UUID id) {
        return new S2CCoopPacket(Kind.GONE, id, "", 0.0F, 0.0F, Map.of());
    }

    public static S2CCoopPacket busy(Map<BodyPart, String> busy) {
        return new S2CCoopPacket(Kind.BUSY, new UUID(0L, 0L), "", 0.0F, 0.0F, busy);
    }

    public static S2CCoopPacket patientBegin(int entityId) {
        return new S2CCoopPacket(Kind.PATIENT_BEGIN, new UUID(0L, 0L), "", 0.0F, 0.0F, Map.of(), entityId);
    }

    public static S2CCoopPacket marker(Kind kind) {
        return new S2CCoopPacket(kind, new UUID(0L, 0L), "", 0.0F, 0.0F, Map.of());
    }

    public static void encode(S2CCoopPacket p, FriendlyByteBuf buf) {
        buf.writeEnum(p.kind);
        switch (p.kind) {
            case CURSOR -> {
                buf.writeUUID(p.id);
                buf.writeUtf(p.name);
                buf.writeFloat(p.x);
                buf.writeFloat(p.y);
            }
            case GONE -> buf.writeUUID(p.id);
            case BUSY -> {
                buf.writeVarInt(p.busy.size());
                p.busy.forEach((part, who) -> {
                    buf.writeVarInt(part.ordinal());
                    buf.writeUtf(who);
                });
            }
            case PATIENT_BEGIN -> buf.writeVarInt(p.entityId);
            default -> {
            }
        }
    }

    public static S2CCoopPacket decode(FriendlyByteBuf buf) {
        Kind kind = buf.readEnum(Kind.class);
        switch (kind) {
            case CURSOR -> {
                return cursor(buf.readUUID(), buf.readUtf(), buf.readFloat(), buf.readFloat());
            }
            case GONE -> {
                return gone(buf.readUUID());
            }
            case BUSY -> {
                Map<BodyPart, String> m = new EnumMap<>(BodyPart.class);
                BodyPart[] parts = BodyPart.values();
                for (int i = 0, n = buf.readVarInt(); i < n; i++) {
                    int ord = buf.readVarInt();
                    String who = buf.readUtf();
                    if (ord >= 0 && ord < parts.length) {
                        m.put(parts[ord], who);
                    }
                }
                return busy(m);
            }
            case PATIENT_BEGIN -> {
                return patientBegin(buf.readVarInt());
            }
            default -> {
                return marker(kind);
            }
        }
    }

    public static void handle(S2CCoopPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientCoop.handle(p)));
        ctx.get().setPacketHandled(true);
    }
}
