package com.veba.sticker.command;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class EmojiCommandAndIsolationTest {

    @Test
    @DisplayName("Verify all 6 emoji categories exist with valid configurations in emojis.yml")
    void testAllSixEmojiCategoriesExist() {
        InputStream in = getClass().getClassLoader().getResourceAsStream("emojis.yml");
        assertNotNull(in, "emojis.yml must exist in resources");

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        org.bukkit.configuration.ConfigurationSection catSec = yaml.getConfigurationSection("categories");
        assertNotNull(catSec, "categories section must exist in emojis.yml");

        String[] requiredCategories = {"symbols", "minecraft", "memes", "ranks", "essentials", "smileys"};
        for (String cat : requiredCategories) {
            assertTrue(catSec.contains(cat), "Emoji category missing: " + cat);
            assertNotNull(catSec.getString(cat + ".name"), "Category name cannot be null for " + cat);
            assertNotNull(catSec.getString(cat + ".icon"), "Category icon cannot be null for " + cat);
            assertNotNull(catSec.getString(cat + ".description"), "Category description cannot be null for " + cat);
        }

        // Verify count is exactly 6
        assertEquals(6, catSec.getKeys(false).size(), "There must be exactly 6 emoji categories");
    }

    @Test
    @DisplayName("Verify every emoji category has items assigned in emojis.yml")
    void testEveryEmojiCategoryHasItems() {
        InputStream in = getClass().getClassLoader().getResourceAsStream("emojis.yml");
        assertNotNull(in);

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        org.bukkit.configuration.ConfigurationSection catSec = yaml.getConfigurationSection("categories");
        org.bukkit.configuration.ConfigurationSection emSec = yaml.getConfigurationSection("emojis");
        assertNotNull(catSec);
        assertNotNull(emSec);

        Map<String, Integer> counts = new HashMap<>();
        for (String cat : catSec.getKeys(false)) {
            counts.put(cat, 0);
        }

        for (String emojiKey : emSec.getKeys(false)) {
            String cat = emSec.getString(emojiKey + ".category");
            assertNotNull(cat, "Emoji " + emojiKey + " must have a category");
            assertTrue(counts.containsKey(cat), "Emoji " + emojiKey + " has unknown category: " + cat);
            counts.put(cat, counts.get(cat) + 1);
        }

        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            assertTrue(entry.getValue() > 0, "Emoji category " + entry.getKey() + " has no emojis assigned!");
        }
    }

    @Test
    @DisplayName("Verify Elytra and Mace rendering properties in emojis.yml")
    void testElytraAndMaceProperties() {
        InputStream in = getClass().getClassLoader().getResourceAsStream("emojis.yml");
        assertNotNull(in);

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        org.bukkit.configuration.ConfigurationSection emSec = yaml.getConfigurationSection("emojis");
        assertNotNull(emSec);

        // Elytra
        assertTrue(emSec.contains("elytra"));
        assertEquals(":elytra:", emSec.getString("elytra.code"));
        assertEquals("minecraft", emSec.getString("elytra.category"));
        assertEquals("\uE251", emSec.getString("elytra.unicode"));
        assertEquals("🪽", emSec.getString("elytra.fallback-char"));
        assertEquals(9, emSec.getInt("elytra.font-height"));
        assertEquals(7, emSec.getInt("elytra.font-ascent"));

        // Mace
        assertTrue(emSec.contains("mace"));
        assertEquals(":mace:", emSec.getString("mace.code"));
        assertEquals("minecraft", emSec.getString("mace.category"));
        assertEquals("\uE252", emSec.getString("mace.unicode"));
        assertEquals("🔨", emSec.getString("mace.fallback-char"));
        assertEquals(9, emSec.getInt("mace.font-height"));
        assertEquals(7, emSec.getInt("mace.font-ascent"));
    }

    @Test
    @DisplayName("Verify strict category isolation between stickers.yml and emojis.yml")
    void testStrictCategoryIsolation() {
        InputStream stIn = getClass().getClassLoader().getResourceAsStream("stickers.yml");
        InputStream emIn = getClass().getClassLoader().getResourceAsStream("emojis.yml");
        assertNotNull(stIn);
        assertNotNull(emIn);

        YamlConfiguration stYaml = YamlConfiguration.loadConfiguration(new InputStreamReader(stIn, StandardCharsets.UTF_8));
        YamlConfiguration emYaml = YamlConfiguration.loadConfiguration(new InputStreamReader(emIn, StandardCharsets.UTF_8));

        Set<String> stCats = stYaml.getConfigurationSection("categories").getKeys(false);
        Set<String> emCats = emYaml.getConfigurationSection("categories").getKeys(false);

        for (String emCat : emCats) {
            assertFalse(stCats.contains(emCat), "Stickers must not contain emoji category: " + emCat);
        }
    }

    @Test
    @DisplayName("Verify StickerManager.normalizeCode handles colon, uncolonized, single-char, and whitespace inputs")
    void testEmojiSendMatchingLogic() {
        assertEquals(":smile:", com.veba.sticker.manager.StickerManager.normalizeCode("smile"));
        assertEquals(":smile:", com.veba.sticker.manager.StickerManager.normalizeCode(":smile:"));
        assertEquals(":smile:", com.veba.sticker.manager.StickerManager.normalizeCode(":smile"));
        assertEquals(":smile:", com.veba.sticker.manager.StickerManager.normalizeCode("smile:"));
        assertEquals(":elytra:", com.veba.sticker.manager.StickerManager.normalizeCode("elytra"));
        assertEquals(":elytra:", com.veba.sticker.manager.StickerManager.normalizeCode(":elytra:"));
        assertEquals(":elytra:", com.veba.sticker.manager.StickerManager.normalizeCode(":elytra"));
        assertEquals(":elytra:", com.veba.sticker.manager.StickerManager.normalizeCode("elytra:"));
        assertEquals(":mace:", com.veba.sticker.manager.StickerManager.normalizeCode("mace"));
        assertEquals(":mace:", com.veba.sticker.manager.StickerManager.normalizeCode(":mace:"));
        assertEquals(":mace:", com.veba.sticker.manager.StickerManager.normalizeCode(":mace"));
        assertEquals(":mace:", com.veba.sticker.manager.StickerManager.normalizeCode("mace:"));
        assertEquals(":f:", com.veba.sticker.manager.StickerManager.normalizeCode("f"));
        assertEquals(":f:", com.veba.sticker.manager.StickerManager.normalizeCode(":f"));
        assertEquals(":f:", com.veba.sticker.manager.StickerManager.normalizeCode("f:"));
        assertEquals(":f:", com.veba.sticker.manager.StickerManager.normalizeCode(":f:"));
        assertEquals("", com.veba.sticker.manager.StickerManager.normalizeCode(""));
        assertEquals(":", com.veba.sticker.manager.StickerManager.normalizeCode(":"));
        assertEquals("::", com.veba.sticker.manager.StickerManager.normalizeCode("::"));
    }

    @Test
    @DisplayName("Verify Bedrock resource pack download prompt keys in tr.yml and en.yml")
    void testBedrockPromptLanguageKeys() {
        InputStream enIn = getClass().getClassLoader().getResourceAsStream("languages/en.yml");
        InputStream trIn = getClass().getClassLoader().getResourceAsStream("languages/tr.yml");
        assertNotNull(enIn);
        assertNotNull(trIn);

        YamlConfiguration enYaml = YamlConfiguration.loadConfiguration(new InputStreamReader(enIn, StandardCharsets.UTF_8));
        YamlConfiguration trYaml = YamlConfiguration.loadConfiguration(new InputStreamReader(trIn, StandardCharsets.UTF_8));

        String[] requiredBedrockKeys = {
                "pack-bedrock-synced",
                "pack-bedrock-declined",
                "bedrock.pack-prompt.title",
                "bedrock.pack-prompt.content",
                "bedrock.pack-prompt.btn-download",
                "bedrock.pack-prompt.btn-skip",
                "bedrock.welcome.title",
                "bedrock.welcome.content",
                "bedrock.welcome.open",
                "bedrock.welcome.close"
        };

        for (String k : requiredBedrockKeys) {
            assertTrue(enYaml.contains(k), "en.yml missing key: " + k);
            assertTrue(trYaml.contains(k), "tr.yml missing key: " + k);
        }
    }

    @Test
    @DisplayName("Verify Emoji GUI interactive controls and command keys exist in en.yml and tr.yml")
    void testEmojiGuiAndCommandLanguageKeys() {
        InputStream enIn = getClass().getClassLoader().getResourceAsStream("languages/en.yml");
        InputStream trIn = getClass().getClassLoader().getResourceAsStream("languages/tr.yml");
        assertNotNull(enIn);
        assertNotNull(trIn);

        YamlConfiguration enYaml = YamlConfiguration.loadConfiguration(new InputStreamReader(enIn, StandardCharsets.UTF_8));
        YamlConfiguration trYaml = YamlConfiguration.loadConfiguration(new InputStreamReader(trIn, StandardCharsets.UTF_8));

        String[] requiredKeys = {
                "emoji-gui.click-send",
                "emoji-gui.shift-send",
                "emoji-gui.right-suggest",
                "emoji-gui.suggest-hint",
                "emoji-gui.suggest-button",
                "emoji-cmd.send-usage",
                "emoji-cmd.help-send"
        };

        for (String k : requiredKeys) {
            assertTrue(enYaml.contains(k), "en.yml missing key: " + k);
            assertTrue(trYaml.contains(k), "tr.yml missing key: " + k);
        }
    }

    @Test
    @DisplayName("Verify plugin.yml declares sbook, emoji, sticker commands and aliases properly")
    void testPluginYmlCommands() {
        InputStream in = getClass().getClassLoader().getResourceAsStream("plugin.yml");
        assertNotNull(in);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        org.bukkit.configuration.ConfigurationSection cmdSec = yaml.getConfigurationSection("commands");
        assertNotNull(cmdSec);

        assertTrue(cmdSec.contains("sbook"));
        assertTrue(cmdSec.contains("emoji"));
        assertTrue(cmdSec.contains("sticker"));
        assertTrue(cmdSec.contains("stickeradmin"));

        List<String> sbookAliases = cmdSec.getStringList("sbook.aliases");
        assertTrue(sbookAliases.contains("skitap"));
        assertTrue(sbookAliases.contains("stickerbook"));
    }
}
