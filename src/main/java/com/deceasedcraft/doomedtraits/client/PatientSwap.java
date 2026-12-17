package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.mattlives.doomedmatu.client.ClientDoomedData;
import net.mattlives.doomedmatu.client.ClientProstheticStore;
import net.mattlives.doomedmatu.client.ClientWoundStore;
import net.minecraft.client.Minecraft;

/**
 * Данные пациента на клиенте доктора. ClientDoomedData у Doomed хранится в статических полях, поэтому «вторую копию»
 * мы держим как снимок этих полей и подставляем только на время отрисовки и кликов по панели (enter / exit).
 * Всё остальное (дрожь руки, затемнение, пульс, звуки) видит данные самого доктора.
 */
public final class PatientSwap {
    private static final Field[] FIELDS = fields();
    private static boolean broken;
    /** Последние данные пациента. */
    private static Object[] patient;
    /** Свои данные, пока в панели подставлены данные пациента. */
    private static Object[] own;
    private static int depth;
    /** Идёт приём данных пациента: ClientDoomedData временно содержит их, свои лежат в incomingOwn. */
    private static Object[] incomingOwn;

    /** Хранилища Doomed, где данные лежат по id сущности: раны, ампутации, визуал тела. Панель читает их по id самого игрока. */
    private static final List<Map<Integer, Object>> STORES = stores();
    private static int patientEntityId = Integer.MIN_VALUE;
    private static Object[] ownEntries;
    private static int swappedId;

    private PatientSwap() {
    }

    @SuppressWarnings("unchecked")
    private static List<Map<Integer, Object>> stores() {
        List<Map<Integer, Object>> list = new ArrayList<>();
        try {
            for (Class<?> c : new Class<?>[] {ClientWoundStore.class, ClientProstheticStore.class}) {
                for (Field f : c.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers()) && Map.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        list.add((Map<Integer, Object>) f.get(null));
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
        return list;
    }

    private static void swapStoresIn() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || patientEntityId == Integer.MIN_VALUE || patientEntityId == mc.player.getId()) {
            ownEntries = null;
            return;
        }
        swappedId = mc.player.getId();
        ownEntries = new Object[STORES.size()];
        for (int i = 0; i < STORES.size(); i++) {
            Map<Integer, Object> m = STORES.get(i);
            ownEntries[i] = m.get(swappedId);
            Object p = m.get(patientEntityId);
            if (p != null) {
                m.put(swappedId, p);
            } else {
                m.remove(swappedId);
            }
        }
    }

    private static void swapStoresOut() {
        if (ownEntries == null) {
            return;
        }
        for (int i = 0; i < STORES.size(); i++) {
            if (ownEntries[i] != null) {
                STORES.get(i).put(swappedId, ownEntries[i]);
            } else {
                STORES.get(i).remove(swappedId);
            }
        }
        ownEntries = null;
    }

    /** Сейчас панели подставлены данные пациента (глобальные эффекты в это время обновлять нельзя). */
    public static boolean isActive() {
        return depth > 0;
    }

    private static Field[] fields() {
        List<Field> list = new ArrayList<>();
        for (Field f : ClientDoomedData.class.getDeclaredFields()) {
            int m = f.getModifiers();
            // Обычные поля и финальные массивы (данные по частям тела Doomed обновляет «на месте»)
            if (Modifier.isStatic(m) && (!Modifier.isFinal(m) || f.getType().isArray())) {
                f.setAccessible(true);
                list.add(f);
            }
        }
        return list.toArray(new Field[0]);
    }

    private static Object copy(Object v) {
        if (v != null && v.getClass().isArray()) {
            int n = Array.getLength(v);
            Object c = Array.newInstance(v.getClass().getComponentType(), n);
            System.arraycopy(v, 0, c, 0, n);
            return c;
        }
        return v;
    }

    private static Object[] capture() {
        Object[] out = new Object[FIELDS.length];
        try {
            for (int i = 0; i < FIELDS.length; i++) {
                out[i] = copy(FIELDS[i].get(null));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
        return out;
    }

    private static void restore(Object[] state) {
        try {
            for (int i = 0; i < FIELDS.length; i++) {
                Field f = FIELDS[i];
                if (Modifier.isFinal(f.getModifiers())) {
                    // ссылку подменить нельзя: переписываем содержимое массива
                    Object live = f.get(null);
                    System.arraycopy(state[i], 0, live, 0, Array.getLength(live));
                } else {
                    f.set(null, copy(state[i]));
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    private static void fail(Exception e) {
        if (!broken) {
            broken = true;
            DoomedTraitsAdditions.LOGGER.error("PatientSwap: не удалось переключить данные пациента, панель доктора покажет ваши данные", e);
        }
    }

    // ---------- приём данных пациента от сервера (между маркерами) ----------

    public static void beginIncoming(int entityId) {
        patientEntityId = entityId;
        if (!broken && incomingOwn == null) {
            incomingOwn = capture();
        }
    }

    public static void endIncoming() {
        if (incomingOwn == null) {
            return;
        }
        patient = capture();
        restore(incomingOwn);
        incomingOwn = null;
    }

    // ---------- подстановка на время работы панели ----------

    /** Дальше (до exit) панель видит данные пациента. Вложенные вызовы допустимы. */
    public static void enter() {
        if (broken || patient == null || !ClientDoctor.isViewing()) {
            return;
        }
        if (depth++ == 0) {
            own = capture();
            restore(patient);
            swapStoresIn();
        }
    }

    public static void exit() {
        if (depth > 0 && --depth == 0) {
            restore(own);
            own = null;
            swapStoresOut();
        }
    }

    /** Страховка на случай исключения внутри панели: к началу тика свои данные должны быть на месте. */
    public static void ensureExited() {
        if (depth > 0) {
            depth = 0;
            if (own != null) {
                restore(own);
                own = null;
            }
            swapStoresOut();
        }
    }

    public static void clear() {
        ensureExited();
        if (incomingOwn != null) {
            restore(incomingOwn);
            incomingOwn = null;
        }
        patient = null;
        patientEntityId = Integer.MIN_VALUE;
    }
}
