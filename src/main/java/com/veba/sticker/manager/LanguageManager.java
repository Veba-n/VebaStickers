package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.util.ColorUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enterprise-grade multi-language (i18n) manager.
 * Supports fallback chaining, MiniMessage rich text, per-player locales,
 * and live hot-swapping of language files.
 */
public class LanguageManager {

    private final StickerPlugin plugin;
    private final File languagesFolder;
    private final Map<String, FileConfiguration> languageConfigs = new ConcurrentHashMap<>();
    private final Map<UUID, String> playerLanguagePreferences = new ConcurrentHashMap<>();
    private String serverLanguage = "en";

    public static final String[] DEFAULT_LANGUAGES = {
            "en", "tr", "zh", "ja", "ko", "ru", "de", "es", "fr", "it", "pt", "pl", "nl", "uk", "ar", "hi"
    };

    private static final Map<String, String> LANGUAGE_DISPLAY_NAMES = new LinkedHashMap<>();
    private static final Map<String, String> LANGUAGE_FLAGS = new LinkedHashMap<>();
    private static final Map<String, String> LANGUAGE_ALIASES = new HashMap<>();

    static {
        registerMeta("tr", "Türkçe", "🇹🇷");
        registerMeta("en", "English", "🇺🇸");
        registerMeta("zh", "简体中文", "🇨🇳");
        registerMeta("ja", "日本語", "🇯🇵");
        registerMeta("ko", "한국어", "🇰🇷");
        registerMeta("ru", "Русский", "🇷🇺");
        registerMeta("de", "Deutsch", "🇩🇪");
        registerMeta("es", "Español", "🇪🇸");
        registerMeta("fr", "Français", "🇫🇷");
        registerMeta("it", "Italiano", "🇮🇹");
        registerMeta("pt", "Português", "🇧🇷");
        registerMeta("pl", "Polski", "🇵🇱");
        registerMeta("nl", "Nederlands", "🇳🇱");
        registerMeta("uk", "Українська", "🇺🇦");
        registerMeta("ar", "العربية", "🇸🇦");
        registerMeta("hi", "हिन्दी", "🇮🇳");

        // Aliases for user-friendly command inputs
        registerAlias("turkish", "tr");
        registerAlias("turkce", "tr");
        registerAlias("turk", "tr");
        registerAlias("türkçe", "tr");
        registerAlias("english", "en");
        registerAlias("ingilizce", "en");
        registerAlias("ing", "en");
        registerAlias("chinese", "zh");
        registerAlias("cince", "zh");
        registerAlias("çince", "zh");
        registerAlias("japanese", "ja");
        registerAlias("japonca", "ja");
        registerAlias("korean", "ko");
        registerAlias("korece", "ko");
        registerAlias("russian", "ru");
        registerAlias("rusca", "ru");
        registerAlias("rusça", "ru");
        registerAlias("german", "de");
        registerAlias("almanca", "de");
        registerAlias("deutsch", "de");
        registerAlias("spanish", "es");
        registerAlias("ispanyolca", "es");
        registerAlias("espanol", "es");
        registerAlias("french", "fr");
        registerAlias("fransizca", "fr");
        registerAlias("fransızca", "fr");
        registerAlias("francais", "fr");
        registerAlias("italian", "it");
        registerAlias("italyanca", "it");
        registerAlias("italiano", "it");
        registerAlias("portuguese", "pt");
        registerAlias("portekizce", "pt");
        registerAlias("polish", "pl");
        registerAlias("polski", "pl");
        registerAlias("lehce", "pl");
        registerAlias("dutch", "nl");
        registerAlias("nederlands", "nl");
        registerAlias("hollandaca", "nl");
        registerAlias("ukrainian", "uk");
        registerAlias("ukraynaca", "uk");
        registerAlias("arabic", "ar");
        registerAlias("arapca", "ar");
        registerAlias("arapça", "ar");
        registerAlias("hindi", "hi");
        registerAlias("hintce", "hi");
        registerAlias("hintçe", "hi");
    }

    private static void registerMeta(String code, String name, String flag) {
        LANGUAGE_DISPLAY_NAMES.put(code, name);
        LANGUAGE_FLAGS.put(code, flag);
    }

    private static void registerAlias(String alias, String targetCode) {
        LANGUAGE_ALIASES.put(alias.toLowerCase(), targetCode.toLowerCase());
    }

    @NotNull
    public static String matchLanguageCode(@NotNull String input) {
        String clean = input.trim().toLowerCase();
        if (LANGUAGE_DISPLAY_NAMES.containsKey(clean)) {
            return clean;
        }
        return LANGUAGE_ALIASES.getOrDefault(clean, clean);
    }

    @NotNull
    public static String getDisplayName(@NotNull String code) {
        String matched = matchLanguageCode(code);
        return LANGUAGE_DISPLAY_NAMES.getOrDefault(matched, matched.toUpperCase());
    }

    @NotNull
    public static String getFlag(@NotNull String code) {
        String matched = matchLanguageCode(code);
        return LANGUAGE_FLAGS.getOrDefault(matched, "🌐");
    }

    public LanguageManager(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
        this.languagesFolder = new File(plugin.getDataFolder(), "languages");
    }

    public void load() {
        if (!languagesFolder.exists()) {
            languagesFolder.mkdirs();
        }

        // 1. Extract embedded default language assets if not present
        for (String lang : DEFAULT_LANGUAGES) {
            File langFile = new File(languagesFolder, lang + ".yml");
            if (!langFile.exists()) {
                String resourcePath = "languages/" + lang + ".yml";
                try (InputStream in = plugin.getResource(resourcePath)) {
                    if (in != null) {
                        plugin.saveResource(resourcePath, false);
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("Could not extract default language " + lang + ": " + e.getMessage());
                }
            }
        }

        // Also check if legacy messages.yml exists, for backwards compatibility
        File legacyMessages = new File(plugin.getDataFolder(), "messages.yml");
        if (legacyMessages.exists()) {
            File enTarget = new File(languagesFolder, "en.yml");
            if (!enTarget.exists()) {
                legacyMessages.renameTo(enTarget);
            }
        }

        // 2. Load all available .yml files in the languages folder
        languageConfigs.clear();
        File[] files = languagesFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files != null) {
            for (File file : files) {
                String langKey = file.getName().substring(0, file.getName().length() - 4).toLowerCase();
                FileConfiguration config = YamlConfiguration.loadConfiguration(file);

                // Merge defaults from JAR if available
                String resourcePath = "languages/" + langKey + ".yml";
                InputStream defStream = plugin.getResource(resourcePath);
                if (defStream != null) {
                    config.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(defStream, StandardCharsets.UTF_8)));
                }

                languageConfigs.put(langKey, config);
            }
        }

        // Fallback default: Ensure all 16 default languages are loaded even if disk IO failed
        for (String lang : DEFAULT_LANGUAGES) {
            if (!languageConfigs.containsKey(lang)) {
                InputStream in = plugin.getResource("languages/" + lang + ".yml");
                if (in != null) {
                    languageConfigs.put(lang, YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
                }
            }
        }
        plugin.getLogger().info("[Lang] " + languageConfigs.size() + " language packs loaded.");

        // 3. Read server language from config
        this.serverLanguage = matchLanguageCode(plugin.getConfig().getString("language", "en"));
        if (!languageConfigs.containsKey(serverLanguage)) {
            plugin.getLogger().warning("Configured language '" + serverLanguage + "' not found! Defaulting to 'en'.");
            this.serverLanguage = "en";
        }

        if (plugin.getStickerManager() != null) {
            plugin.getStickerManager().precomputeTooltips();
        }
    }

    public void reload() {
        load();
    }

    /**
     * Resolves the active language code for a given sender.
     */
    @NotNull
    public String getEffectiveLanguage(@Nullable CommandSender sender) {
        if (sender instanceof Player) {
            Player player = (Player) sender;
            UUID uuid = player.getUniqueId();

            // 1. Explicit player preference in-memory
            String pref = playerLanguagePreferences.get(uuid);
            if (pref != null && languageConfigs.containsKey(pref)) {
                return pref;
            }

            // 2. Persistent preference from PlayerDataManager
            if (plugin.getPlayerDataManager() != null) {
                String saved = plugin.getPlayerDataManager().getLanguagePreference(uuid);
                if (saved != null) {
                    String matched = matchLanguageCode(saved);
                    if (languageConfigs.containsKey(matched)) {
                        playerLanguagePreferences.put(uuid, matched);
                        return matched;
                    }
                }
            }

            // 3. Auto-detect from Paper Player client locale if configured
            if (plugin.getConfig().getBoolean("per-player-language", true)) {
                try {
                    Locale locale = player.locale();
                    if (locale != null) {
                        String clientLang = matchLanguageCode(locale.getLanguage());
                        if (languageConfigs.containsKey(clientLang)) {
                            return clientLang;
                        }
                    }
                } catch (Throwable ignored) {}
            }
        }

        return serverLanguage;
    }

    @NotNull
    public String getPlayerLanguage(@NotNull Player player) {
        return getEffectiveLanguage(player);
    }

    /**
     * Sets a player's individual language preference.
     */
    public void setPlayerLanguage(@NotNull UUID uuid, @NotNull String langCode) {
        String code = matchLanguageCode(langCode);
        if (languageConfigs.containsKey(code)) {
            playerLanguagePreferences.put(uuid, code);
            if (plugin.getPlayerDataManager() != null) {
                plugin.getPlayerDataManager().setLanguagePreference(uuid, code);
            }
        }
    }

    public void setServerLanguage(@NotNull String langCode) {
        String code = matchLanguageCode(langCode);
        if (languageConfigs.containsKey(code)) {
            this.serverLanguage = code;
            plugin.getConfig().set("language", code);
            plugin.saveConfig();
        }
    }

    @NotNull
    public String getServerLanguage() {
        return serverLanguage;
    }

    @NotNull
    public Set<String> getAvailableLanguages() {
        return Collections.unmodifiableSet(languageConfigs.keySet());
    }

    public boolean hasLanguage(@NotNull String langCode) {
        return languageConfigs.containsKey(matchLanguageCode(langCode));
    }

    /**
     * Retrieves a raw localized string with fallback hierarchy:
     * Player Lang -> Server Default Lang -> English ('en') -> Default String.
     */
    @NotNull
    public String getRawMessage(@Nullable CommandSender sender, @NotNull String path, @Nullable String def) {
        String lang = getEffectiveLanguage(sender);

        // 1. Check target language
        FileConfiguration config = languageConfigs.get(lang);
        if (config != null && config.contains(path)) {
            return Objects.requireNonNull(config.getString(path));
        }

        // 2. Check server default language
        if (!lang.equals(serverLanguage)) {
            FileConfiguration serverConfig = languageConfigs.get(serverLanguage);
            if (serverConfig != null && serverConfig.contains(path)) {
                return Objects.requireNonNull(serverConfig.getString(path));
            }
        }

        // 3. Check English fallback
        if (!"en".equals(lang) && !"en".equals(serverLanguage)) {
            FileConfiguration enConfig = languageConfigs.get("en");
            if (enConfig != null && enConfig.contains(path)) {
                return Objects.requireNonNull(enConfig.getString(path));
            }
        }

        return def != null ? def : path;
    }

    @NotNull
    public String getRawMessage(@Nullable CommandSender sender, @NotNull String path) {
        return getRawMessage(sender, path, path);
    }

    @NotNull
    public String getRawMessageByLang(@NotNull String lang, @NotNull String path, @Nullable String def) {
        String matched = matchLanguageCode(lang);
        FileConfiguration config = languageConfigs.get(matched);
        if (config != null && config.contains(path)) {
            return Objects.requireNonNull(config.getString(path));
        }

        if (!matched.equals(serverLanguage)) {
            FileConfiguration serverConfig = languageConfigs.get(serverLanguage);
            if (serverConfig != null && serverConfig.contains(path)) {
                return Objects.requireNonNull(serverConfig.getString(path));
            }
        }

        if (!"en".equals(matched) && !"en".equals(serverLanguage)) {
            FileConfiguration enConfig = languageConfigs.get("en");
            if (enConfig != null && enConfig.contains(path)) {
                return Objects.requireNonNull(enConfig.getString(path));
            }
        }

        return def != null ? def : path;
    }

    /**
     * Retrieves a list of raw string lines for lore, descriptions, etc.
     */
    @NotNull
    public List<String> getRawList(@Nullable CommandSender sender, @NotNull String path) {
        String lang = getEffectiveLanguage(sender);

        FileConfiguration config = languageConfigs.get(lang);
        if (config != null && config.contains(path)) {
            return config.getStringList(path);
        }

        if (!lang.equals(serverLanguage)) {
            FileConfiguration serverConfig = languageConfigs.get(serverLanguage);
            if (serverConfig != null && serverConfig.contains(path)) {
                return serverConfig.getStringList(path);
            }
        }

        FileConfiguration enConfig = languageConfigs.get("en");
        if (enConfig != null && enConfig.contains(path)) {
            return enConfig.getStringList(path);
        }

        return Collections.emptyList();
    }

    /**
     * Formats and returns a parsed Adventure Component with MiniMessage & placeholders applied.
     */
    @NotNull
    public Component getMessage(@Nullable CommandSender sender, @NotNull String path, @Nullable Map<String, String> placeholders) {
        return getMessage(sender, path, path, placeholders);
    }

    @NotNull
    public Component getMessage(@Nullable CommandSender sender, @NotNull String path, @NotNull String def, @Nullable Map<String, String> placeholders) {
        String raw = getRawMessage(sender, path, def);
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                raw = raw.replace("{" + entry.getKey() + "}", entry.getValue());
                raw = raw.replace("%" + entry.getKey() + "%", entry.getValue());
            }
        }
        Player player = (sender instanceof Player) ? (Player) sender : null;
        raw = com.veba.sticker.util.PlaceholderUtil.resolve(player, raw, plugin);
        return ColorUtil.parse(plugin.getConfigManager().getPrefix() + raw);
    }

    @NotNull
    public Component getMessageWithoutPrefix(@Nullable CommandSender sender, @NotNull String path, @Nullable Map<String, String> placeholders) {
        return getMessageWithoutPrefix(sender, path, path, placeholders);
    }

    @NotNull
    public Component getMessageWithoutPrefix(@Nullable CommandSender sender, @NotNull String path) {
        return getMessageWithoutPrefix(sender, path, path, null);
    }

    @NotNull
    public Component getMessageWithoutPrefix(@Nullable CommandSender sender, @NotNull String path, @NotNull String def, @Nullable Map<String, String> placeholders) {
        String raw = getRawMessage(sender, path, def);
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                raw = raw.replace("{" + entry.getKey() + "}", entry.getValue());
                raw = raw.replace("%" + entry.getKey() + "%", entry.getValue());
            }
        }
        Player player = (sender instanceof Player) ? (Player) sender : null;
        raw = com.veba.sticker.util.PlaceholderUtil.resolve(player, raw, plugin);
        return ColorUtil.parse(raw);
    }

    @NotNull
    public String getBedrockText(@Nullable Player player, @NotNull String path, @NotNull String def, @Nullable Map<String, String> placeholders) {
        String raw = getRawMessage(player, path, def);
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                raw = raw.replace("{" + entry.getKey() + "}", entry.getValue());
                raw = raw.replace("%" + entry.getKey() + "%", entry.getValue());
            }
        }
        raw = com.veba.sticker.util.PlaceholderUtil.resolve(player, raw, plugin);
        return ColorUtil.toLegacy(raw);
    }

    @NotNull
    public String getBedrockText(@Nullable Player player, @NotNull String path, @NotNull String def) {
        return getBedrockText(player, path, def, null);
    }

    @NotNull
    public Component getMessage(@Nullable CommandSender sender, @NotNull String path) {
        return getMessage(sender, path, null);
    }

    @NotNull
    public List<Component> getMessageList(@Nullable CommandSender sender, @NotNull String path, @Nullable Map<String, String> placeholders) {
        List<String> rawList = getRawList(sender, path);
        List<Component> result = new ArrayList<>(rawList.size());
        Player player = (sender instanceof Player) ? (Player) sender : null;
        for (String line : rawList) {
            if (placeholders != null) {
                for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                    line = line.replace("{" + entry.getKey() + "}", entry.getValue());
                    line = line.replace("%" + entry.getKey() + "%", entry.getValue());
                }
            }
            line = com.veba.sticker.util.PlaceholderUtil.resolve(player, line, plugin);
            result.add(ColorUtil.parse(line));
        }
        return result;
    }

    /**
     * Resolves localized category display name.
     * Looks up "categories.<catId>.name" or "categories.<catId>" with fallback to category's configured name.
     */
    @NotNull
    public String getLocalizedCategoryName(@Nullable CommandSender sender, @NotNull String categoryId) {
        String cleanId = categoryId.toLowerCase();
        String pathWithName = "categories." + cleanId + ".name";
        String pathDirect = "categories." + cleanId;

        // Try active language
        String localized = getRawMessage(sender, pathWithName, null);
        if (localized != null && !localized.equals(pathWithName)) {
            return localized;
        }
        localized = getRawMessage(sender, pathDirect, null);
        if (localized != null && !localized.equals(pathDirect)) {
            return localized;
        }

        // Fallback to StickerManager registration
        if (plugin.getStickerManager() != null) {
            com.veba.sticker.model.StickerCategory cat = plugin.getStickerManager().getCategory(cleanId);
            if (cat != null) {
                return cat.getName();
            }
        }
        return categoryId;
    }

    @NotNull
    public String getLocalizedCategoryNameByLang(@NotNull String lang, @NotNull String categoryId) {
        String cleanId = categoryId.toLowerCase();
        String pathWithName = "categories." + cleanId + ".name";
        String pathDirect = "categories." + cleanId;

        String localized = getRawMessageByLang(lang, pathWithName, null);
        if (localized != null && !localized.equals(pathWithName)) {
            return localized;
        }
        localized = getRawMessageByLang(lang, pathDirect, null);
        if (localized != null && !localized.equals(pathDirect)) {
            return localized;
        }

        if (plugin.getStickerManager() != null) {
            com.veba.sticker.model.StickerCategory cat = plugin.getStickerManager().getCategory(cleanId);
            if (cat != null) {
                return cat.getName();
            }
        }
        return categoryId;
    }

    /**
     * Resolves localized category description.
     */
    @NotNull
    public String getLocalizedCategoryDescription(@Nullable CommandSender sender, @NotNull String categoryId) {
        String cleanId = categoryId.toLowerCase();
        String path = "categories." + cleanId + ".description";
        String localized = getRawMessage(sender, path, null);
        if (localized != null && !localized.equals(path)) {
            return localized;
        }
        if (plugin.getStickerManager() != null) {
            com.veba.sticker.model.StickerCategory cat = plugin.getStickerManager().getCategory(cleanId);
            if (cat != null) {
                return cat.getDescription();
            }
        }
        return "";
    }

    /**
     * Resolves localized name for a Sticker or Emoji.
     * Checks "emojis.<id>.name" (if emoji) or "stickers.<id>.name", falling back to item.getName().
     */
    @NotNull
    public String getLocalizedItemName(@Nullable CommandSender sender, @NotNull com.veba.sticker.model.Sticker item) {
        String id = item.getId().toLowerCase();
        String path = item.isEmoji() ? "emojis." + id + ".name" : "stickers." + id + ".name";

        String localized = getRawMessage(sender, path, null);
        if (localized != null && !localized.equals(path)) {
            return localized;
        }

        String directPath = item.isEmoji() ? "emojis." + id : "stickers." + id;
        localized = getRawMessage(sender, directPath, null);
        if (localized != null && !localized.equals(directPath)) {
            return localized;
        }

        return item.getName();
    }

    /**
     * Resolves localized hover-text lines for a Sticker or Emoji.
     */
    @NotNull
    public List<String> getLocalizedHoverText(@Nullable CommandSender sender, @NotNull com.veba.sticker.model.Sticker item) {
        String id = item.getId().toLowerCase();
        String path = item.isEmoji() ? "emojis." + id + ".hover-text" : "stickers." + id + ".hover-text";

        List<String> raw = getRawList(sender, path);
        if (raw != null && !raw.isEmpty()) {
            return raw;
        }

        return item.getHoverText();
    }

    /**
     * Builds the localized ban notice component with formatted {reason} and {time} placeholders.
     */
    @NotNull
    public Component getBannedMessage(@NotNull Player player) {
        PlayerDataManager.BanInfo ban = plugin.getPlayerDataManager() != null
                ? plugin.getPlayerDataManager().getBanInfo(player.getUniqueId())
                : null;
        String reason = ban != null && ban.reason != null && !ban.reason.isEmpty()
                ? ban.reason
                : getRawMessage(player, "ban-default-reason", "Inappropriate usage");
        long rem = ban != null ? ban.getRemainingMinutes() : -1;
        String timeText;
        if (rem > 0) {
            timeText = getRawMessage(player, "ban-time-minutes", "{minutes} minutes")
                    .replace("{minutes}", String.valueOf(rem));
        } else if (rem == -1) {
            timeText = getRawMessage(player, "ban-time-permanent", "Permanent");
        } else {
            timeText = getRawMessage(player, "ban-time-expired", "Expired");
        }
        Map<String, String> ph = new HashMap<>();
        ph.put("reason", reason);
        ph.put("time", timeText);
        return getMessage(player, "banned-message", ph);
    }
}
