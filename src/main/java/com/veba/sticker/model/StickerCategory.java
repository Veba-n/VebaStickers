package com.veba.sticker.model;

import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class StickerCategory {

    private final String id;
    private final String name;
    private final Material icon;
    private final String headTexture;
    private final String description;
    private final String permission;
    private final double price;
    private final String currency;
    private final VisualItemType type;

    public StickerCategory(@NotNull String id,
                           @NotNull String name,
                           @NotNull Material icon,
                           @Nullable String headTexture,
                           @NotNull String description,
                           @Nullable String permission,
                           double price,
                           @Nullable String currency,
                           @Nullable VisualItemType type) {
        this.id = id;
        this.name = name;
        this.icon = icon;
        this.headTexture = headTexture;
        this.description = description;
        this.permission = permission;
        this.price = Math.max(0.0, price);
        this.currency = currency != null ? currency.toUpperCase() : "VAULT";
        this.type = type != null ? type : VisualItemType.STICKER;
    }

    public StickerCategory(@NotNull String id,
                           @NotNull String name,
                           @NotNull Material icon,
                           @Nullable String headTexture,
                           @NotNull String description,
                           @Nullable String permission,
                           double price,
                           @Nullable String currency) {
        this(id, name, icon, headTexture, description, permission, price, currency, VisualItemType.STICKER);
    }

    public StickerCategory(@NotNull String id,
                           @NotNull String name,
                           @NotNull Material icon,
                           @Nullable String headTexture,
                           @NotNull String description,
                           @Nullable String permission) {
        this(id, name, icon, headTexture, description, permission, 0.0, "VAULT", VisualItemType.STICKER);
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
    public Material getIcon() {
        return icon;
    }

    @Nullable
    public String getHeadTexture() {
        return headTexture;
    }

    @NotNull
    public String getDescription() {
        return description;
    }

    @Nullable
    public String getPermission() {
        return permission;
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

    public boolean isStickerCategory() {
        return type == VisualItemType.STICKER;
    }

    public boolean isEmojiCategory() {
        return type == VisualItemType.EMOJI;
    }
}
