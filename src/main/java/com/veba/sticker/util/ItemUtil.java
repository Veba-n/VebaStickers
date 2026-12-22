package com.veba.sticker.util;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Universal Item & Material Compatibility Suite (MC 1.12.x - 1.21.x+).
 *
 * Provides safe item creation, material resolution (handling 1.13 Flattening,
 * 1.12 durability/data values), custom model data (1.14+), and reflective
 * Adventure/Spigot ItemMeta title/lore handling without NoSuchMethodError.
 */
public final class ItemUtil {

    private static final Method ITEM_META_DISPLAY_NAME_METHOD;
    private static final Method ITEM_META_LORE_METHOD;
    private static final Method ITEM_META_SET_CMD_METHOD;

    private static final Map<String, ItemStack> CACHED_PANES = new ConcurrentHashMap<>();
    private static final Map<String, ItemStack> CACHED_DYES = new ConcurrentHashMap<>();
    private static final Map<String, ItemStack> CACHED_ITEMS = new ConcurrentHashMap<>();
    private static final Map<String, ItemStack> CACHED_HEADS = new ConcurrentHashMap<>();

    public static void clearCaches() {
        CACHED_PANES.clear();
        CACHED_DYES.clear();
        CACHED_ITEMS.clear();
        CACHED_HEADS.clear();
    }

    static {
        Method dName = null;
        Method lore = null;
        Method cmd = null;
        try {
            dName = ItemMeta.class.getMethod("displayName", Component.class);
        } catch (Throwable ignored) {}
        try {
            lore = ItemMeta.class.getMethod("lore", List.class);
        } catch (Throwable ignored) {}
        try {
            cmd = ItemMeta.class.getMethod("setCustomModelData", Integer.class);
        } catch (Throwable ignored) {}

        ITEM_META_DISPLAY_NAME_METHOD = dName;
        ITEM_META_LORE_METHOD = lore;
        ITEM_META_SET_CMD_METHOD = cmd;
    }

    private ItemUtil() {}

    /**
     * Resolves a Material safely across versions without triggering NoSuchFieldError.
     */
    @NotNull
    public static Material resolveMaterial(@NotNull String... names) {
        for (String name : names) {
            if (name == null || name.isEmpty()) continue;
            try {
                Material m = Material.matchMaterial(name);
                if (m != null) return m;
            } catch (Throwable ignored) {}
            try {
                Material m = Material.valueOf(name);
                if (m != null) return m;
            } catch (Throwable ignored) {}
        }
        return Material.PAPER;
    }

    public static boolean isAir(@Nullable ItemStack item) {
        if (item == null) return true;
        return isAir(item.getType());
    }

    public static boolean isAir(@Nullable Material material) {
        if (material == null) return true;
        if (material == Material.AIR) return true;
        String name = material.name();
        return name.endsWith("_AIR");
    }

    /**
     * Sets display name safely on ItemMeta (Paper Adventure Component vs Spigot Legacy).
     */
    public static void setDisplayName(@NotNull ItemMeta meta, @Nullable String name) {
        if (name == null) return;
        if (ITEM_META_DISPLAY_NAME_METHOD != null) {
            try {
                Component comp = ColorUtil.parseGuiText(name);
                ITEM_META_DISPLAY_NAME_METHOD.invoke(meta, comp);
                return;
            } catch (Throwable ignored) {}
        }
        meta.setDisplayName(ColorUtil.toLegacy(name));
    }

    public static void setDisplayName(@NotNull ItemMeta meta, @Nullable Component name) {
        if (name == null) return;
        if (ITEM_META_DISPLAY_NAME_METHOD != null) {
            try {
                ITEM_META_DISPLAY_NAME_METHOD.invoke(meta, name);
                return;
            } catch (Throwable ignored) {}
        }
        meta.setDisplayName(ColorUtil.toLegacy(name));
    }

    /**
     * Sets lore safely on ItemMeta (Paper Adventure Component List vs Spigot Legacy List).
     */
    public static void setLore(@NotNull ItemMeta meta, @Nullable List<String> lore) {
        if (lore == null || lore.isEmpty()) return;

        if (ITEM_META_LORE_METHOD != null) {
            try {
                List<Component> compList = new ArrayList<>(lore.size());
                for (String l : lore) {
                    compList.add(ColorUtil.parseGuiText(l));
                }
                ITEM_META_LORE_METHOD.invoke(meta, compList);
                return;
            } catch (Throwable ignored) {}
        }

        List<String> legacyList = new ArrayList<>(lore.size());
        for (String l : lore) {
            legacyList.add(ColorUtil.toLegacy(l));
        }
        meta.setLore(legacyList);
    }

    /**
     * Sets CustomModelData safely on ItemMeta for MC 1.14+.
     * Gracefully ignored on MC 1.12 - 1.13 without throwing NoSuchMethodError.
     */
    public static void setCustomModelData(@NotNull ItemMeta meta, int cmd) {
        if (cmd <= 0) return;
        if (!ServerVersion.supportsCustomModelData()) return;

        if (ITEM_META_SET_CMD_METHOD != null) {
            try {
                ITEM_META_SET_CMD_METHOD.invoke(meta, cmd);
            } catch (Throwable ignored) {}
        }
    }

    /**
     * Universal GUI Item Builder.
     */
    @NotNull
    public static ItemStack createItem(@Nullable Material material, @Nullable String name,
                                       @Nullable List<String> lore, boolean glowing, int customModelData) {
        ItemStack item = new ItemStack(material != null ? material : Material.PAPER);
        try {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                if (name != null) {
                    setDisplayName(meta, name);
                }
                if (lore != null && !lore.isEmpty()) {
                    setLore(meta, lore);
                }
                if (customModelData > 0) {
                    setCustomModelData(meta, customModelData);
                }
                if (glowing) {
                    try {
                        meta.addEnchant(Enchantment.LURE, 1, true);
                        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                    } catch (Throwable ignored) {}
                }
                try {
                    meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
                } catch (Throwable ignored) {}
                item.setItemMeta(meta);
            }
        } catch (Throwable ignored) {}
        return item;
    }

    @NotNull
    public static ItemStack createItem(@Nullable Material material, @Nullable String name, @Nullable List<String> lore) {
        return createItem(material, name, lore, false, 0);
    }

    @NotNull
    public static ItemStack createItem(@Nullable Material material, @Nullable String name) {
        return createItem(material, name, null, false, 0);
    }

    @NotNull
    public static ItemStack createCachedItem(@Nullable Material material, @Nullable String name,
                                             @Nullable List<String> lore, boolean glowing, int customModelData) {
        String key = (material != null ? material.name() : "PAPER") + "::" +
                (name != null ? name : "") + "::" +
                (lore != null ? String.join("||", lore) : "") + "::" +
                glowing + "::" + customModelData;
        ItemStack cached = CACHED_ITEMS.get(key);
        if (cached != null) {
            return cached.clone();
        }
        ItemStack item = createItem(material, name, lore, glowing, customModelData);
        CACHED_ITEMS.put(key, item.clone());
        return item;
    }

    @NotNull
    public static ItemStack createCachedItem(@Nullable Material material, @Nullable String name, @Nullable List<String> lore) {
        return createCachedItem(material, name, lore, false, 0);
    }

    @NotNull
    public static ItemStack createCachedItem(@Nullable Material material, @Nullable String name) {
        return createCachedItem(material, name, null, false, 0);
    }

    /**
     * Universal Colored Glass Pane creator (handles modern 1.13+ vs 1.12 legacy durability).
     */
    @NotNull
    public static ItemStack createPane(@NotNull String colorName, @Nullable String displayName) {
        String norm = colorName.toUpperCase(Locale.ROOT);
        String key = norm + ":" + (displayName != null ? displayName : "");
        ItemStack cached = CACHED_PANES.get(key);
        if (cached != null) {
            return cached.clone();
        }

        short data = getPaneDurability(norm);

        Material paneMat;
        if (ServerVersion.supportsModernMaterials()) {
            paneMat = resolveMaterial(norm + "_STAINED_GLASS_PANE", "STAINED_GLASS_PANE");
        } else {
            paneMat = resolveMaterial("STAINED_GLASS_PANE", norm + "_STAINED_GLASS_PANE");
        }

        ItemStack item;
        if (!ServerVersion.supportsModernMaterials() || paneMat.name().equals("STAINED_GLASS_PANE")) {
            item = new ItemStack(paneMat, 1, data);
        } else {
            item = new ItemStack(paneMat, 1);
        }

        if (displayName != null) {
            try {
                ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    setDisplayName(meta, displayName);
                    item.setItemMeta(meta);
                }
            } catch (Throwable ignored) {}
        }
        CACHED_PANES.put(key, item.clone());
        return item;
    }

    /**
     * Universal Colored Dye creator (handles modern 1.13+ vs 1.12 legacy INK_SACK durability).
     */
    @NotNull
    public static ItemStack createDye(@NotNull String colorName, @Nullable String displayName, @Nullable List<String> lore) {
        String norm = colorName.toUpperCase(Locale.ROOT);
        String key = norm + ":" + (displayName != null ? displayName : "") + ":" + (lore != null ? String.join("|", lore) : "");
        ItemStack cached = CACHED_DYES.get(key);
        if (cached != null) {
            return cached.clone();
        }

        short data = getDyeDurability(norm);

        Material dyeMat;
        if (ServerVersion.supportsModernMaterials()) {
            dyeMat = resolveMaterial(norm + "_DYE", "INK_SACK");
        } else {
            dyeMat = resolveMaterial("INK_SACK", norm + "_DYE");
        }

        ItemStack item;
        if (!ServerVersion.supportsModernMaterials() || dyeMat.name().equals("INK_SACK")) {
            item = new ItemStack(dyeMat, 1, data);
        } else {
            item = new ItemStack(dyeMat, 1);
        }

        try {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                if (displayName != null) setDisplayName(meta, displayName);
                if (lore != null) setLore(meta, lore);
                item.setItemMeta(meta);
            }
        } catch (Throwable ignored) {}
        CACHED_DYES.put(key, item.clone());
        return item;
    }

    /**
     * Universal Player Head item creator (PLAYER_HEAD on 1.13+, SKULL_ITEM with data 3 on 1.12).
     */
    @NotNull
    public static ItemStack createPlayerHead(@Nullable String displayName, @Nullable List<String> lore) {
        String key = (displayName != null ? displayName : "") + "::" + (lore != null ? String.join("||", lore) : "");
        ItemStack cached = CACHED_HEADS.get(key);
        if (cached != null) {
            return cached.clone();
        }

        Material headMat = ServerVersion.supportsModernMaterials() ?
                resolveMaterial("PLAYER_HEAD", "SKULL_ITEM") :
                resolveMaterial("SKULL_ITEM", "PLAYER_HEAD");

        ItemStack item;
        if (!ServerVersion.supportsModernMaterials() || headMat.name().equals("SKULL_ITEM")) {
            item = new ItemStack(headMat, 1, (short) 3);
        } else {
            item = new ItemStack(headMat, 1);
        }

        try {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                if (displayName != null) setDisplayName(meta, displayName);
                if (lore != null) setLore(meta, lore);
                item.setItemMeta(meta);
            }
        } catch (Throwable ignored) {}
        CACHED_HEADS.put(key, item.clone());
        return item;
    }

    @NotNull
    public static Material getClockMaterial() {
        return ServerVersion.supportsModernMaterials() ?
                resolveMaterial("CLOCK", "WATCH") :
                resolveMaterial("WATCH", "CLOCK");
    }

    @NotNull
    public static Material getCraftingTableMaterial() {
        return ServerVersion.supportsModernMaterials() ?
                resolveMaterial("CRAFTING_TABLE", "WORKBENCH") :
                resolveMaterial("WORKBENCH", "CRAFTING_TABLE");
    }

    @NotNull
    public static Material getSignMaterial() {
        return ServerVersion.supportsModernMaterials() ?
                resolveMaterial("OAK_SIGN", "SIGN") :
                resolveMaterial("SIGN", "OAK_SIGN");
    }

    private static short getPaneDurability(String color) {
        switch (color) {
            case "WHITE": return 0;
            case "ORANGE": return 1;
            case "MAGENTA": return 2;
            case "LIGHT_BLUE": return 3;
            case "YELLOW": return 4;
            case "LIME": return 5;
            case "PINK": return 6;
            case "GRAY": return 7;
            case "LIGHT_GRAY": return 8;
            case "CYAN": return 9;
            case "PURPLE": return 10;
            case "BLUE": return 11;
            case "BROWN": return 12;
            case "GREEN": return 13;
            case "RED": return 14;
            case "BLACK": return 15;
            default: return 7;
        }
    }

    private static short getDyeDurability(String color) {
        switch (color) {
            case "BLACK": return 0;
            case "RED": return 1;
            case "GREEN": return 2;
            case "BROWN": return 3;
            case "BLUE": return 4;
            case "PURPLE": return 5;
            case "CYAN": return 6;
            case "LIGHT_GRAY": return 7;
            case "GRAY": return 8;
            case "PINK": return 9;
            case "LIME": return 10;
            case "YELLOW": return 11;
            case "LIGHT_BLUE": return 12;
            case "MAGENTA": return 13;
            case "ORANGE": return 14;
            case "WHITE": return 15;
            default: return 10;
        }
    }
}
