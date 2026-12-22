package com.veba.sticker.manager;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LanguageManagerTest {

    private static final List<String> EXPECTED_LANGUAGES = Arrays.asList(
            "en", "tr", "zh", "ja", "ko", "ru", "de", "es", "fr", "it", "pt", "pl", "nl", "uk", "ar", "hi"
    );

    private static final List<String> REQUIRED_KEYS = Arrays.asList(
            "prefix",
            "no-permission",
            "sticker-no-permission",
            "cooldown-active",
            "max-limit-reached",
            "sticker-sent",
            "sticker-not-found",
            "category-not-found",
            "toggle-enabled",
            "toggle-disabled",
            "language-changed",
            "search-prompt",
            "search-canceled",
            "search-no-results",
            "banned-message",
            "admin-reload-success",
            "admin-give-success",
            "admin-take-success",
            "admin-lang-set",
            "admin-lang-invalid",
            "admin-import-started",
            "admin-import-success",
            "admin-import-failed",
            "admin-ban-success",
            "admin-unban-success",
            "admin-sync-success",
            "gui.title",
            "gui.previous-page",
            "gui.next-page",
            "gui.page-info",
            "gui.close",
            "gui.tab-all",
            "gui.tab-favorites",
            "gui.tab-recents",
            "gui.locked-title",
            "admin-gui.title",
            "admin-gui.status-title",
            "admin-gui.rebuild-title",
            "admin-gui.reload-title",
            "admin-gui.lang-title",
            "admin-gui.stats-title",
            "admin-gui.moderation-title"
    );

    @Test
    @DisplayName("Verify default language array contains all 16 target languages")
    void testDefaultLanguagesArray() {
        assertEquals(16, LanguageManager.DEFAULT_LANGUAGES.length, "Must define 16 default languages");
        for (String lang : EXPECTED_LANGUAGES) {
            assertTrue(Arrays.asList(LanguageManager.DEFAULT_LANGUAGES).contains(lang), "Missing language: " + lang);
        }
    }

    @Test
    @DisplayName("Verify metadata and flags exist for all default languages")
    void testLanguageMetadata() {
        for (String lang : EXPECTED_LANGUAGES) {
            String name = LanguageManager.getDisplayName(lang);
            String flag = LanguageManager.getFlag(lang);

            assertNotNull(name, "Display name cannot be null for " + lang);
            assertFalse(name.isEmpty(), "Display name cannot be empty for " + lang);
            assertNotNull(flag, "Flag cannot be null for " + lang);
            assertFalse(flag.isEmpty(), "Flag cannot be empty for " + lang);
            assertNotEquals("🌐", flag, "Flag should have specific emoji for " + lang);
        }
    }

    @Test
    @DisplayName("Verify all 16 bundled YAML language files are valid and contain all required keys")
    void testAllBundledLanguageFiles() {
        for (String lang : EXPECTED_LANGUAGES) {
            String path = "languages/" + lang + ".yml";
            InputStream in = getClass().getClassLoader().getResourceAsStream(path);
            assertNotNull(in, "Language resource not found: " + path);

            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String key : REQUIRED_KEYS) {
                assertTrue(yaml.contains(key), "Language " + lang + " is missing required key: " + key);
            }
        }
    }

    @Test
    @DisplayName("Verify English and Turkish category and emoji localization symmetry and content")
    void testCategoryAndEmojiLocalizationInEnAndTr() {
        InputStream enIn = getClass().getClassLoader().getResourceAsStream("languages/en.yml");
        assertNotNull(enIn, "en.yml resource not found");
        YamlConfiguration enYaml = YamlConfiguration.loadConfiguration(new InputStreamReader(enIn, StandardCharsets.UTF_8));

        InputStream trIn = getClass().getClassLoader().getResourceAsStream("languages/tr.yml");
        assertNotNull(trIn, "tr.yml resource not found");
        YamlConfiguration trYaml = YamlConfiguration.loadConfiguration(new InputStreamReader(trIn, StandardCharsets.UTF_8));

        // Categories check
        String[] testCategories = {"smileys", "essentials", "minecraft", "memes", "ranks", "symbols", "cats", "dogs", "special_characters"};
        for (String cat : testCategories) {
            assertTrue(enYaml.contains("categories." + cat + ".name"), "en.yml missing category: " + cat);
            assertTrue(trYaml.contains("categories." + cat + ".name"), "tr.yml missing category: " + cat);
            assertTrue(enYaml.contains("categories." + cat + ".description"), "en.yml missing category description: " + cat);
            assertTrue(trYaml.contains("categories." + cat + ".description"), "tr.yml missing category description: " + cat);
        }

        assertTrue(enYaml.getString("categories.smileys.name").contains("Smileys & Faces"));
        assertTrue(trYaml.getString("categories.smileys.name").contains("İfadeler & Yüzler"));

        // Emojis check
        String[] testEmojis = {"smile", "grin", "fire", "heart", "gg", "sword", "creeper", "diamond", "skull", "crown"};
        for (String emoji : testEmojis) {
            assertTrue(enYaml.contains("emojis." + emoji + ".name"), "en.yml missing emoji name: " + emoji);
            assertTrue(trYaml.contains("emojis." + emoji + ".name"), "tr.yml missing emoji name: " + emoji);
        }

        assertTrue(enYaml.getString("emojis.smile.name").contains("Smile"));
        assertTrue(trYaml.getString("emojis.smile.name").contains("Gülümseme"));
        assertTrue(enYaml.getString("emojis.fire.name").contains("Fire"));
        assertTrue(trYaml.getString("emojis.fire.name").contains("Ateş"));

        // Emoji GUI and Command keys
        assertTrue(enYaml.contains("emoji-gui.title"));
        assertTrue(trYaml.contains("emoji-gui.title"));
        assertTrue(enYaml.contains("emoji-cmd.search-usage"));
        assertTrue(trYaml.contains("emoji-cmd.search-usage"));

        // Navigation keys
        assertTrue(enYaml.contains("gui.switch-emojis"));
        assertTrue(trYaml.contains("gui.switch-emojis"));
        assertTrue(enYaml.contains("gui.quick-guide"));
        assertTrue(trYaml.contains("gui.quick-guide"));
    }

    @Test
    @DisplayName("Verify all 16 languages contain complete categories, emojis, and stickers")
    void testAll16LanguagesCompleteness() {
        String[] testCategories = {"smileys", "essentials", "minecraft", "memes", "ranks", "symbols", "cats", "dogs", "enik_enike", "special_characters"};
        String[] testEmojis = {"smile", "grin", "fire", "heart", "gg", "sword", "creeper", "diamond", "skull", "crown"};
        String[] testStickers = {"happy_cat", "staring_dog", "enik", "patrick", "inci_osurdu"};

        for (String lang : EXPECTED_LANGUAGES) {
            String path = "languages/" + lang + ".yml";
            InputStream in = getClass().getClassLoader().getResourceAsStream(path);
            assertNotNull(in, "Language resource not found: " + path);
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));

            for (String cat : testCategories) {
                assertTrue(yaml.contains("categories." + cat + ".name"), lang + " missing category: " + cat);
                assertTrue(yaml.contains("categories." + cat + ".description"), lang + " missing category description: " + cat);
            }
            for (String emoji : testEmojis) {
                assertTrue(yaml.contains("emojis." + emoji + ".name"), lang + " missing emoji name: " + emoji);
            }
            for (String sticker : testStickers) {
                assertTrue(yaml.contains("stickers." + sticker + ".name"), lang + " missing sticker name: " + sticker);
                assertTrue(yaml.contains("stickers." + sticker + ".hover-text"), lang + " missing sticker hover: " + sticker);
            }
            assertTrue(yaml.contains("emoji-gui.title"), lang + " missing emoji-gui.title");
            assertTrue(yaml.contains("emoji-cmd.search-usage"), lang + " missing emoji-cmd.search-usage");
            assertTrue(yaml.contains("bedrock.main.title"), lang + " missing bedrock.main.title");
            assertTrue(yaml.contains("book.title"), lang + " missing book.title");
            assertTrue(yaml.contains("guide.title"), lang + " missing guide.title");
            assertTrue(yaml.contains("discord-join-message"), lang + " missing discord-join-message");
            assertTrue(yaml.contains("admin-setup-completed"), lang + " missing admin-setup-completed");
        }
    }
}
