package com.veba.sticker.manager;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.model.VisualItemType;
import com.veba.sticker.util.ImageProcessor;
import com.veba.sticker.util.SchedulerUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Comprehensive Pack & Migration Importer for VebaStickers 2.0.0.
 * Supports:
 * - ItemsAdder (font_images, contents/<ns>/configs/*.yml, resourcepack textures)
 * - Oraxen (glyphs/*.yml, pack/textures, placeholders, rows/columns)
 * - Nexo (glyphs/*.yml, pack/textures, pack/assets)
 * - Vanilla / Custom Resource Packs (assets/<ns>/font/*.json)
 * - Remote ZIP URLs, Google Drive links, local ZIPs, local folders, and auto-detected server plugins
 * - Animated .mcmeta sprite-sheet primary-frame extraction & bitmap grid slicing
 * - Smart classification (--as auto|emoji|sticker)
 * - Conflict-free PUA Unicode & CustomModelData allocation
 * - Dry-run preview (--dry-run), duplicate protection (--overwrite), and timestamped Backup / Rollback
 */
public class PackImportManager {

    private final @Nullable StickerPlugin plugin;
    private final File dataFolder;
    private final Logger logger;

    private static final Pattern GOOGLE_DRIVE_PATTERN = Pattern.compile("drive\\.google\\.com/(?:file/d/|open\\?id=|uc\\?id=)([a-zA-Z0-9_-]+)");
    private static final Pattern GOOGLE_CONFIRM_PATTERN = Pattern.compile("confirm=([0-9A-Za-z_\\-]+)");
    private static final Pattern VALID_CODE_PATTERN = Pattern.compile("^:[a-z0-9_]+:$");
    private static final int MAX_REDIRECTS = 8;
    private static final int MAX_SHEET_CELLS = 512;

    public enum ImportSourceType {
        AUTO("Auto"),
        ITEMSADDER("ItemsAdder"),
        ORAXEN("Oraxen"),
        NEXO("Nexo"),
        RESOURCE_PACK("ResourcePack"),
        GENERIC_ARCHIVE("Archive");

        private final String displayName;

        ImportSourceType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        @NotNull
        public static ImportSourceType fromString(@Nullable String raw) {
            if (raw == null || raw.trim().isEmpty()) return AUTO;
            String clean = raw.trim().toLowerCase(Locale.ROOT);
            switch (clean) {
                case "ia":
                case "itemsadder":
                case "items_adder":
                    return ITEMSADDER;
                case "orx":
                case "oraxen":
                    return ORAXEN;
                case "nexo":
                case "nx":
                    return NEXO;
                case "rp":
                case "resourcepack":
                case "resource_pack":
                case "vanilla":
                    return RESOURCE_PACK;
                case "zip":
                case "folder":
                case "archive":
                case "generic":
                    return GENERIC_ARCHIVE;
                default:
                    return AUTO;
            }
        }
    }

    public enum ImportTargetMode {
        AUTO,
        EMOJI,
        STICKER;

        @NotNull
        public static ImportTargetMode fromString(@Nullable String raw) {
            if (raw == null || raw.trim().isEmpty()) return AUTO;
            String clean = raw.trim().toLowerCase(Locale.ROOT);
            if (clean.startsWith("emoji")) return EMOJI;
            if (clean.startsWith("sticker")) return STICKER;
            return AUTO;
        }
    }

    public static class ImportOptions {
        public String rawSource = "auto";
        public ImportSourceType sourceType = ImportSourceType.AUTO;
        public ImportTargetMode targetMode = ImportTargetMode.AUTO;
        public @Nullable String categoryId;
        public @Nullable String permission;
        public @Nullable String categoryDisplayName;
        public boolean dryRun = false;
        public boolean overwrite = false;
    }

    public static class ImportedItemPreview {
        public final String id;
        public final String code;
        public final String targetType;
        public final String category;
        public final String sourceFormat;
        public final String sourceDetail;
        public final boolean animatedMcmeta;
        public final String status;

        public ImportedItemPreview(String id, String code, String targetType, String category,
                                   String sourceFormat, String sourceDetail, boolean animatedMcmeta, String status) {
            this.id = id;
            this.code = code;
            this.targetType = targetType;
            this.category = category;
            this.sourceFormat = sourceFormat;
            this.sourceDetail = sourceDetail;
            this.animatedMcmeta = animatedMcmeta;
            this.status = status;
        }
    }

    public static class DetectedPluginSource {
        public final ImportSourceType type;
        public final File rootDir;
        public final String label;
        public final int yamlFilesCount;
        public final int estimatedEntriesCount;
        public final int textureFilesCount;

        public DetectedPluginSource(ImportSourceType type, File rootDir, String label,
                                    int yamlFilesCount, int estimatedEntriesCount, int textureFilesCount) {
            this.type = type;
            this.rootDir = rootDir;
            this.label = label;
            this.yamlFilesCount = yamlFilesCount;
            this.estimatedEntriesCount = estimatedEntriesCount;
            this.textureFilesCount = textureFilesCount;
        }
    }

    public static class ImportBackupInfo {
        public final String backupId;
        public final long timestamp;
        public final String source;
        public final String sourceType;
        public final int importedCount;
        public final File directory;

        public ImportBackupInfo(String backupId, long timestamp, String source, String sourceType,
                                int importedCount, File directory) {
            this.backupId = backupId;
            this.timestamp = timestamp;
            this.source = source;
            this.sourceType = sourceType;
            this.importedCount = importedCount;
            this.directory = directory;
        }
    }

    public static class ImportResult {
        public final boolean success;
        public final int importedCount;
        public final String category;
        public final String errorMessage;
        public final long elapsedTimeMs;

        // Extended V2 migration metadata
        public final ImportSourceType detectedSourceType;
        public final int stickerCount;
        public final int emojiCount;
        public final int skippedCount;
        public final int missingTextureCount;
        public final int animatedMcmetaCount;
        public final boolean dryRun;
        public final @Nullable String backupId;
        public final @Nullable String emojiCategory;
        public final List<String> warnings;
        public final List<ImportedItemPreview> previews;

        public ImportResult(boolean success, int importedCount, String category, String errorMessage, long elapsedTimeMs) {
            this(success, importedCount, category, errorMessage, elapsedTimeMs,
                    ImportSourceType.GENERIC_ARCHIVE, importedCount, 0, 0, 0, 0,
                    false, null, null, Collections.emptyList(), Collections.emptyList());
        }

        public ImportResult(boolean success, int importedCount, String category, @Nullable String errorMessage, long elapsedTimeMs,
                            ImportSourceType detectedSourceType, int stickerCount, int emojiCount, int skippedCount,
                            int missingTextureCount, int animatedMcmetaCount, boolean dryRun,
                            @Nullable String backupId, @Nullable String emojiCategory,
                            @NotNull List<String> warnings, @NotNull List<ImportedItemPreview> previews) {
            this.success = success;
            this.importedCount = importedCount;
            this.category = category;
            this.errorMessage = errorMessage;
            this.elapsedTimeMs = elapsedTimeMs;
            this.detectedSourceType = detectedSourceType != null ? detectedSourceType : ImportSourceType.AUTO;
            this.stickerCount = stickerCount;
            this.emojiCount = emojiCount;
            this.skippedCount = skippedCount;
            this.missingTextureCount = missingTextureCount;
            this.animatedMcmetaCount = animatedMcmetaCount;
            this.dryRun = dryRun;
            this.backupId = backupId;
            this.emojiCategory = emojiCategory;
            this.warnings = Collections.unmodifiableList(new ArrayList<>(warnings));
            this.previews = Collections.unmodifiableList(new ArrayList<>(previews));
        }
    }

    private static class ParsedGlyphEntry {
        String rawId;
        String code;
        @Nullable String displayName;
        @Nullable String textureRef;
        @Nullable File resolvedTextureFile;
        @Nullable File mcmetaFile;
        @Nullable String yamlNamespace;
        @Nullable String sourceCategoryHint;
        @Nullable String permission;
        int fontHeight = 0;
        int fontAscent = Integer.MIN_VALUE;
        int rows = 1;
        int cols = 1;
        boolean explicitEmojiHint = false;
        boolean explicitStickerHint = false;
        boolean animatedHint = false;
        String sourceFormat = "RawImage";
        @Nullable BufferedImage preSlicedImage;
        List<String> placeholders = new ArrayList<>();
    }

    public PackImportManager(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
        this.dataFolder = plugin.getDataFolder();
        this.logger = plugin.getLogger();
        ensureImportsDirectory();
    }

    /**
     * Standalone constructor for offline unit testing without a live Bukkit server.
     */
    public PackImportManager(@NotNull File dataFolder, @Nullable Logger logger) {
        this.plugin = null;
        this.dataFolder = dataFolder;
        this.logger = logger != null ? logger : Logger.getLogger("PackImportManager");
        ensureImportsDirectory();
    }

    private void ensureImportsDirectory() {
        File importsDir = getImportsDirectory();
        if (!importsDir.exists()) {
            importsDir.mkdirs();
        }
    }

    @NotNull
    public File getImportsDirectory() {
        return new File(dataFolder, "imports");
    }

    @NotNull
    public File getBackupsDirectory() {
        return new File(dataFolder, "import_backups");
    }

    // =========================================================================
    // BACKWARD-COMPATIBLE ASYNC ENTRY POINTS
    // =========================================================================

    @NotNull
    public CompletableFuture<ImportResult> importPackAsync(@NotNull String rawUrl, @NotNull String categoryId,
                                                           @Nullable String permission, @Nullable String categoryName) {
        ImportOptions opts = new ImportOptions();
        opts.rawSource = rawUrl;
        opts.categoryId = categoryId;
        opts.permission = permission;
        opts.categoryDisplayName = categoryName;
        opts.targetMode = ImportTargetMode.STICKER;
        return importAdvancedAsync(opts);
    }

    @NotNull
    public CompletableFuture<ImportResult> importEmojisAsync(@NotNull String rawUrl, @NotNull String categoryId,
                                                             @Nullable String permission, @Nullable String categoryName) {
        ImportOptions opts = new ImportOptions();
        opts.rawSource = rawUrl;
        opts.categoryId = categoryId;
        opts.permission = permission;
        opts.categoryDisplayName = categoryName;
        opts.targetMode = ImportTargetMode.EMOJI;
        return importAdvancedAsync(opts);
    }

    /**
     * Comprehensive asynchronous import & migration pipeline.
     */
    @NotNull
    public CompletableFuture<ImportResult> importAdvancedAsync(@NotNull ImportOptions options) {
        return CompletableFuture.supplyAsync(() -> importAdvancedSync(options));
    }

    @NotNull
    public ImportResult importAdvancedSync(@NotNull ImportOptions options) {
        long startTime = System.currentTimeMillis();
        List<Path> tempDirs = new ArrayList<>();
        List<File> tempFiles = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<ImportedItemPreview> previews = new ArrayList<>();

        String rawSource = options.rawSource != null ? options.rawSource.trim() : "auto";
        String requestedCategory = (options.categoryId != null && !options.categoryId.trim().isEmpty())
                ? options.categoryId.trim() : "auto";

        try {
            // 1. Resolve source roots
            List<ResolvedSource> sources = resolveSources(rawSource, options.sourceType, tempDirs, tempFiles);
            if (sources.isEmpty()) {
                return new ImportResult(false, 0, requestedCategory,
                        "No valid import source found for '" + rawSource + "' (checked plugins, imports/, local paths, and URLs).",
                        System.currentTimeMillis() - startTime, options.sourceType, 0, 0, 0, 0, 0,
                        options.dryRun, null, null, warnings, previews);
            }

            // 2. Parse all entries across resolved source(s)
            List<ParsedGlyphEntry> parsedEntries = new ArrayList<>();
            ImportSourceType primaryDetectedType = sources.size() > 1 ? ImportSourceType.AUTO : sources.get(0).type;

            for (ResolvedSource src : sources) {
                logger.info("[PackImporter] Scanning source (" + src.type.getDisplayName() + "): " + src.rootDir.getAbsolutePath());
                List<ParsedGlyphEntry> srcEntries = parseSourceDirectory(src.rootDir, src.type, warnings);
                parsedEntries.addAll(srcEntries);
            }

            if (parsedEntries.isEmpty()) {
                return new ImportResult(false, 0, requestedCategory,
                        "No importable ItemsAdder/Oraxen/Nexo glyphs, font definitions, or PNG textures found in source!",
                        System.currentTimeMillis() - startTime, primaryDetectedType, 0, 0, 0, 0, 0,
                        options.dryRun, null, null, warnings, previews);
            }

            // 3. Load current stickers.yml & emojis.yml state for conflict & PUA/CMD tracking
            File stickersFile = new File(dataFolder, "stickers.yml");
            File emojisFile = new File(dataFolder, "emojis.yml");
            FileConfiguration stickersConfig = loadOrCreateYaml(stickersFile, "stickers.yml", "stickers");
            FileConfiguration emojisConfig = loadOrCreateYaml(emojisFile, "emojis.yml", "emojis");

            Set<Integer> usedCodepoints = collectUsedCodepoints(stickersConfig, emojisConfig);
            Set<Integer> usedCmds = collectUsedCmds(stickersConfig);
            Set<String> existingStickerIds = getSectionKeysLower(stickersConfig, "stickers");
            Set<String> existingEmojiIds = getSectionKeysLower(emojisConfig, "emojis");
            Map<String, String> codeOwnerMap = collectExistingCodes(stickersConfig, emojisConfig);

            // 4. Resolve textures, extract .mcmeta frames or slice multi-glyph grids, deduplicate, and classify (--as auto|emoji|sticker)
            List<PreparedItem> preparedItems = new ArrayList<>();
            Set<String> seenBatchIds = new HashSet<>();
            int missingTextureCount = 0;
            int animatedMcmetaCount = 0;
            int skippedCount = 0;
            int fallbackCounter = 0;

            for (ParsedGlyphEntry entry : parsedEntries) {
                String baseCleanId = sanitizeId(entry.rawId);
                if (baseCleanId.isEmpty()) {
                    baseCleanId = "item_" + (++fallbackCounter);
                }

                String detail = entry.textureRef != null ? entry.textureRef : baseCleanId;
                boolean isAnimated = entry.animatedHint;

                if (entry.preSlicedImage != null) {
                    if (!seenBatchIds.add(baseCleanId)) {
                        warnings.add("Duplicate ID in source skipped: " + baseCleanId + " (" + entry.sourceFormat + ")");
                        continue;
                    }
                    prepareSingleItem(baseCleanId, entry, entry.preSlicedImage, isAnimated, detail,
                            requestedCategory, options, existingStickerIds, existingEmojiIds,
                            previews, preparedItems);
                    if (isItemSkipped(baseCleanId, existingStickerIds, existingEmojiIds, options.overwrite)) {
                        skippedCount++;
                    }
                    continue;
                }

                File texFile = entry.resolvedTextureFile;
                if (texFile == null || !texFile.exists()) {
                    if (seenBatchIds.add(baseCleanId)) {
                        missingTextureCount++;
                        previews.add(new ImportedItemPreview(baseCleanId, ":" + baseCleanId + ":", "UNKNOWN",
                                requestedCategory, entry.sourceFormat, detail, false, "MISSING_TEXTURE"));
                        warnings.add("Missing texture for '" + baseCleanId + "': " + detail);
                    }
                    continue;
                }

                detail = texFile.getName();
                BufferedImage rawImg = ImageIO.read(texFile);
                if (rawImg == null) {
                    if (seenBatchIds.add(baseCleanId)) {
                        missingTextureCount++;
                        previews.add(new ImportedItemPreview(baseCleanId, ":" + baseCleanId + ":", "UNKNOWN",
                                requestedCategory, entry.sourceFormat, detail, false, "MISSING_TEXTURE"));
                        warnings.add("Unreadable image for '" + baseCleanId + "': " + texFile.getAbsolutePath());
                    }
                    continue;
                }

                File mcmeta = entry.mcmetaFile != null ? entry.mcmetaFile : findMcmetaSibling(texFile);
                ImageProcessor.McmetaInfo mcmetaInfo = ImageProcessor.parseMcmeta(mcmeta);
                if (mcmetaInfo != null && mcmetaInfo.animated) {
                    isAnimated = true;
                }

                boolean isBitmapGrid = !isAnimated && (entry.cols > 1 || entry.rows > 1);
                if (isBitmapGrid) {
                    List<BufferedImage> cells = ImageProcessor.sliceBitmapGrid(rawImg, entry.rows, entry.cols);
                    int cellCap = Math.min(cells.size(), MAX_SHEET_CELLS);
                    for (int idx = 0; idx < cellCap; idx++) {
                        BufferedImage cell = cells.get(idx);
                        if (!ImageProcessor.hasVisiblePixels(cell)) continue;
                        int r = idx / entry.cols;
                        int c = idx % entry.cols;

                        String cellRawCode = (idx < entry.placeholders.size()) ? entry.placeholders.get(idx) : null;
                        String cellId = null;
                        if (cellRawCode != null && !cellRawCode.trim().isEmpty()) {
                            cellId = sanitizeId(cellRawCode);
                        }
                        if (cellId == null || cellId.isEmpty()) {
                            cellId = baseCleanId + "_r" + r + "_c" + c;
                        }
                        if (!seenBatchIds.add(cellId)) {
                            warnings.add("Duplicate ID in source skipped: " + cellId + " (" + entry.sourceFormat + ")");
                            continue;
                        }

                        ParsedGlyphEntry cellEntry = cloneEntryForCell(entry, cellId, cellRawCode, detail + "[" + r + "," + c + "]");
                        prepareSingleItem(cellId, cellEntry, cell, false, detail + "[" + r + "," + c + "]",
                                requestedCategory, options, existingStickerIds, existingEmojiIds,
                                previews, preparedItems);
                        if (isItemSkipped(cellId, existingStickerIds, existingEmojiIds, options.overwrite)) {
                            skippedCount++;
                        }
                    }
                    continue;
                }

                if (!seenBatchIds.add(baseCleanId)) {
                    warnings.add("Duplicate ID in source skipped: " + baseCleanId + " (" + entry.sourceFormat + ")");
                    continue;
                }

                BufferedImage primaryImage;
                if (isAnimated) {
                    primaryImage = ImageProcessor.extractPrimaryFrame(rawImg, mcmeta, entry.rows);
                    animatedMcmetaCount++;
                } else {
                    primaryImage = rawImg;
                }

                prepareSingleItem(baseCleanId, entry, primaryImage, isAnimated, detail,
                        requestedCategory, options, existingStickerIds, existingEmojiIds,
                        previews, preparedItems);
                if (isItemSkipped(baseCleanId, existingStickerIds, existingEmojiIds, options.overwrite)) {
                    skippedCount++;
                }
            }

            // 6. Determine disjoint categories for stickers vs emojis
            String baseCategory = resolveBaseCategory(requestedCategory, primaryDetectedType, sources);
            long plannedStickers = preparedItems.stream().filter(p -> p.type == VisualItemType.STICKER).count();
            long plannedEmojis = preparedItems.stream().filter(p -> p.type == VisualItemType.EMOJI).count();

            String stickerCat = baseCategory;
            String emojiCat = baseCategory;

            if (plannedStickers > 0 && plannedEmojis > 0) {
                emojiCat = baseCategory + "_emojis";
            }
            if (plannedStickers > 0 && emojisConfig.contains("categories." + stickerCat)) {
                stickerCat = baseCategory + "_stickers";
            }
            if (plannedEmojis > 0 && stickersConfig.contains("categories." + emojiCat)) {
                emojiCat = baseCategory + "_emojis";
            }

            // Assign final codes, categories, and preview entries
            for (PreparedItem prep : preparedItems) {
                prep.targetCategory = (prep.type == VisualItemType.EMOJI) ? emojiCat : stickerCat;
                prep.code = resolveUniqueCode(prep.entry.code, prep.id, codeOwnerMap, options.overwrite);
                String status = prep.overwrite ? "OVERWRITE" : "NEW";
                previews.add(new ImportedItemPreview(prep.id, prep.code, prep.type.name(), prep.targetCategory,
                        prep.entry.sourceFormat, prep.detail, prep.animated, status));
            }

            // If dry-run, return preview immediately without touching disk
            if (options.dryRun) {
                String summaryCat = plannedStickers > 0 ? stickerCat : emojiCat;
                return new ImportResult(true, preparedItems.size(), summaryCat, null,
                        System.currentTimeMillis() - startTime, primaryDetectedType,
                        (int) plannedStickers, (int) plannedEmojis, skippedCount, missingTextureCount,
                        animatedMcmetaCount, true, null, plannedEmojis > 0 ? emojiCat : null,
                        warnings, previews);
            }

            if (preparedItems.isEmpty()) {
                String reason = skippedCount > 0
                        ? "All " + skippedCount + " matching entries already exist (use --overwrite to update them)."
                        : "No valid items could be prepared (missing textures: " + missingTextureCount + ").";
                return new ImportResult(false, 0, baseCategory, reason, System.currentTimeMillis() - startTime,
                        primaryDetectedType, 0, 0, skippedCount, missingTextureCount, animatedMcmetaCount,
                        false, null, null, warnings, previews);
            }

            // 7. Create Backup Snapshot before writing
            File packDir = new File(dataFolder, "resource_pack");
            File itemTexturesDir = new File(packDir, "assets/minecraft/textures/item/stickers");
            File emojiTexturesDir = new File(packDir, "assets/minecraft/textures/font/emojis");
            File itemModelsDir = new File(packDir, "assets/minecraft/models/item/stickers");
            File citDir = new File(packDir, "assets/minecraft/mcpatcher/cit/stickers");
            itemTexturesDir.mkdirs();
            emojiTexturesDir.mkdirs();

            List<File> plannedTargets = new ArrayList<>();
            for (PreparedItem prep : preparedItems) {
                plannedTargets.add(new File(emojiTexturesDir, prep.id + ".png"));
                plannedTargets.add(new File(itemTexturesDir, prep.id + ".png"));
                plannedTargets.add(new File(itemModelsDir, prep.id + ".json"));
                plannedTargets.add(new File(itemModelsDir, prep.id + "_mega.json"));
                plannedTargets.add(new File(citDir, prep.id + ".properties"));
            }

            BackupContext backupCtx = createBackupSnapshot(rawSource, primaryDetectedType, stickersFile, emojisFile, plannedTargets);

            // 8. Ensure Categories & Write Items
            boolean saveStickers = false;
            boolean saveEmojis = false;
            int importedStickers = 0;
            int importedEmojis = 0;

            if (plannedStickers > 0) {
                ensureCategory(stickersConfig, stickerCat, options.categoryDisplayName, options.permission, "EMERALD", "Imported " + capitalize(stickerCat) + " Pack");
                saveStickers = true;
            }
            if (plannedEmojis > 0) {
                ensureCategory(emojisConfig, emojiCat, options.categoryDisplayName, options.permission, "PLAYER_HEAD", "Imported " + capitalize(emojiCat) + " Emojis");
                saveEmojis = true;
            }

            for (PreparedItem prep : preparedItems) {
                String dispName = (prep.entry.displayName != null && !prep.entry.displayName.isEmpty())
                        ? prep.entry.displayName
                        : formatDisplayName(prep.id);

                String effPerm = resolveEffectivePermission(options.permission, prep.entry.permission);

                if (prep.type == VisualItemType.EMOJI) {
                    // Save crisp primary frame for emoji font texture
                    File targetPng = new File(emojiTexturesDir, prep.id + ".png");
                    ImageProcessor.savePng(prep.image, targetPng);

                    // If overwriting an existing sticker with an emoji, remove stale sticker entry & cached item texture
                    if (options.overwrite) {
                        if (stickersConfig.contains("stickers." + prep.id)) {
                            stickersConfig.set("stickers." + prep.id, null);
                            saveStickers = true;
                        }
                        File staleItemTex = new File(itemTexturesDir, prep.id + ".png");
                        if (staleItemTex.exists()) staleItemTex.delete();
                        File staleMega = new File(itemModelsDir, prep.id + "_mega.json");
                        if (staleMega.exists()) staleMega.delete();
                        File staleCit = new File(citDir, prep.id + ".properties");
                        if (staleCit.exists()) staleCit.delete();
                    }

                    String existingUni = emojisConfig.getString("emojis." + prep.id + ".unicode", "");
                    String unicodeStr = (!existingUni.isEmpty() && options.overwrite)
                            ? existingUni
                            : allocateNextEmojiUnicode(usedCodepoints);

                    int fontHeight = prep.entry.fontHeight > 0 ? Math.min(24, prep.entry.fontHeight) : 9;
                    int fontAscent = prep.entry.fontAscent != Integer.MIN_VALUE
                            ? Math.min(fontHeight, prep.entry.fontAscent)
                            : Math.min(7, fontHeight);

                    String secPath = "emojis." + prep.id;
                    emojisConfig.set(secPath + ".name", "<gold>" + dispName + "</gold>");
                    emojisConfig.set(secPath + ".code", prep.code);
                    emojisConfig.set(secPath + ".unicode", unicodeStr);
                    emojisConfig.set(secPath + ".category", emojiCat);
                    emojisConfig.set(secPath + ".font-height", fontHeight);
                    emojisConfig.set(secPath + ".font-ascent", fontAscent);
                    emojisConfig.set(secPath + ".allow-on-signs", true);
                    emojisConfig.set(secPath + ".allow-on-anvils", true);
                    emojisConfig.set(secPath + ".allow-in-books", true);
                    if (effPerm != null) {
                        emojisConfig.set(secPath + ".permission", effPerm);
                    } else if (options.overwrite) {
                        emojisConfig.set(secPath + ".permission", null);
                    }
                    saveEmojis = true;
                    importedEmojis++;
                } else {
                    // Save 128x128 Retina RGBA PNG for sticker item texture
                    File targetPng = new File(itemTexturesDir, prep.id + ".png");
                    BufferedImage optimized = ImageProcessor.processToRgbaPng(prep.image, 128, true);
                    ImageProcessor.savePng(optimized, targetPng);

                    // If overwriting an existing emoji with a sticker, remove stale emoji entry & texture
                    if (options.overwrite) {
                        if (emojisConfig.contains("emojis." + prep.id)) {
                            emojisConfig.set("emojis." + prep.id, null);
                            saveEmojis = true;
                        }
                        File staleEmojiTex = new File(emojiTexturesDir, prep.id + ".png");
                        if (staleEmojiTex.exists()) staleEmojiTex.delete();
                    }

                    String existingUni = stickersConfig.getString("stickers." + prep.id + ".unicode", "");
                    String existingLarge = stickersConfig.getString("stickers." + prep.id + ".large-unicode", "");
                    int existingCmd = stickersConfig.getInt("stickers." + prep.id + ".custom-model-data", 0);

                    String unicodeStr = (!existingUni.isEmpty() && options.overwrite)
                            ? existingUni
                            : allocateNextStickerUnicode(usedCodepoints);
                    String largeUnicodeStr = (!existingLarge.isEmpty() && options.overwrite)
                            ? existingLarge
                            : allocateNextLargeStickerUnicode(usedCodepoints, unicodeStr);
                    int cmd = (existingCmd > 0 && options.overwrite)
                            ? existingCmd
                            : allocateNextCmd(usedCmds);

                    String secPath = "stickers." + prep.id;
                    stickersConfig.set(secPath + ".name", "<white>" + dispName + "</white>");
                    stickersConfig.set(secPath + ".code", prep.code);
                    stickersConfig.set(secPath + ".unicode", unicodeStr);
                    stickersConfig.set(secPath + ".large-unicode", largeUnicodeStr);
                    stickersConfig.set(secPath + ".category", stickerCat);
                    stickersConfig.set(secPath + ".icon-material", "PAPER");
                    stickersConfig.set(secPath + ".custom-model-data", cmd);
                    if (effPerm != null) {
                        stickersConfig.set(secPath + ".permission", effPerm);
                    } else if (options.overwrite) {
                        stickersConfig.set(secPath + ".permission", null);
                    }
                    stickersConfig.set(secPath + ".hover-text", Arrays.asList(
                            "<gradient:#FF5555:#FFAA00><b>" + dispName + "</b></gradient>",
                            "<gray>Category: <yellow>" + capitalize(stickerCat) + "</yellow></gray>",
                            "<gray>Chat: <aqua>" + prep.code + "</aqua></gray>"
                    ));
                    stickersConfig.set(secPath + ".newline-padding", 3);
                    saveStickers = true;
                    importedStickers++;
                }
            }

            if (saveStickers) stickersConfig.save(stickersFile);
            if (saveEmojis) emojisConfig.save(emojisFile);

            finalizeBackupManifest(backupCtx, importedStickers + importedEmojis);

            // 9. Trigger plugin reload & resource pack sync if running on live server
            triggerPluginReload();

            String primaryCategory = importedStickers > 0 ? stickerCat : emojiCat;
            return new ImportResult(true, importedStickers + importedEmojis, primaryCategory, null,
                    System.currentTimeMillis() - startTime, primaryDetectedType,
                    importedStickers, importedEmojis, skippedCount, missingTextureCount,
                    animatedMcmetaCount, false, backupCtx.backupId,
                    importedEmojis > 0 ? emojiCat : null, warnings, previews);

        } catch (Exception e) {
            logger.severe("[PackImporter] Import failed: " + e.getMessage());
            return new ImportResult(false, 0, requestedCategory, e.getMessage(),
                    System.currentTimeMillis() - startTime, options.sourceType, 0, 0, 0, 0, 0,
                    options.dryRun, null, null, warnings, previews);
        } finally {
            for (File f : tempFiles) {
                if (f != null && f.exists()) f.delete();
            }
            for (Path dir : tempDirs) {
                if (dir != null) deleteRecursively(dir.toFile());
            }
        }
    }

    /**
     * Asynchronously imports a single image from a remote URL.
     */
    @NotNull
    public CompletableFuture<ImportResult> importSingleImageAsync(
            @NotNull String rawUrl,
            @NotNull String stickerId,
            @NotNull String categoryId,
            @Nullable String displayName,
            @Nullable String permission,
            double price,
            @Nullable String currency
    ) {
        return CompletableFuture.supplyAsync(() -> {
            long startTime = System.currentTimeMillis();
            File tempFile = null;
            try {
                String downloadUrl = resolveDirectUrl(rawUrl);
                tempFile = File.createTempFile("veba_single_img_", ".png");
                downloadFile(downloadUrl, tempFile);

                BufferedImage original = ImageIO.read(tempFile);
                if (original == null) {
                    return new ImportResult(false, 0, categoryId, "Invalid image format at URL!", System.currentTimeMillis() - startTime);
                }

                File stickersFile = new File(dataFolder, "stickers.yml");
                File emojisFile = new File(dataFolder, "emojis.yml");
                FileConfiguration config = loadOrCreateYaml(stickersFile, "stickers.yml", "stickers");
                FileConfiguration emojisConfig = loadOrCreateYaml(emojisFile, "emojis.yml", "emojis");

                String catKey = sanitizeId(categoryId);
                if (catKey.isEmpty()) catKey = "default";
                ensureCategory(config, catKey, null, null, "EMERALD", capitalize(catKey) + " Pack");

                Set<Integer> usedCodepoints = collectUsedCodepoints(config, emojisConfig);
                Set<Integer> usedCmds = collectUsedCmds(config);

                File packDir = new File(dataFolder, "resource_pack");
                File itemTexturesDir = new File(packDir, "assets/minecraft/textures/item/stickers");
                itemTexturesDir.mkdirs();

                String cleanId = sanitizeId(stickerId);
                if (cleanId.isEmpty()) cleanId = "sticker_" + System.currentTimeMillis();

                BufferedImage optimized = ImageProcessor.processToRgbaPng(original, 128, true);
                ImageProcessor.savePng(optimized, new File(itemTexturesDir, cleanId + ".png"));

                int finalCmd = allocateNextCmd(usedCmds);
                String unicodeStr = allocateNextStickerUnicode(usedCodepoints);
                String largeUnicodeStr = allocateNextLargeStickerUnicode(usedCodepoints, unicodeStr);

                String disp = displayName != null && !displayName.isEmpty() ? displayName : ("<white>" + formatDisplayName(cleanId) + "</white>");
                String stickerSecPath = "stickers." + cleanId;
                config.set(stickerSecPath + ".name", disp);
                config.set(stickerSecPath + ".code", ":" + cleanId + ":");
                config.set(stickerSecPath + ".unicode", unicodeStr);
                config.set(stickerSecPath + ".large-unicode", largeUnicodeStr);
                config.set(stickerSecPath + ".category", catKey);
                config.set(stickerSecPath + ".icon-material", "PAPER");
                config.set(stickerSecPath + ".custom-model-data", finalCmd);
                if (permission != null && !permission.isEmpty()) {
                    config.set(stickerSecPath + ".permission", permission);
                }
                if (price > 0) {
                    config.set(stickerSecPath + ".price", price);
                    config.set(stickerSecPath + ".currency", (currency != null ? currency : "VAULT").toUpperCase());
                }
                config.set(stickerSecPath + ".hover-text", Arrays.asList(
                        disp,
                        "<gray>Category: <yellow>" + capitalize(catKey) + "</yellow></gray>",
                        "<gray>Chat: <aqua>:" + cleanId + ":</aqua></gray>"
                ));
                config.set(stickerSecPath + ".newline-padding", 3);

                config.save(stickersFile);
                triggerPluginReload();

                return new ImportResult(true, 1, catKey, null, System.currentTimeMillis() - startTime);

            } catch (Exception e) {
                logger.severe("[PackImporter] Single image import failed: " + e.getMessage());
                return new ImportResult(false, 0, categoryId, e.getMessage(), System.currentTimeMillis() - startTime);
            } finally {
                if (tempFile != null && tempFile.exists()) {
                    tempFile.delete();
                }
            }
        });
    }

    // =========================================================================
    // AUTO-DETECTION & ROLLBACK API
    // =========================================================================

    @NotNull
    public List<DetectedPluginSource> detectAvailableSources() {
        List<DetectedPluginSource> detected = new ArrayList<>();
        File pluginsDir = dataFolder.getParentFile();
        if (pluginsDir != null && pluginsDir.exists() && pluginsDir.isDirectory()) {
            checkPluginFolder(pluginsDir, "ItemsAdder", ImportSourceType.ITEMSADDER, detected);
            checkPluginFolder(pluginsDir, "Oraxen", ImportSourceType.ORAXEN, detected);
            checkPluginFolder(pluginsDir, "Nexo", ImportSourceType.NEXO, detected);
        }
        return detected;
    }

    @NotNull
    public List<File> detectLocalImportArchives() {
        File importsDir = getImportsDirectory();
        if (!importsDir.exists() || !importsDir.isDirectory()) {
            return Collections.emptyList();
        }
        File[] files = importsDir.listFiles();
        if (files == null) return Collections.emptyList();
        List<File> results = new ArrayList<>();
        for (File f : files) {
            if (f.isDirectory() || f.getName().toLowerCase(Locale.ROOT).endsWith(".zip")
                    || f.getName().toLowerCase(Locale.ROOT).endsWith(".mcpack")) {
                results.add(f);
            }
        }
        results.sort(Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        return results;
    }

    private void checkPluginFolder(File pluginsDir, String pluginName, ImportSourceType type, List<DetectedPluginSource> out) {
        File dir = findChildIgnoreCase(pluginsDir, pluginName);
        if (dir == null || !dir.isDirectory()) return;

        int yamlCount = 0;
        int entryEstimate = 0;
        int pngCount = countFilesWithExtension(dir, ".png");

        List<File> ymlFiles = new ArrayList<>();
        if (type == ImportSourceType.ITEMSADDER) {
            collectItemsAdderConfigYamls(dir, ymlFiles);
        } else {
            collectGlyphYamls(dir, ymlFiles, type);
        }
        yamlCount = ymlFiles.size();

        List<String> dummyWarnings = new ArrayList<>();
        for (File yml : ymlFiles) {
            if (type == ImportSourceType.ITEMSADDER) {
                entryEstimate += parseItemsAdderYaml(yml, dir, dummyWarnings).size();
            } else {
                entryEstimate += parseOraxenOrNexoYaml(yml, dir, type, dummyWarnings).size();
            }
        }

        if (yamlCount > 0 || pngCount > 0) {
            out.add(new DetectedPluginSource(type, dir, pluginName, yamlCount, entryEstimate, pngCount));
        }
    }

    @NotNull
    public List<ImportBackupInfo> listImportBackups() {
        File backupsDir = getBackupsDirectory();
        if (!backupsDir.exists() || !backupsDir.isDirectory()) {
            return Collections.emptyList();
        }
        File[] dirs = backupsDir.listFiles(File::isDirectory);
        if (dirs == null) return Collections.emptyList();

        List<ImportBackupInfo> list = new ArrayList<>();
        for (File d : dirs) {
            File manifest = new File(d, "manifest.yml");
            if (!manifest.exists()) continue;
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(manifest);
            String id = cfg.getString("backup-id", d.getName());
            long ts = cfg.getLong("timestamp", d.lastModified());
            String src = cfg.getString("source", "unknown");
            String srcType = cfg.getString("source-type", "AUTO");
            int count = cfg.getInt("imported-count", 0);
            list.add(new ImportBackupInfo(id, ts, src, srcType, count, d));
        }
        list.sort((a, b) -> Long.compare(b.timestamp, a.timestamp));
        return list;
    }

    @NotNull
    public CompletableFuture<ImportResult> rollbackImportAsync(@Nullable String backupId) {
        return CompletableFuture.supplyAsync(() -> rollbackImportSync(backupId));
    }

    @NotNull
    public ImportResult rollbackImportSync(@Nullable String backupId) {
        long start = System.currentTimeMillis();
        List<ImportBackupInfo> backups = listImportBackups();
        if (backups.isEmpty()) {
            return new ImportResult(false, 0, "rollback", "No import backups available to roll back.", System.currentTimeMillis() - start);
        }

        ImportBackupInfo target = null;
        if (backupId == null || backupId.trim().isEmpty() || "latest".equalsIgnoreCase(backupId.trim())) {
            target = backups.get(0);
        } else {
            for (ImportBackupInfo info : backups) {
                if (info.backupId.equalsIgnoreCase(backupId.trim())) {
                    target = info;
                    break;
                }
            }
        }

        if (target == null) {
            return new ImportResult(false, 0, "rollback", "Backup snapshot '" + backupId + "' not found.", System.currentTimeMillis() - start);
        }

        try {
            File manifestFile = new File(target.directory, "manifest.yml");
            YamlConfiguration manifest = YamlConfiguration.loadConfiguration(manifestFile);

            File stickersFile = new File(dataFolder, "stickers.yml");
            File emojisFile = new File(dataFolder, "emojis.yml");
            File bakStickers = new File(target.directory, "stickers.yml");
            File bakEmojis = new File(target.directory, "emojis.yml");

            if (manifest.getBoolean("stickers-existed", true) && bakStickers.exists()) {
                Files.copy(bakStickers.toPath(), stickersFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } else if (!manifest.getBoolean("stickers-existed", true) && stickersFile.exists()) {
                stickersFile.delete();
            }

            if (manifest.getBoolean("emojis-existed", true) && bakEmojis.exists()) {
                Files.copy(bakEmojis.toPath(), emojisFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } else if (!manifest.getBoolean("emojis-existed", true) && emojisFile.exists()) {
                emojisFile.delete();
            }

            Path dataRoot = dataFolder.toPath().toAbsolutePath().normalize();
            for (String rel : manifest.getStringList("created-files")) {
                Path targetPath = dataRoot.resolve(rel).normalize();
                if (targetPath.startsWith(dataRoot)) {
                    Files.deleteIfExists(targetPath);
                }
            }

            File texBackupRoot = new File(target.directory, "textures");
            for (String rel : manifest.getStringList("overwritten-files")) {
                File bakTex = new File(texBackupRoot, rel);
                Path targetPath = dataRoot.resolve(rel).normalize();
                if (bakTex.exists() && targetPath.startsWith(dataRoot)) {
                    File parent = targetPath.toFile().getParentFile();
                    if (parent != null && !parent.exists()) parent.mkdirs();
                    Files.copy(bakTex.toPath(), targetPath, StandardCopyOption.REPLACE_EXISTING);
                }
            }

            triggerPluginReload();

            return new ImportResult(true, target.importedCount, "rollback", null,
                    System.currentTimeMillis() - start, ImportSourceType.fromString(target.sourceType),
                    0, 0, 0, 0, 0, false, target.backupId, null, Collections.emptyList(), Collections.emptyList());
        } catch (Exception e) {
            return new ImportResult(false, 0, "rollback", "Rollback error: " + e.getMessage(), System.currentTimeMillis() - start);
        }
    }

    // =========================================================================
    // SOURCE RESOLUTION & FORMAT PARSING
    // =========================================================================

    private static class ResolvedSource {
        final ImportSourceType type;
        final File rootDir;
        final String label;

        ResolvedSource(ImportSourceType type, File rootDir, String label) {
            this.type = type;
            this.rootDir = rootDir;
            this.label = label;
        }
    }

    private List<ResolvedSource> resolveSources(String rawSource, ImportSourceType requestedType,
                                                List<Path> tempDirs, List<File> tempFiles) throws IOException {
        List<ResolvedSource> resolved = new ArrayList<>();
        String lower = rawSource.toLowerCase(Locale.ROOT);

        // 1. Plugin keyword shortcuts
        if ("auto".equals(lower) || "all".equals(lower)) {
            for (DetectedPluginSource det : detectAvailableSources()) {
                resolved.add(new ResolvedSource(det.type, det.rootDir, det.label));
            }
            if (!resolved.isEmpty()) {
                return resolved;
            }
            // Fallback to imports directory if populated
            for (File arch : detectLocalImportArchives()) {
                ResolvedSource rs = resolveLocalFileOrFolder(arch, requestedType, tempDirs);
                if (rs != null) resolved.add(rs);
            }
            return resolved;
        }

        if ("itemsadder".equals(lower) || "ia".equals(lower) || "items_adder".equals(lower)) {
            File dir = findPluginDirectory("ItemsAdder");
            if (dir != null) {
                resolved.add(new ResolvedSource(ImportSourceType.ITEMSADDER, dir, "ItemsAdder"));
            }
            return resolved;
        }
        if ("oraxen".equals(lower) || "orx".equals(lower)) {
            File dir = findPluginDirectory("Oraxen");
            if (dir != null) {
                resolved.add(new ResolvedSource(ImportSourceType.ORAXEN, dir, "Oraxen"));
            }
            return resolved;
        }
        if ("nexo".equals(lower) || "nx".equals(lower)) {
            File dir = findPluginDirectory("Nexo");
            if (dir != null) {
                resolved.add(new ResolvedSource(ImportSourceType.NEXO, dir, "Nexo"));
            }
            return resolved;
        }

        // 2. Remote URL (HTTP / HTTPS / Google Drive)
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            String downloadUrl = resolveDirectUrl(rawSource);
            logger.info("[PackImporter] Downloading archive from: " + downloadUrl);
            File tempZip = File.createTempFile("veba_pack_import_", ".zip");
            tempFiles.add(tempZip);
            downloadFile(downloadUrl, tempZip);

            Path tempDir = Files.createTempDirectory("veba_extracted_pack_");
            tempDirs.add(tempDir);
            unzip(tempZip, tempDir.toFile());

            File effectiveRoot = unwrapWrapperDirectory(tempDir.toFile());
            ImportSourceType detected = detectDirectorySourceType(effectiveRoot, requestedType);
            resolved.add(new ResolvedSource(detected, effectiveRoot, rawSource));
            return resolved;
        }

        // 3. Local file or folder (direct, imports/, or server root relative)
        File local = resolveLocalPath(rawSource);
        if (local != null) {
            ResolvedSource rs = resolveLocalFileOrFolder(local, requestedType, tempDirs);
            if (rs != null) resolved.add(rs);
        }
        return resolved;
    }

    @Nullable
    private File findPluginDirectory(String name) {
        File pluginsDir = dataFolder.getParentFile();
        if (pluginsDir == null || !pluginsDir.exists()) return null;
        return findChildIgnoreCase(pluginsDir, name);
    }

    @Nullable
    private File findChildIgnoreCase(File parent, String targetName) {
        File direct = new File(parent, targetName);
        if (direct.exists() && direct.isDirectory()) return direct;
        File[] children = parent.listFiles(File::isDirectory);
        if (children != null) {
            for (File c : children) {
                if (c.getName().equalsIgnoreCase(targetName)) return c;
            }
        }
        return null;
    }

    @Nullable
    private File resolveLocalPath(String rawPath) {
        File direct = new File(rawPath);
        if (direct.exists()) return direct;

        File inImports = new File(getImportsDirectory(), rawPath);
        if (inImports.exists()) return inImports;

        if (dataFolder.getParentFile() != null && dataFolder.getParentFile().getParentFile() != null) {
            File serverRoot = dataFolder.getParentFile().getParentFile();
            File fromRoot = new File(serverRoot, rawPath);
            if (fromRoot.exists()) return fromRoot;
        }
        return null;
    }

    @Nullable
    private ResolvedSource resolveLocalFileOrFolder(File file, ImportSourceType requestedType, List<Path> tempDirs) throws IOException {
        if (file.isDirectory()) {
            File effectiveRoot = unwrapWrapperDirectory(file);
            ImportSourceType detected = detectDirectorySourceType(effectiveRoot, requestedType);
            return new ResolvedSource(detected, effectiveRoot, file.getName());
        }
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (name.endsWith(".zip") || name.endsWith(".mcpack") || name.endsWith(".jar")) {
            Path tempDir = Files.createTempDirectory("veba_local_import_");
            tempDirs.add(tempDir);
            unzip(file, tempDir.toFile());
            File effectiveRoot = unwrapWrapperDirectory(tempDir.toFile());
            ImportSourceType detected = detectDirectorySourceType(effectiveRoot, requestedType);
            return new ResolvedSource(detected, effectiveRoot, file.getName());
        }
        return null;
    }

    @NotNull
    private File unwrapWrapperDirectory(@NotNull File root) {
        File current = root;
        for (int depth = 0; depth < 3; depth++) {
            File[] children = current.listFiles(f -> !f.getName().startsWith(".") && !"__MACOSX".equals(f.getName()));
            if (children == null || children.length != 1 || !children[0].isDirectory()) {
                break;
            }
            String subName = children[0].getName().toLowerCase(Locale.ROOT);
            if ("contents".equals(subName) || "glyphs".equals(subName) || "pack".equals(subName)
                    || "assets".equals(subName) || "data".equals(subName) || "textures".equals(subName)) {
                break;
            }
            current = children[0];
        }
        return current;
    }

    @NotNull
    ImportSourceType detectDirectorySourceType(@NotNull File rootDir, @NotNull ImportSourceType requestedType) {
        if (requestedType != ImportSourceType.AUTO) {
            return requestedType;
        }
        String dirName = rootDir.getName().toLowerCase(Locale.ROOT);

        if (new File(rootDir, "contents").isDirectory() || new File(rootDir, "data/items_packs").isDirectory()) {
            return ImportSourceType.ITEMSADDER;
        }
        if (new File(rootDir, "glyphs").isDirectory()) {
            if (dirName.contains("nexo")
                    || (new File(rootDir, "pack/assets").isDirectory() && !new File(rootDir, "pack/textures").isDirectory())) {
                return ImportSourceType.NEXO;
            }
            return ImportSourceType.ORAXEN;
        }

        // Probe YAML files
        List<File> ymls = new ArrayList<>();
        collectFiles(rootDir, ymls, ".yml", ".yaml");
        for (File yml : ymls) {
            YamlConfiguration cfg = safeLoadYaml(yml);
            if (cfg == null) continue;
            if (cfg.isConfigurationSection("font_images")) {
                return ImportSourceType.ITEMSADDER;
            }
            if (looksLikeOraxenOrNexoGlyphYaml(cfg)) {
                return dirName.contains("nexo") ? ImportSourceType.NEXO : ImportSourceType.ORAXEN;
            }
        }

        List<File> fontJsons = collectFontJsons(rootDir);
        if (!fontJsons.isEmpty()) {
            return ImportSourceType.RESOURCE_PACK;
        }

        if (dirName.contains("itemsadder")) return ImportSourceType.ITEMSADDER;
        if (dirName.contains("nexo")) return ImportSourceType.NEXO;
        if (dirName.contains("oraxen")) return ImportSourceType.ORAXEN;
        return ImportSourceType.GENERIC_ARCHIVE;
    }

    private List<ParsedGlyphEntry> parseSourceDirectory(File rootDir, ImportSourceType sourceType, List<String> warnings) {
        List<ParsedGlyphEntry> entries = new ArrayList<>();

        if (sourceType == ImportSourceType.ITEMSADDER) {
            List<File> ymls = new ArrayList<>();
            collectItemsAdderConfigYamls(rootDir, ymls);
            for (File yml : ymls) {
                entries.addAll(parseItemsAdderYaml(yml, rootDir, warnings));
            }
        } else if (sourceType == ImportSourceType.ORAXEN || sourceType == ImportSourceType.NEXO) {
            List<File> ymls = new ArrayList<>();
            collectGlyphYamls(rootDir, ymls, sourceType);
            for (File yml : ymls) {
                entries.addAll(parseOraxenOrNexoYaml(yml, rootDir, sourceType, warnings));
            }
        }

        // If structured plugin YAMLs yielded nothing, try vanilla font/*.json providers
        if (entries.isEmpty()) {
            List<File> fontJsons = collectFontJsons(rootDir);
            for (File fj : fontJsons) {
                entries.addAll(parseResourcePackFontJson(fj, rootDir, warnings));
            }
        }

        // Final fallback: raw PNG / image collection
        if (entries.isEmpty()) {
            List<File> images = new ArrayList<>();
            collectRawImages(rootDir, images);
            for (File img : images) {
                ParsedGlyphEntry e = new ParsedGlyphEntry();
                e.rawId = stripImageExtension(img.getName());
                e.code = ":" + sanitizeId(e.rawId) + ":";
                e.resolvedTextureFile = img;
                e.mcmetaFile = findMcmetaSibling(img);
                e.textureRef = img.getName();
                e.sourceFormat = "RawImage";
                e.sourceCategoryHint = inferHintFromPath(rootDir, img);
                String lowerPath = img.getAbsolutePath().toLowerCase(Locale.ROOT);
                if (lowerPath.contains("emoji") || lowerPath.contains("emote")) {
                    e.explicitEmojiHint = true;
                } else if (lowerPath.contains("sticker")) {
                    e.explicitStickerHint = true;
                }
                entries.add(e);
            }
        }

        return entries;
    }

    private void collectItemsAdderConfigYamls(File rootDir, List<File> out) {
        File contentsDir = new File(rootDir, "contents");
        if (contentsDir.isDirectory()) {
            File[] namespaces = contentsDir.listFiles(File::isDirectory);
            if (namespaces != null) {
                Arrays.sort(namespaces, Comparator.comparing(File::getName));
                for (File nsDir : namespaces) {
                    File configsDir = new File(nsDir, "configs");
                    if (configsDir.isDirectory()) {
                        collectFiles(configsDir, out, ".yml", ".yaml");
                    } else {
                        collectFiles(nsDir, out, ".yml", ".yaml");
                    }
                }
            }
        }
        File legacyPacks = new File(rootDir, "data/items_packs");
        if (legacyPacks.isDirectory()) {
            collectFiles(legacyPacks, out, ".yml", ".yaml");
        }
        if (out.isEmpty()) {
            collectFiles(rootDir, out, ".yml", ".yaml");
        }
    }

    private void collectGlyphYamls(File rootDir, List<File> out, ImportSourceType type) {
        File glyphsDir = new File(rootDir, "glyphs");
        if (glyphsDir.isDirectory()) {
            collectFiles(glyphsDir, out, ".yml", ".yaml");
        }
        if (out.isEmpty()) {
            List<File> all = new ArrayList<>();
            collectFiles(rootDir, all, ".yml", ".yaml");
            for (File yml : all) {
                YamlConfiguration cfg = safeLoadYaml(yml);
                if (cfg != null && looksLikeOraxenOrNexoGlyphYaml(cfg)) {
                    out.add(yml);
                }
            }
        }
    }

    private boolean looksLikeOraxenOrNexoGlyphYaml(YamlConfiguration cfg) {
        ConfigurationSection target = cfg.isConfigurationSection("glyphs")
                ? cfg.getConfigurationSection("glyphs") : cfg;
        if (target == null) return false;
        for (String key : target.getKeys(false)) {
            ConfigurationSection sec = target.getConfigurationSection(key);
            if (sec == null) continue;
            if (sec.contains("texture") && (sec.contains("ascent") || sec.contains("height")
                    || sec.contains("char") || sec.contains("chars") || sec.contains("placeholders")
                    || sec.contains("rows") || sec.contains("columns") || sec.contains("is_emoji")
                    || sec.contains("tabcomplete") || sec.contains("chat"))) {
                return true;
            }
        }
        return false;
    }

    private List<ParsedGlyphEntry> parseItemsAdderYaml(File ymlFile, File rootDir, List<String> warnings) {
        List<ParsedGlyphEntry> result = new ArrayList<>();
        YamlConfiguration cfg = safeLoadYaml(ymlFile);
        if (cfg == null) return result;

        String ns = cfg.getString("info.namespace");
        if (ns == null || ns.trim().isEmpty()) {
            ns = inferItemsAdderNamespaceFromPath(rootDir, ymlFile);
        }

        parseItemsAdderSection(cfg.getConfigurationSection("font_images"), ns, ymlFile, rootDir, false, result);
        parseItemsAdderSection(cfg.getConfigurationSection("emojis"), ns, ymlFile, rootDir, true, result);
        return result;
    }

    private void parseItemsAdderSection(@Nullable ConfigurationSection sec, @Nullable String yamlNamespace,
                                        File ymlFile, File rootDir, boolean isEmojiSection,
                                        List<ParsedGlyphEntry> out) {
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            ConfigurationSection entrySec = sec.getConfigurationSection(key);
            if (entrySec == null) continue;

            String texPath = entrySec.getString("path");
            if (texPath == null || texPath.trim().isEmpty()) {
                texPath = entrySec.getString("texture");
            }
            if (texPath == null || texPath.trim().isEmpty()) {
                texPath = entrySec.getString("image");
            }
            if (texPath == null || texPath.trim().isEmpty()) {
                continue;
            }

            ParsedGlyphEntry e = new ParsedGlyphEntry();
            e.rawId = key;
            e.code = ":" + sanitizeId(key) + ":";
            e.displayName = entrySec.getString("name");
            e.textureRef = texPath.trim();
            e.yamlNamespace = yamlNamespace;
            e.sourceCategoryHint = (yamlNamespace != null && !yamlNamespace.isEmpty())
                    ? yamlNamespace : stripExtension(ymlFile.getName());
            e.permission = entrySec.getString("permission");
            e.fontHeight = entrySec.getInt("scale_ratio", entrySec.getInt("height", 0));
            if (entrySec.contains("y_position")) {
                e.fontAscent = entrySec.getInt("y_position");
            } else if (entrySec.contains("ascent")) {
                e.fontAscent = entrySec.getInt("ascent");
            }
            e.rows = Math.max(1, entrySec.getInt("rows", 1));
            e.cols = Math.max(1, entrySec.getInt("columns", entrySec.getInt("cols", 1)));
            e.animatedHint = entrySec.getBoolean("animated", false);
            e.explicitEmojiHint = isEmojiSection || entrySec.getBoolean("is_emoji", false);
            e.sourceFormat = "ItemsAdder";
            List<String> phs = entrySec.getStringList("placeholders");
            if (!phs.isEmpty()) {
                e.placeholders.addAll(phs);
            }
            e.resolvedTextureFile = resolveTextureFile(e.textureRef, yamlNamespace, rootDir, ymlFile.getParentFile());
            if (e.resolvedTextureFile != null) {
                e.mcmetaFile = findMcmetaSibling(e.resolvedTextureFile);
            }
            out.add(e);
        }
    }

    private List<ParsedGlyphEntry> parseOraxenOrNexoYaml(File ymlFile, File rootDir, ImportSourceType type, List<String> warnings) {
        List<ParsedGlyphEntry> result = new ArrayList<>();
        YamlConfiguration cfg = safeLoadYaml(ymlFile);
        if (cfg == null) return result;

        ConfigurationSection rootSec = cfg.isConfigurationSection("glyphs")
                ? cfg.getConfigurationSection("glyphs") : cfg;
        if (rootSec == null) return result;

        String formatLabel = (type == ImportSourceType.NEXO) ? "Nexo" : "Oraxen";
        String catHint = stripExtension(ymlFile.getName());

        for (String key : rootSec.getKeys(false)) {
            ConfigurationSection sec = rootSec.getConfigurationSection(key);
            if (sec == null) continue;
            String tex = sec.getString("texture");
            if (tex == null || tex.trim().isEmpty()) continue;

            ParsedGlyphEntry e = new ParsedGlyphEntry();
            e.rawId = key;
            e.textureRef = tex.trim();
            e.displayName = sec.getString("name");
            e.permission = sec.getString("permission", sec.getString("chat.permission"));
            e.fontHeight = sec.getInt("height", 0);
            if (sec.contains("ascent")) {
                e.fontAscent = sec.getInt("ascent");
            }
            e.rows = Math.max(1, sec.getInt("rows", 1));
            e.cols = Math.max(1, sec.getInt("columns", sec.getInt("cols", 1)));
            e.animatedHint = sec.getBoolean("animated", false);
            e.explicitEmojiHint = sec.getBoolean("is_emoji", sec.getBoolean("emoji", false));
            e.sourceCategoryHint = catHint;
            e.sourceFormat = formatLabel;

            List<String> placeholders = sec.getStringList("placeholders");
            if (placeholders.isEmpty() && sec.isString("placeholder")) {
                placeholders = Collections.singletonList(sec.getString("placeholder"));
            }
            if (placeholders.isEmpty()) {
                placeholders = sec.getStringList("chat.placeholders");
            }
            if (placeholders.isEmpty() && sec.isString("chat.placeholder")) {
                placeholders = Collections.singletonList(sec.getString("chat.placeholder"));
            }
            e.placeholders.addAll(placeholders);
            if (!placeholders.isEmpty()) {
                String firstPh = placeholders.get(0);
                String norm = normalizeCodeOrFallback(firstPh, sanitizeId(key));
                e.code = norm;
            } else {
                e.code = ":" + sanitizeId(key) + ":";
            }

            e.resolvedTextureFile = resolveTextureFile(e.textureRef, null, rootDir, ymlFile.getParentFile());
            if (e.resolvedTextureFile != null) {
                e.mcmetaFile = findMcmetaSibling(e.resolvedTextureFile);
            }
            result.add(e);
        }
        return result;
    }

    private List<ParsedGlyphEntry> parseResourcePackFontJson(File jsonFile, File rootDir, List<String> warnings) {
        List<ParsedGlyphEntry> result = new ArrayList<>();
        try {
            String raw = Files.readString(jsonFile.toPath(), StandardCharsets.UTF_8);
            JsonElement parsed = JsonParser.parseString(raw);
            if (!parsed.isJsonObject()) return result;
            JsonObject obj = parsed.getAsJsonObject();
            if (!obj.has("providers") || !obj.get("providers").isJsonArray()) return result;

            JsonArray providers = obj.getAsJsonArray("providers");
            for (JsonElement el : providers) {
                if (!el.isJsonObject()) continue;
                JsonObject p = el.getAsJsonObject();
                String type = p.has("type") ? p.get("type").getAsString() : "";
                if (!"bitmap".equalsIgnoreCase(type)) continue;
                if (!p.has("file")) continue;

                String fileRef = p.get("file").getAsString();
                // Skip internal VebaStickers mega background
                if (fileRef.contains("gui_mega_bg")) continue;

                int height = p.has("height") && p.get("height").isJsonPrimitive() ? p.get("height").getAsInt() : 0;
                int ascent = p.has("ascent") && p.get("ascent").isJsonPrimitive() ? p.get("ascent").getAsInt() : Integer.MIN_VALUE;

                List<String> rows = new ArrayList<>();
                if (p.has("chars") && p.get("chars").isJsonArray()) {
                    for (JsonElement r : p.getAsJsonArray("chars")) {
                        if (r.isJsonPrimitive()) rows.add(r.getAsString());
                    }
                }

                File texFile = resolveTextureFile(fileRef, null, rootDir, jsonFile.getParentFile());
                String baseId = sanitizeId(stripImageExtension(extractFilename(fileRef)));
                if (baseId.isEmpty()) baseId = "font_glyph";

                int rowCount = Math.max(1, rows.size());
                int colCount = 1;
                for (String r : rows) {
                    colCount = Math.max(colCount, r.codePointCount(0, r.length()));
                }

                if (rowCount == 1 && colCount == 1) {
                    ParsedGlyphEntry e = new ParsedGlyphEntry();
                    e.rawId = baseId;
                    e.code = ":" + baseId + ":";
                    e.textureRef = fileRef;
                    e.resolvedTextureFile = texFile;
                    if (texFile != null) e.mcmetaFile = findMcmetaSibling(texFile);
                    e.fontHeight = height;
                    e.fontAscent = ascent;
                    e.sourceFormat = "ResourcePackFont";
                    result.add(e);
                } else if (texFile != null && texFile.exists()) {
                    BufferedImage sheet = ImageIO.read(texFile);
                    if (sheet == null) continue;
                    List<BufferedImage> cells = ImageProcessor.sliceBitmapGrid(sheet, rowCount, colCount);
                    int cellCap = Math.min(cells.size(), MAX_SHEET_CELLS);
                    for (int idx = 0; idx < cellCap; idx++) {
                        BufferedImage cell = cells.get(idx);
                        if (!ImageProcessor.hasVisiblePixels(cell)) continue;
                        int r = idx / colCount;
                        int c = idx % colCount;
                        String cellId = baseId + "_r" + r + "_c" + c;
                        ParsedGlyphEntry e = new ParsedGlyphEntry();
                        e.rawId = cellId;
                        e.code = ":" + cellId + ":";
                        e.textureRef = fileRef + "[" + r + "," + c + "]";
                        e.preSlicedImage = cell;
                        e.fontHeight = height;
                        e.fontAscent = ascent;
                        e.sourceFormat = "ResourcePackFont";
                        result.add(e);
                    }
                }
            }
        } catch (Exception e) {
            warnings.add("Failed to parse font JSON " + jsonFile.getName() + ": " + e.getMessage());
        }
        return result;
    }

    @Nullable
    File resolveTextureFile(@NotNull String textureRef, @Nullable String yamlNamespace,
                            @NotNull File rootDir, @Nullable File yamlParentDir) {
        String ref = textureRef.trim().replace('\\', '/');
        if (ref.isEmpty()) return null;

        String texNs = null;
        String subPath = ref;
        int colon = ref.indexOf(':');
        if (colon > 0) {
            texNs = ref.substring(0, colon);
            subPath = ref.substring(colon + 1);
        }

        while (subPath.startsWith("/")) subPath = subPath.substring(1);
        if (subPath.startsWith("textures/")) {
            subPath = subPath.substring("textures/".length());
        }
        if (!subPath.toLowerCase(Locale.ROOT).endsWith(".png")) {
            subPath = subPath + ".png";
        }

        String effectiveNs = (texNs != null && !texNs.isEmpty()) ? texNs
                : (yamlNamespace != null && !yamlNamespace.isEmpty() ? yamlNamespace : "minecraft");

        List<File> candidates = new ArrayList<>();
        // ItemsAdder layouts
        candidates.add(new File(rootDir, "contents/" + effectiveNs + "/resourcepack/assets/" + effectiveNs + "/textures/" + subPath));
        candidates.add(new File(rootDir, "contents/" + effectiveNs + "/resourcepack/" + effectiveNs + "/textures/" + subPath));
        if (yamlNamespace != null && !yamlNamespace.isEmpty()) {
            candidates.add(new File(rootDir, "contents/" + yamlNamespace + "/resourcepack/assets/" + effectiveNs + "/textures/" + subPath));
            candidates.add(new File(rootDir, "contents/" + yamlNamespace + "/resourcepack/" + effectiveNs + "/textures/" + subPath));
            candidates.add(new File(rootDir, "contents/" + yamlNamespace + "/textures/" + subPath));
            candidates.add(new File(rootDir, "contents/" + yamlNamespace + "/" + subPath));
        }
        candidates.add(new File(rootDir, "data/resource_pack/assets/" + effectiveNs + "/textures/" + subPath));
        candidates.add(new File(rootDir, "output/generated/assets/" + effectiveNs + "/textures/" + subPath));

        // Oraxen & Nexo layouts
        candidates.add(new File(rootDir, "pack/textures/" + subPath));
        candidates.add(new File(rootDir, "pack/assets/" + effectiveNs + "/textures/" + subPath));
        candidates.add(new File(rootDir, "pack/assets/minecraft/textures/" + subPath));
        candidates.add(new File(rootDir, "pack/" + subPath));
        candidates.add(new File(rootDir, "resourcepack/" + subPath));

        // Standard resource pack layouts
        candidates.add(new File(rootDir, "assets/" + effectiveNs + "/textures/" + subPath));
        candidates.add(new File(rootDir, "assets/minecraft/textures/" + subPath));
        candidates.add(new File(rootDir, "textures/" + subPath));
        candidates.add(new File(rootDir, subPath));

        if (yamlParentDir != null) {
            candidates.add(new File(yamlParentDir, subPath));
            candidates.add(new File(yamlParentDir, extractFilename(subPath)));
        }

        for (File c : candidates) {
            if (c.exists() && c.isFile()) {
                return c;
            }
        }

        // Cross-namespace search inside ItemsAdder contents/*
        File contentsDir = new File(rootDir, "contents");
        if (contentsDir.isDirectory()) {
            File[] nsDirs = contentsDir.listFiles(File::isDirectory);
            if (nsDirs != null) {
                for (File nsDir : nsDirs) {
                    File c1 = new File(nsDir, "resourcepack/assets/" + effectiveNs + "/textures/" + subPath);
                    if (c1.exists() && c1.isFile()) return c1;
                    File c2 = new File(nsDir, "resourcepack/assets/minecraft/textures/" + subPath);
                    if (c2.exists() && c2.isFile()) return c2;
                    File c3 = new File(nsDir, "textures/" + subPath);
                    if (c3.exists() && c3.isFile()) return c3;
                }
            }
        }

        // Final filename lookup in textures directories
        String targetName = extractFilename(subPath);
        return findFileByName(rootDir, targetName);
    }

    @Nullable
    private File findMcmetaSibling(@NotNull File textureFile) {
        File mcmeta = new File(textureFile.getParentFile(), textureFile.getName() + ".mcmeta");
        return (mcmeta.exists() && mcmeta.isFile()) ? mcmeta : null;
    }

    // =========================================================================
    // SMART CLASSIFICATION & CONFLICT-FREE ALLOCATION
    // =========================================================================

    @NotNull
    VisualItemType classifyEntry(@NotNull ParsedGlyphEntry entry, @NotNull BufferedImage primaryImage, @NotNull ImportTargetMode mode) {
        if (mode == ImportTargetMode.EMOJI) return VisualItemType.EMOJI;
        if (mode == ImportTargetMode.STICKER) return VisualItemType.STICKER;

        if (entry.explicitEmojiHint && !entry.explicitStickerHint) {
            return VisualItemType.EMOJI;
        }
        if (entry.explicitStickerHint && !entry.explicitEmojiHint) {
            return VisualItemType.STICKER;
        }

        // Source YAML / Font JSON height hints
        if (entry.fontHeight > 0) {
            if (entry.fontHeight <= 18) return VisualItemType.EMOJI;
            if (entry.fontHeight >= 24) return VisualItemType.STICKER;
        }

        int maxDim = Math.max(primaryImage.getWidth(), primaryImage.getHeight());
        String combinedHints = (entry.rawId + " "
                + (entry.textureRef != null ? entry.textureRef : "") + " "
                + (entry.sourceCategoryHint != null ? entry.sourceCategoryHint : "")).toLowerCase(Locale.ROOT);

        boolean hasEmojiKeyword = combinedHints.contains("emoji") || combinedHints.contains("emote")
                || combinedHints.contains("badge") || combinedHints.contains("rank")
                || combinedHints.contains("icon") || combinedHints.contains("symbol");
        boolean hasStickerKeyword = combinedHints.contains("sticker") || combinedHints.contains("meme")
                || combinedHints.contains("portrait");

        if (hasStickerKeyword && !hasEmojiKeyword) {
            return VisualItemType.STICKER;
        }
        if (hasEmojiKeyword && maxDim <= 64) {
            return VisualItemType.EMOJI;
        }

        return (maxDim <= 48) ? VisualItemType.EMOJI : VisualItemType.STICKER;
    }

    private Set<Integer> collectUsedCodepoints(FileConfiguration stickersCfg, FileConfiguration emojisCfg) {
        Set<Integer> used = new HashSet<>();
        // Reserved system codepoints
        used.add(0xEE01);
        for (int cp = 0xF800; cp <= 0xF8FF; cp++) {
            used.add(cp);
        }

        collectYamlCodepoints(stickersCfg.getConfigurationSection("stickers"), used);
        collectYamlCodepoints(emojisCfg.getConfigurationSection("emojis"), used);

        if (plugin != null && plugin.getStickerManager() != null) {
            for (Sticker s : plugin.getStickerManager().getAllStickers()) {
                if (!s.getUnicode().isEmpty()) used.add(s.getUnicode().codePointAt(0));
                if (!s.getLargeUnicode().isEmpty()) used.add(s.getLargeUnicode().codePointAt(0));
            }
        }
        return used;
    }

    private void collectYamlCodepoints(@Nullable ConfigurationSection sec, Set<Integer> used) {
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            String u = sec.getString(key + ".unicode", "");
            if (!u.isEmpty()) used.add(u.codePointAt(0));
            String lu = sec.getString(key + ".large-unicode", "");
            if (!lu.isEmpty()) used.add(lu.codePointAt(0));
        }
    }

    private Set<Integer> collectUsedCmds(FileConfiguration stickersCfg) {
        Set<Integer> used = new HashSet<>();
        for (int ui = 90001; ui <= 90099; ui++) {
            used.add(ui);
        }
        ConfigurationSection sec = stickersCfg.getConfigurationSection("stickers");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                int cmd = sec.getInt(key + ".custom-model-data", 0);
                if (cmd > 0) {
                    used.add(cmd);
                    used.add(cmd + 50000);
                }
            }
        }
        if (plugin != null && plugin.getStickerManager() != null) {
            for (Sticker s : plugin.getStickerManager().getAllStickers()) {
                int cmd = s.getCustomModelData();
                if (cmd > 0) {
                    used.add(cmd);
                    used.add(cmd + 50000);
                }
            }
        }
        return used;
    }

    private String allocateNextStickerUnicode(Set<Integer> used) {
        for (int cp = 0xE100; cp <= 0xE1FF; cp++) {
            if (used.add(cp)) return String.valueOf((char) cp);
        }
        for (int cp = 0xE300; cp <= 0xEDFF; cp++) {
            if (used.add(cp)) return String.valueOf((char) cp);
        }
        for (int cp = 0xE000; cp <= 0xE0FF; cp++) {
            if (used.add(cp)) return String.valueOf((char) cp);
        }
        return "\uE100";
    }

    private String allocateNextLargeStickerUnicode(Set<Integer> used, String fallbackInline) {
        for (int cp = 0xF000; cp <= 0xF7FF; cp++) {
            if (used.add(cp)) return String.valueOf((char) cp);
        }
        return fallbackInline;
    }

    private String allocateNextEmojiUnicode(Set<Integer> used) {
        for (int cp = 0xE200; cp <= 0xE2FF; cp++) {
            if (used.add(cp)) return String.valueOf((char) cp);
        }
        for (int cp = 0xE300; cp <= 0xEDFF; cp++) {
            if (used.add(cp)) return String.valueOf((char) cp);
        }
        return "\uE200";
    }

    private int allocateNextCmd(Set<Integer> usedCmds) {
        int candidate = 1001;
        while (usedCmds.contains(candidate) || usedCmds.contains(candidate + 50000)
                || (candidate >= 90001 && candidate <= 90099)) {
            candidate++;
        }
        usedCmds.add(candidate);
        usedCmds.add(candidate + 50000);
        return candidate;
    }

    // =========================================================================
    // BACKUP SNAPSHOT HELPERS
    // =========================================================================

    private static class BackupContext {
        String backupId;
        File snapshotDir;
        YamlConfiguration manifest;
        File manifestFile;
    }

    private BackupContext createBackupSnapshot(String rawSource, ImportSourceType sourceType,
                                               File stickersFile, File emojisFile, List<File> plannedTargets) throws IOException {
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.ROOT).format(new Date());
        String backupId = "import_" + stamp;
        File snapshotDir = new File(getBackupsDirectory(), backupId);
        snapshotDir.mkdirs();

        YamlConfiguration manifest = new YamlConfiguration();
        manifest.set("backup-id", backupId);
        manifest.set("timestamp", System.currentTimeMillis());
        manifest.set("source", rawSource);
        manifest.set("source-type", sourceType.name());
        manifest.set("stickers-existed", stickersFile.exists());
        manifest.set("emojis-existed", emojisFile.exists());

        if (stickersFile.exists()) {
            Files.copy(stickersFile.toPath(), new File(snapshotDir, "stickers.yml").toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        if (emojisFile.exists()) {
            Files.copy(emojisFile.toPath(), new File(snapshotDir, "emojis.yml").toPath(), StandardCopyOption.REPLACE_EXISTING);
        }

        Path dataRoot = dataFolder.toPath().toAbsolutePath().normalize();
        List<String> createdFiles = new ArrayList<>();
        List<String> overwrittenFiles = new ArrayList<>();
        File texBackupRoot = new File(snapshotDir, "textures");

        for (File target : plannedTargets) {
            Path tPath = target.toPath().toAbsolutePath().normalize();
            if (!tPath.startsWith(dataRoot)) continue;
            String rel = dataRoot.relativize(tPath).toString().replace('\\', '/');
            if (target.exists()) {
                overwrittenFiles.add(rel);
                File bak = new File(texBackupRoot, rel);
                if (bak.getParentFile() != null) bak.getParentFile().mkdirs();
                Files.copy(tPath, bak.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } else {
                createdFiles.add(rel);
            }
        }

        manifest.set("created-files", createdFiles);
        manifest.set("overwritten-files", overwrittenFiles);

        BackupContext ctx = new BackupContext();
        ctx.backupId = backupId;
        ctx.snapshotDir = snapshotDir;
        ctx.manifest = manifest;
        ctx.manifestFile = new File(snapshotDir, "manifest.yml");
        manifest.save(ctx.manifestFile);
        return ctx;
    }

    private void finalizeBackupManifest(BackupContext ctx, int importedCount) throws IOException {
        ctx.manifest.set("imported-count", importedCount);
        ctx.manifest.save(ctx.manifestFile);
    }

    // =========================================================================
    // MISC HELPERS & DOWNLOAD / UNZIP
    // =========================================================================

    private void triggerPluginReload() {
        if (plugin != null && plugin.getServer() != null) {
            SchedulerUtil.runGlobal(plugin, plugin::reloadAll);
        }
    }

    private FileConfiguration loadOrCreateYaml(File file, String resourceName, String itemsKey) {
        if (!file.exists()) {
            if (plugin != null) {
                try {
                    plugin.saveResource(resourceName, false);
                } catch (Exception ignored) {}
            }
        }
        if (file.exists()) {
            return YamlConfiguration.loadConfiguration(file);
        }
        YamlConfiguration empty = new YamlConfiguration();
        empty.createSection("categories");
        empty.createSection(itemsKey);
        return empty;
    }

    private void ensureCategory(FileConfiguration config, String catKey, @Nullable String dispName,
                                @Nullable String permission, String defaultIcon, String defaultDesc) {
        String catSectionPath = "categories." + catKey;
        if (!config.contains(catSectionPath)) {
            String effectiveDisp = (dispName != null && !dispName.isEmpty())
                    ? dispName : ("<gold><b>" + capitalize(catKey) + "</b></gold>");
            config.set(catSectionPath + ".name", effectiveDisp);
            config.set(catSectionPath + ".icon", defaultIcon);
            config.set(catSectionPath + ".description", "<gray>" + defaultDesc + "</gray>");
            if (permission != null && !permission.isEmpty() && !"none".equalsIgnoreCase(permission)) {
                config.set(catSectionPath + ".permission", permission);
            }
        }
    }

    private String resolveBaseCategory(String requestedCategory, ImportSourceType primaryType, List<ResolvedSource> sources) {
        if (!"auto".equalsIgnoreCase(requestedCategory) && !requestedCategory.isEmpty()) {
            String sanitized = sanitizeId(requestedCategory);
            return sanitized.isEmpty() ? "imported" : sanitized;
        }
        if (sources.size() > 1) return "imported";
        if (primaryType == ImportSourceType.ITEMSADDER) return "itemsadder";
        if (primaryType == ImportSourceType.ORAXEN) return "oraxen";
        if (primaryType == ImportSourceType.NEXO) return "nexo";
        if (!sources.isEmpty()) {
            String label = sanitizeId(stripExtension(sources.get(0).label));
            if (!label.isEmpty() && !label.startsWith("http")) return label;
        }
        return "imported";
    }

    @Nullable
    private String resolveEffectivePermission(@Nullable String explicitPerm, @Nullable String sourcePerm) {
        if (explicitPerm != null) {
            if (explicitPerm.isEmpty() || "none".equalsIgnoreCase(explicitPerm)) {
                return null;
            }
            return explicitPerm;
        }
        if (sourcePerm != null && !sourcePerm.trim().isEmpty()) {
            return sourcePerm.trim();
        }
        return null;
    }

    private Set<String> getSectionKeysLower(FileConfiguration cfg, String section) {
        Set<String> set = new HashSet<>();
        ConfigurationSection sec = cfg.getConfigurationSection(section);
        if (sec != null) {
            for (String k : sec.getKeys(false)) {
                set.add(k.toLowerCase(Locale.ROOT));
            }
        }
        return set;
    }

    private Map<String, String> collectExistingCodes(FileConfiguration stickersCfg, FileConfiguration emojisCfg) {
        Map<String, String> map = new HashMap<>();
        collectCodesFromSection(stickersCfg.getConfigurationSection("stickers"), map);
        collectCodesFromSection(emojisCfg.getConfigurationSection("emojis"), map);
        return map;
    }

    private void collectCodesFromSection(@Nullable ConfigurationSection sec, Map<String, String> map) {
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            String code = sec.getString(key + ".code", ":" + key + ":");
            map.put(code.toLowerCase(Locale.ROOT), key.toLowerCase(Locale.ROOT));
        }
    }

    private String resolveUniqueCode(@Nullable String preferredCode, String itemId,
                                     Map<String, String> codeOwnerMap, boolean overwrite) {
        String candidate = normalizeCodeOrFallback(preferredCode, itemId);
        String owner = codeOwnerMap.get(candidate);
        if (owner == null || (overwrite && owner.equalsIgnoreCase(itemId))) {
            codeOwnerMap.put(candidate, itemId);
            return candidate;
        }
        String base = candidate.substring(1, candidate.length() - 1);
        int idx = 2;
        while (true) {
            String alt = ":" + base + "_" + idx + ":";
            if (!codeOwnerMap.containsKey(alt)) {
                codeOwnerMap.put(alt, itemId);
                return alt;
            }
            idx++;
        }
    }

    private String normalizeCodeOrFallback(@Nullable String rawCode, String fallbackId) {
        if (rawCode != null && !rawCode.trim().isEmpty()) {
            String norm = StickerManager.normalizeCode(rawCode);
            if (VALID_CODE_PATTERN.matcher(norm).matches()) {
                return norm;
            }
            String inner = sanitizeId(rawCode);
            if (!inner.isEmpty()) {
                return ":" + inner + ":";
            }
        }
        String clean = sanitizeId(fallbackId);
        return ":" + (clean.isEmpty() ? "item" : clean) + ":";
    }

    private boolean isItemSkipped(String cleanId, Set<String> existingStickerIds, Set<String> existingEmojiIds, boolean overwrite) {
        return !overwrite && (existingStickerIds.contains(cleanId) || existingEmojiIds.contains(cleanId));
    }

    private void prepareSingleItem(String cleanId, ParsedGlyphEntry entry, BufferedImage primaryImage,
                                   boolean isAnimated, String detail, String requestedCategory,
                                   ImportOptions options, Set<String> existingStickerIds, Set<String> existingEmojiIds,
                                   List<ImportedItemPreview> previews, List<PreparedItem> preparedItems) {
        VisualItemType classifiedType = classifyEntry(entry, primaryImage, options.targetMode);
        boolean existsAny = existingStickerIds.contains(cleanId) || existingEmojiIds.contains(cleanId);

        if (existsAny && !options.overwrite) {
            previews.add(new ImportedItemPreview(cleanId, normalizeCodeOrFallback(entry.code, cleanId),
                    classifiedType.name(), requestedCategory, entry.sourceFormat, detail, isAnimated, "SKIPPED_DUPLICATE"));
            return;
        }

        PreparedItem prep = new PreparedItem();
        prep.id = cleanId;
        prep.entry = entry;
        prep.image = primaryImage;
        prep.type = classifiedType;
        prep.animated = isAnimated;
        prep.overwrite = existsAny;
        prep.detail = detail;
        preparedItems.add(prep);
    }

    private ParsedGlyphEntry cloneEntryForCell(ParsedGlyphEntry parent, String cellId, @Nullable String cellRawCode, String detail) {
        ParsedGlyphEntry e = new ParsedGlyphEntry();
        e.rawId = cellId;
        e.code = normalizeCodeOrFallback(cellRawCode, cellId);
        e.displayName = null;
        e.textureRef = detail;
        e.yamlNamespace = parent.yamlNamespace;
        e.sourceCategoryHint = parent.sourceCategoryHint;
        e.permission = parent.permission;
        e.fontHeight = parent.fontHeight;
        e.fontAscent = parent.fontAscent;
        e.rows = 1;
        e.cols = 1;
        e.explicitEmojiHint = parent.explicitEmojiHint;
        e.explicitStickerHint = parent.explicitStickerHint;
        e.animatedHint = false;
        e.sourceFormat = parent.sourceFormat;
        return e;
    }

    public static String resolveDirectUrl(String rawUrl) {
        if (rawUrl == null) return "";
        Matcher matcher = GOOGLE_DRIVE_PATTERN.matcher(rawUrl);
        if (matcher.find()) {
            String fileId = matcher.group(1);
            return "https://drive.google.com/uc?export=download&id=" + fileId;
        }
        return rawUrl;
    }

    private void downloadFile(String urlString, File targetFile) throws IOException {
        downloadFileRecursive(urlString, targetFile, 0);
    }

    private void downloadFileRecursive(String urlString, File targetFile, int depth) throws IOException {
        if (depth > MAX_REDIRECTS) {
            throw new IOException("Too many HTTP redirects while downloading: " + urlString);
        }
        URL url = new URL(urlString);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setInstanceFollowRedirects(false);
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) VebaStickers/2.0");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);

        int responseCode = conn.getResponseCode();
        if (responseCode == HttpURLConnection.HTTP_MOVED_TEMP
                || responseCode == HttpURLConnection.HTTP_MOVED_PERM
                || responseCode == HttpURLConnection.HTTP_SEE_OTHER
                || responseCode == 307 || responseCode == 308) {
            String location = conn.getHeaderField("Location");
            conn.disconnect();
            if (location == null || location.isEmpty()) {
                throw new IOException("HTTP redirect missing Location header from " + urlString);
            }
            URL resolved = new URL(url, location);
            downloadFileRecursive(resolved.toString(), targetFile, depth + 1);
            return;
        }

        if (responseCode != HttpURLConnection.HTTP_OK) {
            String msg = conn.getResponseMessage();
            conn.disconnect();
            throw new IOException("HTTP server returned error response: " + responseCode + " " + msg);
        }

        String contentType = conn.getContentType();
        try (InputStream in = conn.getInputStream();
             ByteArrayOutputStream bufferStream = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("text/html")) {
                while ((bytesRead = in.read(buffer)) != -1) {
                    bufferStream.write(buffer, 0, bytesRead);
                }
                String html = bufferStream.toString(StandardCharsets.UTF_8);
                Matcher confirmMatcher = GOOGLE_CONFIRM_PATTERN.matcher(html);
                if (urlString.contains("drive.google.com") && confirmMatcher.find() && !urlString.contains("confirm=")) {
                    String confirm = confirmMatcher.group(1);
                    String nextUrl = urlString + (urlString.contains("?") ? "&" : "?") + "confirm=" + confirm;
                    conn.disconnect();
                    downloadFileRecursive(nextUrl, targetFile, depth + 1);
                    return;
                }
                throw new IOException("Remote URL returned an HTML page instead of a binary ZIP/PNG file.");
            }

            try (FileOutputStream out = new FileOutputStream(targetFile)) {
                while ((bytesRead = in.read(buffer)) != -1) {
                    out.write(buffer, 0, bytesRead);
                }
            }
        } finally {
            conn.disconnect();
        }
    }

    private void unzip(File zipFile, File destDir) throws IOException {
        Path destPath = destDir.toPath().toAbsolutePath().normalize();
        byte[] buffer = new byte[8192];
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                Path newPath = destPath.resolve(entry.getName()).normalize();
                if (!newPath.startsWith(destPath)) {
                    throw new IOException("Bad zip entry (Zip Slip blocked): " + entry.getName());
                }
                File newFile = newPath.toFile();
                if (entry.isDirectory()) {
                    newFile.mkdirs();
                } else {
                    File parent = newFile.getParentFile();
                    if (parent != null && !parent.exists()) {
                        parent.mkdirs();
                    }
                    try (FileOutputStream fos = new FileOutputStream(newFile)) {
                        int len;
                        while ((len = zis.read(buffer)) > 0) {
                            fos.write(buffer, 0, len);
                        }
                    }
                }
                zis.closeEntry();
            }
        }
    }

    private List<File> collectFontJsons(File rootDir) {
        List<File> out = new ArrayList<>();
        File assetsDir = new File(rootDir, "assets");
        if (!assetsDir.isDirectory()) return out;
        File[] namespaces = assetsDir.listFiles(File::isDirectory);
        if (namespaces == null) return out;
        for (File ns : namespaces) {
            File fontDir = new File(ns, "font");
            if (fontDir.isDirectory()) {
                collectFiles(fontDir, out, ".json");
            }
        }
        return out;
    }

    private void collectRawImages(File dir, List<File> list) {
        if (!dir.exists()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File f : files) {
            if (f.isDirectory()) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                if ("ui".equals(n) || "container".equals(n) || "import_backups".equals(n)) continue;
                collectRawImages(f, list);
            } else {
                String n = f.getName().toLowerCase(Locale.ROOT);
                if (n.equals("pack.png") || n.equals("gui_mega_bg.png")
                        || n.startsWith("unicode_page_") || n.startsWith("glyph_")) {
                    continue;
                }
                if (n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".webp")) {
                    list.add(f);
                }
            }
        }
    }

    private void collectFiles(File dir, List<File> out, String... extensions) {
        if (!dir.exists()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File f : files) {
            if (f.isDirectory()) {
                collectFiles(f, out, extensions);
            } else {
                String lower = f.getName().toLowerCase(Locale.ROOT);
                for (String ext : extensions) {
                    if (lower.endsWith(ext)) {
                        out.add(f);
                        break;
                    }
                }
            }
        }
    }

    private int countFilesWithExtension(File dir, String ext) {
        List<File> out = new ArrayList<>();
        collectFiles(dir, out, ext);
        return out.size();
    }

    @Nullable
    private File findFileByName(File dir, String targetFileName) {
        if (!dir.exists()) return null;
        File[] files = dir.listFiles();
        if (files == null) return null;
        for (File f : files) {
            if (f.isDirectory()) {
                File found = findFileByName(f, targetFileName);
                if (found != null) return found;
            } else if (f.getName().equalsIgnoreCase(targetFileName)) {
                return f;
            }
        }
        return null;
    }

    @Nullable
    private YamlConfiguration safeLoadYaml(File file) {
        try {
            return YamlConfiguration.loadConfiguration(file);
        } catch (Exception e) {
            return null;
        }
    }

    @Nullable
    private String inferItemsAdderNamespaceFromPath(File rootDir, File ymlFile) {
        Path root = rootDir.toPath().toAbsolutePath().normalize();
        Path yml = ymlFile.toPath().toAbsolutePath().normalize();
        if (yml.startsWith(root)) {
            Path rel = root.relativize(yml);
            if (rel.getNameCount() >= 2 && "contents".equalsIgnoreCase(rel.getName(0).toString())) {
                return rel.getName(1).toString();
            }
        }
        return null;
    }

    @Nullable
    private String inferHintFromPath(File rootDir, File imgFile) {
        File parent = imgFile.getParentFile();
        if (parent != null && !parent.equals(rootDir)) {
            return parent.getName();
        }
        return null;
    }

    private void deleteRecursively(File file) {
        if (file.isDirectory()) {
            File[] files = file.listFiles();
            if (files != null) {
                for (File child : files) {
                    deleteRecursively(child);
                }
            }
        }
        file.delete();
    }

    private String sanitizeId(String name) {
        if (name == null) return "";
        String cleaned = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_").replaceAll("_+", "_");
        while (cleaned.startsWith("_")) cleaned = cleaned.substring(1);
        while (cleaned.endsWith("_")) cleaned = cleaned.substring(0, cleaned.length() - 1);
        return cleaned;
    }

    private String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private String stripImageExtension(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (String ext : new String[]{".png", ".jpg", ".jpeg", ".webp"}) {
            if (lower.endsWith(ext)) {
                return name.substring(0, name.length() - ext.length());
            }
        }
        return name;
    }

    private String extractFilename(String path) {
        String norm = path.replace('\\', '/');
        int slash = norm.lastIndexOf('/');
        return slash >= 0 ? norm.substring(slash + 1) : norm;
    }

    private String formatDisplayName(String id) {
        String[] parts = id.replace('_', ' ').replace('-', ' ').split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1).toLowerCase(Locale.ROOT)).append(" ");
        }
        String out = sb.toString().trim();
        return out.isEmpty() ? id : out;
    }

    private String capitalize(String text) {
        if (text == null || text.isEmpty()) return text;
        return Character.toUpperCase(text.charAt(0)) + text.substring(1).toLowerCase(Locale.ROOT);
    }

    private static class PreparedItem {
        String id;
        String code;
        String targetCategory;
        ParsedGlyphEntry entry;
        BufferedImage image;
        VisualItemType type;
        boolean animated;
        boolean overwrite;
        String detail;
    }
}
