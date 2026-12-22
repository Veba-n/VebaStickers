package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.model.StickerCategory;
import com.veba.sticker.model.VisualItemType;
import com.veba.sticker.util.ColorUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class StickerManager {

    private final StickerPlugin plugin;
    private final Map<String, StickerCategory> categories = new LinkedHashMap<>();
    private final Map<String, StickerCategory> stickerCategories = new LinkedHashMap<>();
    private final Map<String, StickerCategory> emojiCategories = new LinkedHashMap<>();
    private final Map<String, Sticker> stickersById = new LinkedHashMap<>();
    private final Map<String, Sticker> stickersByCode = new HashMap<>();
    private final Map<String, Sticker> stickersByUnicode = new HashMap<>();
    private final Map<String, List<Sticker>> stickersByCategory = new HashMap<>();

    // Performance & Tooltip Caches
    private volatile List<Sticker> cachedAllEmojis = Collections.emptyList();
    private volatile List<Sticker> cachedAllStickersOnly = Collections.emptyList();
    private volatile List<Sticker> preSortedAll = Collections.emptyList();
    private volatile List<String> cachedAllStickerCodes = Collections.emptyList();
    private volatile List<String> cachedAllEmojiCodes = Collections.emptyList();
    private volatile List<String> cachedAllStickerIdsAndCodes = Collections.emptyList();
    private volatile List<String> cachedAllEmojiIdsAndCodes = Collections.emptyList();

    public static final Pattern STICKER_CODE_PATTERN = Pattern.compile(":[a-zA-Z0-9_]+:");

    public StickerManager(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
        loadStickers();
    }

    public void loadStickers() {
        categories.clear();
        stickerCategories.clear();
        emojiCategories.clear();
        stickersById.clear();
        stickersByCode.clear();
        stickersByUnicode.clear();
        stickersByCategory.clear();

        // 1. Load stickers.yml (Large Standalone Stickers)
        File stickersFile = new File(plugin.getDataFolder(), "stickers.yml");
        if (!stickersFile.exists()) {
            plugin.saveResource("stickers.yml", false);
        }
        loadFileConfig(stickersFile, VisualItemType.STICKER);

        // 2. Load emojis.yml (Compact Inline Emojis)
        File emojisFile = new File(plugin.getDataFolder(), "emojis.yml");
        if (!emojisFile.exists()) {
            try {
                plugin.saveResource("emojis.yml", false);
            } catch (Exception ignored) {}
        }
        if (emojisFile.exists()) {
            loadFileConfig(emojisFile, VisualItemType.EMOJI);
        }

        // 3. Scan subdirectories (stickers/ and emojis/) for modular packs
        scanDirectory(new File(plugin.getDataFolder(), "stickers"), VisualItemType.STICKER);
        scanDirectory(new File(plugin.getDataFolder(), "emojis"), VisualItemType.EMOJI);

        long emojiCount = stickersById.values().stream().filter(Sticker::isEmoji).count();
        long stickerCount = stickersById.values().stream().filter(Sticker::isSticker).count();

        // Populate pre-sorted and categorized caches
        List<Sticker> emojis = new ArrayList<>();
        List<Sticker> stickersOnly = new ArrayList<>();
        List<String> stickerCodes = new ArrayList<>();
        List<String> emojiCodes = new ArrayList<>();
        List<String> stickerIdsAndCodes = new ArrayList<>();
        List<String> emojiIdsAndCodes = new ArrayList<>();

        for (Sticker s : stickersById.values()) {
            if (s.isEmoji()) {
                emojis.add(s);
                emojiCodes.add(s.getCode());
                emojiIdsAndCodes.add(s.getId());
                emojiIdsAndCodes.add(s.getCode());
            } else {
                stickersOnly.add(s);
                stickerCodes.add(s.getCode());
                stickerIdsAndCodes.add(s.getId());
                stickerIdsAndCodes.add(s.getCode());
            }
        }

        this.cachedAllEmojis = Collections.unmodifiableList(emojis);
        this.cachedAllStickersOnly = Collections.unmodifiableList(stickersOnly);
        this.cachedAllStickerCodes = Collections.unmodifiableList(stickerCodes);
        this.cachedAllEmojiCodes = Collections.unmodifiableList(emojiCodes);
        this.cachedAllStickerIdsAndCodes = Collections.unmodifiableList(stickerIdsAndCodes);
        this.cachedAllEmojiIdsAndCodes = Collections.unmodifiableList(emojiIdsAndCodes);

        List<Sticker> sorted = new ArrayList<>(stickersById.values());
        sorted.sort((a, b) -> {
            if (a.isEmoji() != b.isEmoji()) return a.isEmoji() ? -1 : 1;
            return a.getCode().compareToIgnoreCase(b.getCode());
        });
        this.preSortedAll = Collections.unmodifiableList(sorted);

        precomputeTooltips();

        plugin.getLogger().info("Loaded " + categories.size() + " categories, " + stickerCount + " stickers and " + emojiCount + " emojis successfully!");
        updateAllPlayersChatCompletions();
    }

    private void scanDirectory(File dir, VisualItemType defaultType) {
        if (dir.exists() && dir.isDirectory()) {
            File[] files = dir.listFiles((d, name) -> name.endsWith(".yml") || name.endsWith(".yaml"));
            if (files != null) {
                for (File f : files) {
                    loadFileConfig(f, defaultType);
                }
            }
        }
    }

    private void loadFileConfig(File file, VisualItemType defaultType) {
        if (!file.exists()) return;
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);

        // Load Categories
        ConfigurationSection categoriesSection = config.getConfigurationSection("categories");
        if (categoriesSection != null) {
            for (String key : categoriesSection.getKeys(false)) {
                ConfigurationSection sec = categoriesSection.getConfigurationSection(key);
                if (sec == null) continue;

                String name = sec.getString("name", key);
                String iconName = sec.getString("icon", defaultType == VisualItemType.EMOJI ? "PLAYER_HEAD" : "BOOK");
                Material icon = Material.matchMaterial(iconName);
                if (icon == null) icon = Material.BOOK;

                String headTexture = sec.getString("head-texture");
                String description = sec.getString("description", "");
                String permission = sec.getString("permission");
                double price = sec.getDouble("price", 0.0);
                String currency = sec.getString("currency", "VAULT");

                StickerCategory category = new StickerCategory(key, name, icon, headTexture, description, permission, price, currency, defaultType);
                categories.put(key.toLowerCase(), category);
                if (defaultType == VisualItemType.EMOJI) {
                    emojiCategories.put(key.toLowerCase(), category);
                } else {
                    stickerCategories.put(key.toLowerCase(), category);
                }
                stickersByCategory.putIfAbsent(key.toLowerCase(), new ArrayList<>());
            }
        }

        // Determine if section is named "stickers" or "emojis"
        ConfigurationSection itemsSection = config.getConfigurationSection("emojis");
        VisualItemType sectionType = VisualItemType.EMOJI;
        if (itemsSection == null) {
            itemsSection = config.getConfigurationSection("stickers");
            sectionType = defaultType;
        }

        if (itemsSection != null) {
            for (String key : itemsSection.getKeys(false)) {
                ConfigurationSection sec = itemsSection.getConfigurationSection(key);
                if (sec == null) continue;

                String name = sec.getString("name", key);
                String code = sec.getString("code", ":" + key + ":");
                String unicode = sec.getString("unicode", "");
                String largeUnicode = sec.getString("large-unicode", unicode);
                String category = sec.getString("category", "default").toLowerCase();
                String permission = sec.getString("permission");

                String matName = sec.getString("icon-material", "PAPER");
                Material iconMat = Material.matchMaterial(matName);
                if (iconMat == null) iconMat = Material.PAPER;

                int cmd = sec.getInt("custom-model-data", 0);
                if (cmd == 0 && !unicode.isEmpty()) {
                    cmd = (int) unicode.charAt(0);
                }

                List<String> hoverText = sec.getStringList("hover-text");
                int padding = sec.getInt("newline-padding", sectionType == VisualItemType.EMOJI ? 0 : 3);
                double price = sec.getDouble("price", 0.0);
                String currency = sec.getString("currency", "VAULT");

                // Advanced Emoji fields
                String fallbackChar = sec.getString("fallback-char", "");
                int fontHeight = sec.getInt("font-height", sectionType == VisualItemType.EMOJI ? 9 : 56);
                int fontAscent = sec.getInt("font-ascent", 7);
                boolean inCommands = sec.getBoolean("allow-in-commands", true);
                boolean onSigns = sec.getBoolean("allow-on-signs", true);
                boolean onAnvils = sec.getBoolean("allow-on-anvils", true);
                boolean inBooks = sec.getBoolean("allow-in-books", true);

                Sticker item = new Sticker(key, name, code, unicode, largeUnicode, category, permission, iconMat, cmd,
                        hoverText, padding, price, currency, sectionType, fallbackChar, fontHeight, fontAscent,
                        inCommands, onSigns, onAnvils, inBooks);

                stickersById.put(key.toLowerCase(), item);
                stickersByCode.put(code.toLowerCase(), item);
                if (!unicode.isEmpty()) {
                    stickersByUnicode.put(unicode, item);
                }
                if (!largeUnicode.isEmpty()) {
                    stickersByUnicode.put(largeUnicode, item);
                }

                stickersByCategory.computeIfAbsent(category, k -> new ArrayList<>()).add(item);
            }
        }
    }

    @NotNull
    public Collection<StickerCategory> getCategories() {
        return Collections.unmodifiableCollection(categories.values());
    }

    /**
     * Returns only categories that contain actual standalone stickers.
     */
    @NotNull
    public List<StickerCategory> getStickerCategories() {
        return stickerCategories.values().stream()
                .filter(cat -> stickersByCategory.getOrDefault(cat.getId().toLowerCase(), Collections.emptyList()).stream().anyMatch(Sticker::isSticker))
                .collect(Collectors.toList());
    }

    /**
     * Returns only categories that contain actual emojis.
     */
    @NotNull
    public List<StickerCategory> getEmojiCategories() {
        return emojiCategories.values().stream()
                .filter(cat -> stickersByCategory.getOrDefault(cat.getId().toLowerCase(), Collections.emptyList()).stream().anyMatch(Sticker::isEmoji))
                .collect(Collectors.toList());
    }

    @Nullable
    public StickerCategory getCategory(@NotNull String id) {
        String key = id.toLowerCase();
        StickerCategory cat = categories.get(key);
        if (cat != null) return cat;
        cat = stickerCategories.get(key);
        if (cat != null) return cat;
        return emojiCategories.get(key);
    }

    @Nullable
    public StickerCategory getStickerCategory(@NotNull String id) {
        return stickerCategories.get(id.toLowerCase());
    }

    @Nullable
    public StickerCategory getEmojiCategory(@NotNull String id) {
        return emojiCategories.get(id.toLowerCase());
    }

    /**
     * Normalizes a chat code or sticker/emoji input.
     * Examples:
     * - "smile"   -> ":smile:"
     * - ":smile"  -> ":smile:"
     * - "smile:"  -> ":smile:"
     * - ":smile:" -> ":smile:"
     * - "f"       -> ":f:"
     */
    @NotNull
    public static String normalizeCode(@Nullable String input) {
        if (input == null) return "";
        String s = input.trim().toLowerCase();
        if (s.isEmpty() || s.equals(":")) return s;
        if (!s.startsWith(":")) {
            s = ":" + s;
        }
        if (!s.endsWith(":")) {
            s = s + ":";
        }
        return s;
    }

    /**
     * Resolves an emoji by exact ID, exact code, or colon-normalized code.
     */
    @Nullable
    public Sticker resolveEmoji(@Nullable String input) {
        if (input == null) return null;
        String raw = input.trim().toLowerCase();
        if (raw.isEmpty()) return null;

        // 1. Direct ID lookup
        Sticker s = stickersById.get(raw);
        if (s != null && s.isEmoji()) return s;

        // 2. Direct code lookup
        s = stickersByCode.get(raw);
        if (s != null && s.isEmoji()) return s;

        // 3. Normalized code lookup (:code:)
        String norm = normalizeCode(raw);
        s = stickersByCode.get(norm);
        if (s != null && s.isEmoji()) return s;

        return null;
    }

    /**
     * Resolves a sticker by exact ID, exact code, or colon-normalized code.
     */
    @Nullable
    public Sticker resolveSticker(@Nullable String input) {
        if (input == null) return null;
        String raw = input.trim().toLowerCase();
        if (raw.isEmpty()) return null;

        // 1. Direct ID lookup
        Sticker s = stickersById.get(raw);
        if (s != null && s.isSticker()) return s;

        // 2. Direct code lookup
        s = stickersByCode.get(raw);
        if (s != null && s.isSticker()) return s;

        // 3. Normalized code lookup (:code:)
        String norm = normalizeCode(raw);
        s = stickersByCode.get(norm);
        if (s != null && s.isSticker()) return s;

        return null;
    }

    @NotNull
    public Collection<Sticker> getAllStickers() {
        return Collections.unmodifiableCollection(stickersById.values());
    }

    @NotNull
    public List<Sticker> getAllEmojis() {
        return cachedAllEmojis;
    }

    @NotNull
    public List<Sticker> getAllStickersOnly() {
        return cachedAllStickersOnly;
    }

    @NotNull
    public List<Sticker> getPreSortedAll() {
        return preSortedAll;
    }

    @NotNull
    public List<String> getCachedAllStickerCodes() {
        return cachedAllStickerCodes;
    }

    @NotNull
    public List<String> getCachedAllEmojiCodes() {
        return cachedAllEmojiCodes;
    }

    @NotNull
    public List<String> getCachedAllStickerIdsAndCodes() {
        return cachedAllStickerIdsAndCodes;
    }

    @NotNull
    public List<String> getCachedAllEmojiIdsAndCodes() {
        return cachedAllEmojiIdsAndCodes;
    }

    public void precomputeTooltips() {
        Set<String> langs = new HashSet<>();
        langs.add("default");
        if (plugin.getLanguageManager() != null) {
            langs.addAll(plugin.getLanguageManager().getAvailableLanguages());
        }

        for (Sticker item : stickersById.values()) {
            item.clearCachedTabTooltips();
            String visual = item.isEmoji()
                    ? (item.getFallbackChar().isEmpty() ? "" : item.getFallbackChar() + " ")
                    : (item.getLargeUnicode().isEmpty() ? "" : item.getLargeUnicode() + " ");

            for (String lang : langs) {
                String catName;
                if ("default".equals(lang) || plugin.getLanguageManager() == null) {
                    catName = item.getCategory();
                } else {
                    catName = plugin.getLanguageManager().getLocalizedCategoryNameByLang(lang, item.getCategory());
                }

                Component tooltip = ColorUtil.parse(
                        "<gold>" + visual + "<b>" + item.getName() + "</b></gold> " +
                        "<dark_gray>|</dark_gray> <aqua>" + item.getCode() + "</aqua> " +
                        "<dark_gray>|</dark_gray> <gray>" + catName + "</gray>"
                );
                item.setCachedTabTooltip(lang, tooltip);
            }
        }
    }

    @Nullable
    public Sticker getStickerById(@NotNull String id) {
        return stickersById.get(id.toLowerCase());
    }

    @Nullable
    public Sticker getStickerByCode(@NotNull String code) {
        return stickersByCode.get(code.toLowerCase());
    }

    @Nullable
    public Sticker getEmojiByCode(@NotNull String code) {
        Sticker s = stickersByCode.get(code.toLowerCase());
        return (s != null && s.isEmoji()) ? s : null;
    }

    public boolean isEmoji(@NotNull String code) {
        Sticker s = stickersByCode.get(code.toLowerCase());
        return s != null && s.isEmoji();
    }

    public boolean isSticker(@NotNull String code) {
        Sticker s = stickersByCode.get(code.toLowerCase());
        return s != null && s.isSticker();
    }

    @Nullable
    public Sticker getStickerByUnicode(@NotNull String unicode) {
        return stickersByUnicode.get(unicode);
    }

    @NotNull
    public List<Sticker> getStickersByCategory(@NotNull String categoryId) {
        return stickersByCategory.getOrDefault(categoryId.toLowerCase(), Collections.emptyList());
    }

    /**
     * Returns only standalone stickers belonging to the specified category.
     */
    @NotNull
    public List<Sticker> getStickersOnlyByCategory(@NotNull String categoryId) {
        return stickersByCategory.getOrDefault(categoryId.toLowerCase(), Collections.emptyList())
                .stream()
                .filter(Sticker::isSticker)
                .collect(Collectors.toList());
    }

    /**
     * Returns only compact emojis belonging to the specified category.
     */
    @NotNull
    public List<Sticker> getEmojisByCategory(@NotNull String categoryId) {
        return stickersByCategory.getOrDefault(categoryId.toLowerCase(), Collections.emptyList())
                .stream()
                .filter(Sticker::isEmoji)
                .collect(Collectors.toList());
    }

    /**
     * Searches for matching sticker/emoji codes for tab completion.
     */
    @NotNull
    public List<String> getMatchingCodes(@NotNull String prefix) {
        List<String> matches = new ArrayList<>();
        String lower = prefix.toLowerCase();
        for (String code : stickersByCode.keySet()) {
            if (code.startsWith(lower)) {
                matches.add(code);
            }
        }
        return matches;
    }

    /**
     * Searches for matching stickers or emojis by query against id, name, code, description or category.
     */
    @NotNull
    public List<Sticker> searchStickers(@NotNull String query) {
        String q = query.toLowerCase().trim();
        if (q.startsWith(":")) q = q.substring(1);
        if (q.endsWith(":")) q = q.substring(0, q.length() - 1);
        if (q.isEmpty()) return new ArrayList<>(getAllStickers());

        List<Sticker> results = new ArrayList<>();
        for (Sticker s : getAllStickers()) {
            boolean matched = s.getId().toLowerCase().contains(q)
                    || s.getName().toLowerCase().contains(q)
                    || s.getCode().toLowerCase().contains(q)
                    || s.getCategory().toLowerCase().contains(q);

            if (!matched && s.getHoverText() != null) {
                for (String line : s.getHoverText()) {
                    if (line != null && line.toLowerCase().contains(q)) {
                        matched = true;
                        break;
                    }
                }
            }

            if (matched) {
                results.add(s);
            }
        }
        return results;
    }

    /**
     * Searches only standalone stickers.
     */
    @NotNull
    public List<Sticker> searchStickersOnly(@NotNull String query) {
        return searchStickers(query).stream()
                .filter(Sticker::isSticker)
                .collect(Collectors.toList());
    }

    /**
     * Searches only compact emojis.
     */
    @NotNull
    public List<Sticker> searchEmojisOnly(@NotNull String query) {
        return searchStickers(query).stream()
                .filter(Sticker::isEmoji)
                .collect(Collectors.toList());
    }

    /**
     * Updates native Vanilla Minecraft 1.19.1+ and Paper chat completions for a specific player.
     * When the player opens the chat box and types ':', Minecraft's client UI natively displays
     * the auto-completion list without lag.
     */
    public void updatePlayerChatCompletions(@NotNull Player player) {
        if (!plugin.getConfigManager().isInlineStickersEnabled() || !plugin.getConfigManager().isTabCompletionEnabled()) {
            try {
                player.setCustomChatCompletions(Collections.emptyList());
            } catch (Throwable ignored) {}
            return;
        }

        Set<String> codes = new LinkedHashSet<>();
        for (Sticker item : getAllStickers()) {
            if (plugin.getPermissionManager().canUseSticker(player, item)) {
                codes.add(item.getCode());
            }
        }

        try {
            player.setCustomChatCompletions(codes);
        } catch (Throwable ignored) {}
    }

    /**
     * Updates native chat completions for all online players.
     */
    public void updateAllPlayersChatCompletions() {
        try {
            if (Bukkit.getServer() == null) return;
            for (Player p : Bukkit.getOnlinePlayers()) {
                updatePlayerChatCompletions(p);
            }
        } catch (Throwable ignored) {}
    }
}
