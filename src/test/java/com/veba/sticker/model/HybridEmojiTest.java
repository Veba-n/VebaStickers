package com.veba.sticker.model;

import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class HybridEmojiTest {

    @Test
    @DisplayName("Emoji should enforce 0 newlinePadding and default 9 fontHeight")
    void testEmojiDefaults() {
        Sticker emoji = new Sticker(
                "fire",
                "<gold>Ateş</gold>",
                ":fire:",
                "\uE201",
                "\uE201",
                "essentials",
                "vebastickers.use",
                Material.PAPER,
                1001,
                Collections.emptyList(),
                5, // Passed 5, but should be forced to 0 for emojis!
                0.0,
                "VAULT",
                VisualItemType.EMOJI,
                "🔥",
                9,
                7,
                true,
                true,
                true,
                true
        );

        assertTrue(emoji.isEmoji());
        assertFalse(emoji.isSticker());
        assertEquals(0, emoji.getNewlinePadding(), "Emoji newline padding must strictly be 0");
        assertEquals("🔥", emoji.getFallbackChar(), "Fallback char should be 🔥");
        assertEquals(9, emoji.getFontHeight(), "Font height should be 9");
        assertEquals(7, emoji.getFontAscent(), "Font ascent should be 7");
        assertTrue(emoji.isAllowedOnSigns());
        assertTrue(emoji.isAllowedOnAnvils());
        assertTrue(emoji.isAllowedInBooks());
        assertTrue(emoji.isAllowedInCommands());
    }

    @Test
    @DisplayName("Sticker should retain custom newline padding and large height")
    void testStickerDefaults() {
        Sticker sticker = new Sticker(
                "happy_cat",
                "Happy Cat",
                ":happy_cat:",
                "\uE101",
                "\uF001",
                "cats",
                "sticker.use",
                Material.PAPER,
                1001,
                Collections.emptyList(),
                3,
                0.0,
                "VAULT",
                VisualItemType.STICKER,
                "",
                56,
                7,
                true,
                false,
                false,
                false
        );

        assertTrue(sticker.isSticker());
        assertFalse(sticker.isEmoji());
        assertEquals(3, sticker.getNewlinePadding());
        assertEquals(56, sticker.getFontHeight());
        assertEquals("\uF001", sticker.getLargeUnicode());
        assertFalse(sticker.isAllowedOnSigns());
    }

    @Test
    @DisplayName("Verify that all 101 bundled emojis have valid non-empty PNG textures")
    void testAll101EmojisHaveTextures() throws Exception {
        java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("emojis.yml");
        assertNotNull(in, "emojis.yml must exist");
        org.bukkit.configuration.file.YamlConfiguration yaml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        org.bukkit.configuration.ConfigurationSection sec = yaml.getConfigurationSection("emojis");
        assertNotNull(sec, "emojis section must exist");

        for (String key : sec.getKeys(false)) {
            String path = "pack_template/assets/minecraft/textures/item/stickers/" + key + ".png";
            java.io.InputStream imgIn = getClass().getClassLoader().getResourceAsStream(path);
            assertNotNull(imgIn, "Texture missing for emoji: " + key + " at " + path);

            java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(imgIn);
            assertNotNull(img, "Could not decode image for emoji: " + key);
            assertTrue(img.getWidth() > 0 && img.getHeight() > 0, "Image must have dimensions: " + key);

            // Verify alpha is not completely 0
            boolean hasAlpha = false;
            for (int y = 0; y < img.getHeight() && !hasAlpha; y++) {
                for (int x = 0; x < img.getWidth(); x++) {
                    if (((img.getRGB(x, y) >> 24) & 0xFF) > 0) {
                        hasAlpha = true;
                        break;
                    }
                }
            }
            assertTrue(hasAlpha, "Emoji texture must not be completely transparent: " + key);
        }
    }
}
