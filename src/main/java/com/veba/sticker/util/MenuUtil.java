package com.veba.sticker.util;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

public final class MenuUtil {

    private static final Method CREATE_INVENTORY_COMPONENT_METHOD;

    static {
        Method method = null;
        try {
            method = Bukkit.class.getMethod("createInventory", InventoryHolder.class, int.class, Component.class);
        } catch (Throwable ignored) {
            method = null;
        }
        CREATE_INVENTORY_COMPONENT_METHOD = method;
    }

    private MenuUtil() {}

    /**
     * Universal Inventory Creator:
     * - Uses Paper Component title API natively on Paper / Purpur / Folia.
     * - Safely falls back to Bukkit legacy String title API on pure Spigot / CraftBukkit,
     *   preventing NoSuchMethodError across all MC versions (1.12.x - 1.21.x+).
     */
    @NotNull
    public static Inventory createInventory(@Nullable InventoryHolder owner, int size, @NotNull Component title) {
        if (CREATE_INVENTORY_COMPONENT_METHOD != null) {
            try {
                return (Inventory) CREATE_INVENTORY_COMPONENT_METHOD.invoke(null, owner, size, title);
            } catch (Throwable ignored) {}
        }
        
        // Fallback for pure Spigot / legacy CraftBukkit
        String plain = ColorUtil.toPlainText(title);
        if (plain.length() > 32) {
            plain = plain.substring(0, 32); // Max 32 chars on legacy Bukkit inventory titles
        }
        return Bukkit.createInventory(owner, size, plain);
    }
}
