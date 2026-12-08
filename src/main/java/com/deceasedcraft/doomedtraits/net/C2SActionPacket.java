package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.server.DoctorView;
import com.deceasedcraft.doomedtraits.server.PettingManager;
import com.deceasedcraft.doomedtraits.server.SchizoManager;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Клиент -> сервер: короткое действие (без данных или с одним флагом). Один пакет вместо пяти одинаковых. */
public final class C2SActionPacket {
    public enum Action {
        /** Доктор закрыл панель пациента. */
        DOCTOR_END,
        /** ПКМ по воображаемому другу (погладить). */
        PET_FRIEND,
        /** ЛКМ по воздуху рядом с другом (отогнать). */
        HIT_FRIEND,
        /** Результат мини-игры поглаживания (flag = успех). */
        PET_RESULT,
        /** Результат события «оружие у виска» (flag = успел). */
        GUN_RESULT
    }

    private final Action action;
    private final boolean flag;

    public C2SActionPacket(Action action) {
        this(action, false);
    }

    public C2SActionPacket(Action action, boolean flag) {
        this.action = action;
        this.flag = flag;
    }

    public static void encode(C2SActionPacket p, FriendlyByteBuf buf) {
        buf.writeEnum(p.action);
        buf.writeBoolean(p.flag);
    }

    public static C2SActionPacket decode(FriendlyByteBuf buf) {
        return new C2SActionPacket(buf.readEnum(Action.class), buf.readBoolean());
    }

    public static void handle(C2SActionPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer sp = ctx.get().getSender();
            if (sp == null) {
                return;
            }
            switch (p.action) {
                case DOCTOR_END -> DoctorView.end(sp, false);
                case PET_FRIEND -> PettingManager.tryPet(sp);
                case HIT_FRIEND -> PettingManager.hitFriend(sp);
                case PET_RESULT -> PettingManager.result(sp, p.flag);
                case GUN_RESULT -> SchizoManager.gunResolved(sp, p.flag);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
