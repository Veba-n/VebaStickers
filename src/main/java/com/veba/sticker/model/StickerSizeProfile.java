package com.veba.sticker.model;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum StickerSizeProfile {

    /**
     * Single-line compact emoji, rendered in ultra-sharp HD (256x256 texture).
     * Fits perfectly inside normal sentence text without breaking line height.
     */
    COMPACT("compact", 256, 12, 10, 0),

    /**
     * Medium sticker, approximately 2 chat lines high.
     */
    MEDIUM("medium", 256, 24, 20, 1),

    /**
     * Large sticker (Discord/Telegram style), approximately 3-4 chat lines high.
     */
    LARGE("large", 512, 44, 36, 3),

    /**
     * Jumbo showcase sticker, approximately 5-6 chat lines high.
     */
    JUMBO("jumbo", 512, 60, 50, 5);

    private final String id;
    private final int textureResolution;
    private final int fontHeight;
    private final int fontAscent;
    private final int newlinePadding;

    StickerSizeProfile(String id, int textureResolution, int fontHeight, int fontAscent, int newlinePadding) {
        this.id = id;
        this.textureResolution = textureResolution;
        this.fontHeight = fontHeight;
        this.fontAscent = fontAscent;
        this.newlinePadding = newlinePadding;
    }

    public String getId() {
        return id;
    }

    public int getTextureResolution() {
        return textureResolution;
    }

    public int getFontHeight() {
        return fontHeight;
    }

    public int getFontAscent() {
        return fontAscent;
    }

    public int getNewlinePadding() {
        return newlinePadding;
    }

    @NotNull
    public static StickerSizeProfile fromString(@Nullable String text) {
        if (text == null) return COMPACT;
        for (StickerSizeProfile profile : values()) {
            if (profile.id.equalsIgnoreCase(text) || profile.name().equalsIgnoreCase(text)) {
                return profile;
            }
        }
        return COMPACT;
    }
}
