package com.veba.sticker.util;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * Version-safe PersistentDataContainer accessor (MC 1.14+).
 * Completely reflective to prevent NoClassDefFoundError on MC 1.12 - 1.13 servers
 * where org.bukkit.persistence.* does not exist in the classpath.
 */
public final class PdcUtil {

    private static final Method GET_PDC_METHOD;
    private static final Method PDC_SET_METHOD;
    private static final Method PDC_HAS_METHOD;
    private static final Object BYTE_DATA_TYPE;

    static {
        Method getPdc = null;
        Method pdcSet = null;
        Method pdcHas = null;
        Object byteType = null;

        try {
            getPdc = ItemMeta.class.getMethod("getPersistentDataContainer");
            Class<?> pdcClass = Class.forName("org.bukkit.persistence.PersistentDataContainer");
            Class<?> pdtClass = Class.forName("org.bukkit.persistence.PersistentDataType");
            byteType = pdtClass.getField("BYTE").get(null);
            pdcSet = pdcClass.getMethod("set", NamespacedKey.class, pdtClass, Object.class);
            pdcHas = pdcClass.getMethod("has", NamespacedKey.class, pdtClass);
        } catch (Throwable ignored) {
            // Pre-1.14 environment
        }

        GET_PDC_METHOD = getPdc;
        PDC_SET_METHOD = pdcSet;
        PDC_HAS_METHOD = pdcHas;
        BYTE_DATA_TYPE = byteType;
    }

    private PdcUtil() {}

    public static void setByte(@Nullable ItemMeta meta, @Nullable NamespacedKey key, byte value) {
        if (meta == null || key == null || GET_PDC_METHOD == null || PDC_SET_METHOD == null || BYTE_DATA_TYPE == null) {
            return;
        }
        try {
            Object pdc = GET_PDC_METHOD.invoke(meta);
            if (pdc != null) {
                PDC_SET_METHOD.invoke(pdc, key, BYTE_DATA_TYPE, value);
            }
        } catch (Throwable ignored) {}
    }

    public static boolean hasByte(@Nullable ItemMeta meta, @Nullable NamespacedKey key) {
        if (meta == null || key == null || GET_PDC_METHOD == null || PDC_HAS_METHOD == null || BYTE_DATA_TYPE == null) {
            return false;
        }
        try {
            Object pdc = GET_PDC_METHOD.invoke(meta);
            if (pdc != null) {
                Object res = PDC_HAS_METHOD.invoke(pdc, key, BYTE_DATA_TYPE);
                return Boolean.TRUE.equals(res);
            }
        } catch (Throwable ignored) {}
        return false;
    }
}
