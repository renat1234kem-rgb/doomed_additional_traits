package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import java.lang.reflect.Method;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.CoopMedical;
import net.mattlives.doomedmatu.body.CoopTreatmentType;
import net.mattlives.doomedmatu.body.DrugType;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.minecraft.server.level.ServerPlayer;

/** Закрытые методы Doomed (private / package-private в CoopMedical): вызываем через рефлексию. */
public final class DoomedBridge {
    private DoomedBridge() {
    }

    private static boolean invoke(String name, Class<?>[] types, Object... args) {
        try {
            Method m = CoopMedical.class.getDeclaredMethod(name, types);
            m.setAccessible(true);
            m.invoke(null, args);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            DoomedTraitsAdditions.LOGGER.warn("Doomed: не удалось вызвать CoopMedical.{}", name, e);
            return false;
        }
    }

    public static boolean openMinigame(ServerPlayer healer, ServerPlayer patient, DoomedData pd, CoopTreatmentType type, BodyPart limb, DrugType drug) {
        return invoke("openMinigame",
            new Class<?>[] {ServerPlayer.class, ServerPlayer.class, DoomedData.class, CoopTreatmentType.class, BodyPart.class, DrugType.class},
            healer, patient, pd, type, limb, drug);
    }

    public static boolean openEquipment(ServerPlayer healer, ServerPlayer patient, boolean implied) {
        return invoke("openAuthorizedPatientEquipment", new Class<?>[] {ServerPlayer.class, ServerPlayer.class, boolean.class}, healer, patient, implied);
    }

    public static boolean openInjection(ServerPlayer healer, ServerPlayer patient, BodyPart part, DrugType drug, boolean mixed) {
        if (mixed) {
            return invoke("openAuthorizedMixedInjection", new Class<?>[] {ServerPlayer.class, ServerPlayer.class, BodyPart.class}, healer, patient, part);
        }
        return invoke("openAuthorizedInjection",
            new Class<?>[] {ServerPlayer.class, ServerPlayer.class, BodyPart.class, DrugType.class, boolean.class}, healer, patient, part, drug, false);
    }
}
