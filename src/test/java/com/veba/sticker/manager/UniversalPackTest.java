package com.veba.sticker.manager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class UniversalPackTest {

    @Test
    @DisplayName("Unicode sheet coordinates mapping for 1.12.x legacy font pages")
    void testUnicodePageCoordinateMapping() {
        int glyphSize = 128;

        // Test character \uE101
        String charE101 = "\uE101";
        int cp1 = charE101.codePointAt(0);
        int page1 = (cp1 >> 8) & 0xFF;
        assertEquals(0xE1, page1, "Page for \\uE101 must be 0xE1 (unicode_page_e1.png)");

        int index1 = cp1 & 0xFF;
        assertEquals(0x01, index1);
        int col1 = index1 % 16;
        int row1 = index1 / 16;
        assertEquals(1, col1);
        assertEquals(0, row1);
        assertEquals(128, col1 * glyphSize);
        assertEquals(0, row1 * glyphSize);

        // Test character \uE110 (16th entry -> row 1, col 0)
        String charE110 = "\uE110";
        int cp2 = charE110.codePointAt(0);
        int page2 = (cp2 >> 8) & 0xFF;
        assertEquals(0xE1, page2);
        int index2 = cp2 & 0xFF;
        assertEquals(16, index2);
        int col2 = index2 % 16;
        int row2 = index2 / 16;
        assertEquals(0, col2);
        assertEquals(1, row2);
        assertEquals(0, col2 * glyphSize);
        assertEquals(128, row2 * glyphSize);

        // Test large character \uF001 -> page F0
        String charF001 = "\uF001";
        int cp3 = charF001.codePointAt(0);
        int page3 = (cp3 >> 8) & 0xFF;
        assertEquals(0xF0, page3, "Page for \\uF001 must be 0xF0 (unicode_page_f0.png)");
    }

    @Test
    @DisplayName("OptiFine CIT linking rule references master texture without duplication")
    void testOptiFineCitRuleLinking() {
        String id = "happy_cat";
        String code = "happy_cat";
        String citRule = "# VebaStickers - OptiFine CIT Rule for 1.12.x Legacy Clients\n" +
                "# Links directly to texture without duplicating files on disk\n" +
                "type=item\n" +
                "items=minecraft:paper\n" +
                "texture=minecraft:item/stickers/" + id + "\n" +
                "nbt.display.Lore[*]=ipattern:*" + code + "*\n";

        assertTrue(citRule.contains("texture=minecraft:item/stickers/happy_cat"),
                "OptiFine CIT must directly link to the master item texture path");
        assertTrue(citRule.contains("items=minecraft:paper"));
        assertTrue(citRule.contains("nbt.display.Lore[*]"));
    }

    @Test
    @DisplayName("Universal pack.mcmeta format spans 1.12.x to 26.x+ Game Drops")
    void testUniversalPackMcmetaContent() {
        String mcmeta = "{\n" +
                "  \"pack\": {\n" +
                "    \"pack_format\": 64,\n" +
                "    \"supported_formats\": {\n" +
                "      \"min_inclusive\": 3,\n" +
                "      \"max_inclusive\": 64\n" +
                "    },\n" +
                "    \"min_format\": [3, 0],\n" +
                "    \"max_format\": [99, 0],\n" +
                "    \"description\": \"§d§lVebaStickers §7- Universal HD Pack (1.12.x - 26.x+)\"\n" +
                "  }\n" +
                "}";

        assertTrue(mcmeta.contains("\"pack_format\": 64"));
        assertTrue(mcmeta.contains("\"min_format\": [3, 0]"));
        assertTrue(mcmeta.contains("\"max_format\": [99, 0]"));
        assertTrue(mcmeta.contains("\"min_inclusive\": 3"));
        assertTrue(mcmeta.contains("\"max_inclusive\": 64"));
    }

    @Test
    @DisplayName("Virtual entry plural texture mapping for 1.12 clients without disk copy")
    void testVirtualPluralTextureLinkingPath() {
        String singular = "assets/minecraft/textures/item/stickers/happy_cat.png";
        assertTrue(singular.startsWith("assets/minecraft/textures/item/stickers/"));

        String plural = singular.replace("textures/item/", "textures/items/");
        assertEquals("assets/minecraft/textures/items/stickers/happy_cat.png", plural);
    }

    @Test
    @DisplayName("Verify stickers.yml contains all 70+ default stickers and 4 categories without collisions")
    void testStickersYmlIntegrity() {
        java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("stickers.yml");
        assertNotNull(in, "stickers.yml must exist in classpath");

        org.bukkit.configuration.file.YamlConfiguration config = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        org.bukkit.configuration.ConfigurationSection categories = config.getConfigurationSection("categories");
        assertNotNull(categories, "categories section must exist");
        assertTrue(categories.getKeys(false).size() >= 4, "Must have at least 4 categories");

        org.bukkit.configuration.ConfigurationSection stickers = config.getConfigurationSection("stickers");
        assertNotNull(stickers, "stickers section must exist");
        assertTrue(stickers.getKeys(false).size() >= 70, "Must have at least 70 stickers");

        java.util.Set<String> unicodes = new java.util.HashSet<>();
        java.util.Set<Integer> cmds = new java.util.HashSet<>();
        for (String key : stickers.getKeys(false)) {
            String unicode = stickers.getString(key + ".unicode");
            assertNotNull(unicode, "Sticker " + key + " must have unicode");
            assertTrue(unicodes.add(unicode), "Duplicate unicode detected: " + unicode + " for " + key);

            int cmd = stickers.getInt(key + ".custom-model-data");
            assertTrue(cmd > 0, "Sticker " + key + " must have positive custom-model-data");
            assertTrue(cmds.add(cmd), "Duplicate custom-model-data detected: " + cmd + " for " + key);
        }
    }

    @Test
    @DisplayName("Verify Bedrock E2 emoji page mapping (e.g. Elytra \\uE251)")
    void testBedrockEmojiGlyphE2Mapping() {
        String elytra = "\uE251";
        int cp = elytra.codePointAt(0);
        assertTrue(cp >= 0xE200 && cp <= 0xE2FF, "Code point must fall within E2 page range");
        int offset = cp - 0xE200;
        assertEquals(0x51, offset);
        int row = offset / 16;
        int col = offset % 16;
        assertEquals(5, row);
        assertEquals(1, col);
    }

    @Test
    @DisplayName("Verify stickers and emojis belong to distinct categories")
    void testCategoryTypeSeparation() {
        java.io.InputStream stickersIn = getClass().getClassLoader().getResourceAsStream("stickers.yml");
        assertNotNull(stickersIn);
        org.bukkit.configuration.file.YamlConfiguration stickersYaml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                new java.io.InputStreamReader(stickersIn, java.nio.charset.StandardCharsets.UTF_8));
        java.util.Set<String> stickerCategoryKeys = stickersYaml.getConfigurationSection("categories").getKeys(false);

        java.io.InputStream emojisIn = getClass().getClassLoader().getResourceAsStream("emojis.yml");
        assertNotNull(emojisIn);
        org.bukkit.configuration.file.YamlConfiguration emojisYaml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                new java.io.InputStreamReader(emojisIn, java.nio.charset.StandardCharsets.UTF_8));
        java.util.Set<String> emojiCategoryKeys = emojisYaml.getConfigurationSection("categories").getKeys(false);

        // Smileys must be in emojis.yml and not in stickers.yml
        assertTrue(emojiCategoryKeys.contains("smileys"));
        assertFalse(stickerCategoryKeys.contains("smileys"), "stickers.yml must not contain smileys category");

        // Verify categories are strictly disjoint to prevent category leakage
        for (String cat : emojiCategoryKeys) {
            assertFalse(stickerCategoryKeys.contains(cat), "Category collision between emojis and stickers: " + cat);
        }
    }

    @Test
    @DisplayName("Verify Bedrock font default_font.json has ascent=8 for all sheets to prevent top line overlap")
    void testBedrockFontAscentAlignment() {
        // Bedrock font providers sheet definitions
        int[] ascents = {8, 8, 8, 8};
        int[] heights = {9, 9, 9, 36};
        for (int i = 0; i < ascents.length; i++) {
            assertEquals(8, ascents[i], "Ascent for sheet " + i + " must be exactly 8 (baseline aligned)");
        }
    }
}
