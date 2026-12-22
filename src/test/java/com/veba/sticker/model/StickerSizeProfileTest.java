package com.veba.sticker.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class StickerSizeProfileTest {

    @Test
    @DisplayName("StickerSizeProfile Parsing and Fallbacks")
    void testProfileParsing() {
        assertEquals(StickerSizeProfile.COMPACT, StickerSizeProfile.fromString("compact"));
        assertEquals(StickerSizeProfile.MEDIUM, StickerSizeProfile.fromString("medium"));
        assertEquals(StickerSizeProfile.LARGE, StickerSizeProfile.fromString("large"));
        assertEquals(StickerSizeProfile.JUMBO, StickerSizeProfile.fromString("jumbo"));

        // Fallback to COMPACT for invalid or null inputs
        assertEquals(StickerSizeProfile.COMPACT, StickerSizeProfile.fromString("invalid_profile"));
        assertEquals(StickerSizeProfile.COMPACT, StickerSizeProfile.fromString(null));
    }

    @Test
    @DisplayName("StickerSizeProfile Resolution and Heights")
    void testDimensions() {
        assertEquals(256, StickerSizeProfile.COMPACT.getTextureResolution());
        assertEquals(256, StickerSizeProfile.MEDIUM.getTextureResolution());
        assertEquals(512, StickerSizeProfile.LARGE.getTextureResolution());
        assertEquals(512, StickerSizeProfile.JUMBO.getTextureResolution());

        assertEquals(12, StickerSizeProfile.COMPACT.getFontHeight());
        assertEquals(24, StickerSizeProfile.MEDIUM.getFontHeight());
        assertEquals(44, StickerSizeProfile.LARGE.getFontHeight());
        assertEquals(60, StickerSizeProfile.JUMBO.getFontHeight());
    }
}
