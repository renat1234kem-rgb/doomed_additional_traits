package com.deceasedcraft.doomedtraits.net;

import com.deceasedcraft.doomedtraits.server.CoopPanels;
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
        GUN_RESULT,
        /** Игрок открыл / закрыл панель здоровья. */
        PANEL_OPEN,
        PANEL_CLOSE,
        /** Положение курсора на открытой панели (a, b: координаты холста панели). */
        CURSOR,
        /** Доктор: открыть экстренное снаряжение пациента. */
        EQUIPMENT,
        /** Доктор: начать СЛР пациенту. */
        CPR,
        /** Доктор: дать пациенту без сознания предмет из руки (таблетку, еду, питьё). */
        FEED
    }

    private final Action action;
    private final boolean flag;
    private final float a;
    private final float b;

    public C2SActionPacket(Action action) {
        this(action, false, 0.0F, 0.0F);
    }

    public C2SActionPacket(Action action, boolean flag) {
        this(action, flag, 0.0F, 0.0F);
    }

    public C2SActionPacket(Action action, float a, float b) {
        this(action, false, a, b);
    }

    private C2SActionPacket(Action action, boolean flag, float a, float b) {
        this.action = action;
        this.flag = flag;
        this.a = a;
        this.b = b;
    }

    public static void encode(C2SActionPacket p, FriendlyByteBuf buf) {
        buf.writeEnum(p.action);
        buf.writeBoolean(p.flag);
        buf.writeFloat(p.a);
        buf.writeFloat(p.b);
    }

    public static C2SActionPacket decode(FriendlyByteBuf buf) {
        return new C2SActionPacket(buf.readEnum(Action.class), buf.readBoolean(), buf.readFloat(), buf.readFloat());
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
                case PANEL_OPEN -> CoopPanels.setOpen(sp, true);
                case PANEL_CLOSE -> CoopPanels.setOpen(sp, false);
                case CURSOR -> CoopPanels.cursor(sp, p.a, p.b);
                case EQUIPMENT -> DoctorView.openEquipment(sp);
                case CPR -> DoctorView.startCpr(sp);
                case FEED -> DoctorView.feed(sp);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
