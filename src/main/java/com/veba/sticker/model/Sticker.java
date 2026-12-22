package com.veba.sticker.model;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Universal model representing both standalone Stickers and compact inline Emojis.
 */
public class Sticker {

    private final String id;
    private final String name;
    private final String code;
    private final String lowerCode;
    private final String unicode;          // Inline compact HD unicode (height: 9 or 12)
    private final String largeUnicode;     // Golden ratio standalone sticker unicode (height: 56/64)
    private final String category;
    private final String permission;
    private final Material iconMaterial;
    private final int customModelData;
    private final List<String> hoverText;
    private final int newlinePadding;
    private final double price;
    private final String currency;

    // Advanced Emoji & Universal In-Game Fields
    private final VisualItemType type;
    private final String fallbackChar;     // Native UTF-8 Unicode character for players without resource pack (e.g. "🔥", "💀")
    private final int fontHeight;          // font/default.json height (9 for emoji, 56 for sticker)
    private final int fontAscent;          // font/default.json ascent (7 for emoji, 7/8 for sticker)
    private final boolean allowInCommands; // Allows replacement in /msg, /tell, etc.
    private final boolean allowOnSigns;    // Allows replacement on signs
    private final boolean allowOnAnvils;   // Allows replacement in anvil item renaming
    private final boolean allowInBooks;    // Allows replacement in book and quill

    public Sticker(@NotNull String id,
                   @NotNull String name,
                   @NotNull String code,
                   @NotNull String unicode,
                   @Nullable String largeUnicode,
                   @NotNull String category,
                   @Nullable String permission,
                   @NotNull Material iconMaterial,
                   int customModelData,
                   @Nullable List<String> hoverText,
                   int newlinePadding,
                   double price,
                   @Nullable String currency,
                   @Nullable VisualItemType type,
                   @Nullable String fallbackChar,
                   int fontHeight,
                   int fontAscent,
                   boolean allowInCommands,
                   boolean allowOnSigns,
                   boolean allowOnAnvils,
                   boolean allowInBooks) {
        this.id = id;
        this.name = name;
        this.code = code;
        this.lowerCode = code.toLowerCase(Locale.ROOT);
        this.unicode = unicode;
        this.largeUnicode = (largeUnicode != null && !largeUnicode.isEmpty()) ? largeUnicode : unicode;
        this.category = category;
        this.permission = permission;
        this.iconMaterial = iconMaterial;
        this.customModelData = customModelData;
        this.hoverText = hoverText != null ? hoverText : Collections.emptyList();
        this.type = type != null ? type : VisualItemType.STICKER;

        // Emojis always have 0 newline padding to keep text seamless
        if (this.type == VisualItemType.EMOJI) {
            this.newlinePadding = 0;
            this.fontHeight = fontHeight > 0 ? fontHeight : 9;
            this.fontAscent = fontAscent > 0 ? fontAscent : 7;
        } else {
            this.newlinePadding = Math.max(0, newlinePadding);
            this.fontHeight = fontHeight > 0 ? fontHeight : 56;
            this.fontAscent = fontAscent > 0 ? fontAscent : 7;
        }

        this.price = Math.max(0.0, price);
        this.currency = currency != null ? currency.toUpperCase() : "VAULT";
        this.fallbackChar = fallbackChar != null ? fallbackChar : "";
        this.allowInCommands = allowInCommands;
        this.allowOnSigns = allowOnSigns;
        this.allowOnAnvils = allowOnAnvils;
        this.allowInBooks = allowInBooks;
    }

    // Full constructor for backwards compatibility
    public Sticker(@NotNull String id,
                   @NotNull String name,
                   @NotNull String code,
                   @NotNull String unicode,
                   @Nullable String largeUnicode,
                   @NotNull String category,
                   @Nullable String permission,
                   @NotNull Material iconMaterial,
                   int customModelData,
                   @Nullable List<String> hoverText,
                   int newlinePadding,
                   double price,
                   @Nullable String currency) {
        this(id, name, code, unicode, largeUnicode, category, permission, iconMaterial, customModelData, hoverText,
                newlinePadding, price, currency, VisualItemType.STICKER, "", 56, 7, true, true, true, true);
    }

    public Sticker(@NotNull String id,
                   @NotNull String name,
                   @NotNull String code,
                   @NotNull String unicode,
                   @Nullable String largeUnicode,
                   @NotNull String category,
                   @Nullable String permission,
                   @NotNull Material iconMaterial,
                   int customModelData,
                   @Nullable List<String> hoverText,
                   int newlinePadding) {
        this(id, name, code, unicode, largeUnicode, category, permission, iconMaterial, customModelData, hoverText, newlinePadding, 0.0, "VAULT");
    }

    public Sticker(@NotNull String id,
                   @NotNull String name,
                   @NotNull String code,
                   @NotNull String unicode,
                   @NotNull String category,
                   @Nullable String permission,
                   @NotNull Material iconMaterial,
                   @Nullable List<String> hoverText) {
        this(id, name, code, unicode, null, category, permission, iconMaterial, 0, hoverText, 0);
    }

    @NotNull
    public String getId() {
        return id;
    }

    @NotNull
    public String getName() {
        return name;
    }

    @NotNull
    public String getCode() {
        return code;
    }

    @NotNull
    public String getLowerCode() {
        return lowerCode;
    }

    @NotNull
    public String getUnicode() {
        return unicode;
    }

    @NotNull
    public String getLargeUnicode() {
        return largeUnicode;
    }

    @NotNull
    public String getCategory() {
        return category;
    }

    @Nullable
    public String getPermission() {
        return permission;
    }

    @NotNull
    public Material getIconMaterial() {
        return iconMaterial;
    }

    public int getCustomModelData() {
        return customModelData;
    }

    @NotNull
    public List<String> getHoverText() {
        return hoverText;
    }

    public int getNewlinePadding() {
        return newlinePadding;
    }

    public double getPrice() {
        return price;
    }

    @NotNull
    public String getCurrency() {
        return currency;
    }

    @NotNull
    public VisualItemType getType() {
        return type;
    }

    public boolean isEmoji() {
        return type == VisualItemType.EMOJI;
    }

    public boolean isSticker() {
        return type == VisualItemType.STICKER;
    }

    @NotNull
    public String getFallbackChar() {
        return fallbackChar;
    }

    public int getFontHeight() {
        return fontHeight;
    }

    public int getFontAscent() {
        return fontAscent;
    }

    public boolean isAllowedInCommands() {
        return allowInCommands;
    }

    public boolean isAllowedOnSigns() {
        return allowOnSigns;
    }

    public boolean isAllowedOnAnvils() {
        return allowOnAnvils;
    }

    public boolean isAllowedInBooks() {
        return allowInBooks;
    }

    // Tab completion tooltip caching
    private final Map<String, Component> cachedTabTooltips = new ConcurrentHashMap<>();
    private volatile Component defaultTabTooltip;

    @Nullable
    public Component getCachedTabTooltip(@Nullable String lang) {
        if (lang == null || lang.isEmpty() || "default".equalsIgnoreCase(lang)) {
            return defaultTabTooltip;
        }
        Component cached = cachedTabTooltips.get(lang.toLowerCase());
        return cached != null ? cached : defaultTabTooltip;
    }

    public void setCachedTabTooltip(@Nullable String lang, @NotNull Component tooltip) {
        if (lang == null || lang.isEmpty() || "default".equalsIgnoreCase(lang)) {
            this.defaultTabTooltip = tooltip;
        }
        cachedTabTooltips.put((lang != null && !lang.isEmpty()) ? lang.toLowerCase() : "default", tooltip);
    }

    public void clearCachedTabTooltips() {
        cachedTabTooltips.clear();
        defaultTabTooltip = null;
    }
}
