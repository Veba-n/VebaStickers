package com.veba.sticker.model;

/**
 * Distinguishes between large standalone Stickers and compact inline Emojis.
 */
public enum VisualItemType {
    /**
     * Large standalone sticker.
     * Characterized by golden-ratio render height (e.g., 56/64), newline padding to prevent
     * text overlap, 3D floating head hologram display, and showcase menu models.
     */
    STICKER,

    /**
     * Compact inline emoji.
     * Characterized by 1:1 text line height (height: 8-10, ascent: 7-8), zero newline padding,
     * multi-use in mid-sentence without line clipping, native UTF-8 Unicode fallback character,
     * and universal sign/anvil/book/command integration.
     */
    EMOJI
}
