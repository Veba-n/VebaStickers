package com.veba.sticker.manager;

import com.veba.sticker.command.StickerAdminCommand;
import com.veba.sticker.util.ImageProcessor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

public class PackImportManagerTest {

    @TempDir
    File tempRoot;

    private void writePng(File file, int w, int h, Color color) throws IOException {
        if (file.getParentFile() != null) file.getParentFile().mkdirs();
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, w, h);
        g.dispose();
        ImageIO.write(img, "PNG", file);
    }

    private void writeText(File file, String content) throws IOException {
        if (file.getParentFile() != null) file.getParentFile().mkdirs();
        Files.writeString(file.toPath(), content, StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("Google Drive URL Transformation Test")
    void testGoogleDriveUrlTransformation() {
        String driveFileUrl = "https://drive.google.com/file/d/1a2b3c4d5e6f7g8h9/view?usp=sharing";
        String directUrl = PackImportManager.resolveDirectUrl(driveFileUrl);
        assertEquals("https://drive.google.com/uc?export=download&id=1a2b3c4d5e6f7g8h9", directUrl);

        String openIdUrl = "https://drive.google.com/open?id=1xyz987abc";
        String directOpenId = PackImportManager.resolveDirectUrl(openIdUrl);
        assertEquals("https://drive.google.com/uc?export=download&id=1xyz987abc", directOpenId);

        String directZip = "https://example.com/stickers/vip_pack.zip";
        assertEquals(directZip, PackImportManager.resolveDirectUrl(directZip));
    }

    @Test
    @DisplayName("CLI Import Flag Parser supports positional and --as / --dry-run / --overwrite flags")
    void testCliFlagParsing() {
        String[] args = {
                "import", "itemsadder", "vip_pack",
                "--as", "emoji",
                "--dry-run",
                "--overwrite",
                "--perm", "none",
                "--name", "<gold>VIP", "Emojis</gold>"
        };
        PackImportManager.ImportOptions opts = StickerAdminCommand.parseImportArgs(args);
        assertEquals("itemsadder", opts.rawSource);
        assertEquals("vip_pack", opts.categoryId);
        assertEquals(PackImportManager.ImportTargetMode.EMOJI, opts.targetMode);
        assertTrue(opts.dryRun);
        assertTrue(opts.overwrite);
        assertEquals("none", opts.permission);
        assertEquals("<gold>VIP Emojis</gold>", opts.categoryDisplayName);
    }

    @Test
    @DisplayName("Animated .mcmeta primary frame extraction picks configured first frame")
    void testAnimatedMcmetaFrameExtraction() throws IOException {
        File texFile = new File(tempRoot, "animated_badge.png");
        File mcmetaFile = new File(tempRoot, "animated_badge.png.mcmeta");

        // 16x48 vertical sprite strip (3 frames of 16x16: RED, GREEN, BLUE)
        BufferedImage strip = new BufferedImage(16, 48, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = strip.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 16, 16);
        g.setColor(Color.GREEN);
        g.fillRect(0, 16, 16, 16);
        g.setColor(Color.BLUE);
        g.fillRect(0, 32, 16, 16);
        g.dispose();
        ImageIO.write(strip, "PNG", texFile);

        // Specify frame 1 (GREEN) as first frame
        writeText(mcmetaFile, "{ \"animation\": { \"frametime\": 2, \"frames\": [1, 2, 0] } }");

        BufferedImage frame = ImageProcessor.extractPrimaryFrame(strip, mcmetaFile);
        assertEquals(16, frame.getWidth());
        assertEquals(16, frame.getHeight());
        assertEquals(Color.GREEN.getRGB(), frame.getRGB(8, 8));
    }

    @Test
    @DisplayName("ItemsAdder plugin auto-detection, smart classification (--as auto), and .mcmeta migration")
    void testItemsAdderAutoMigrationAndSmartClassification() throws IOException {
        File pluginsDir = new File(tempRoot, "plugins");
        File vebaData = new File(pluginsDir, "VebaStickers");
        File iaDir = new File(pluginsDir, "ItemsAdder");

        writeText(new File(iaDir, "contents/custom_pack/configs/chat.yml"),
                "info:\n" +
                "  namespace: custom_pack\n" +
                "font_images:\n" +
                "  ia_smile:\n" +
                "    path: \"font/ia_smile.png\"\n" +
                "    scale_ratio: 9\n" +
                "    y_position: 7\n" +
                "    permission: \"ia.chat.smile\"\n" +
                "  ia_boss_sticker:\n" +
                "    path: \"stickers/ia_boss_sticker.png\"\n" +
                "    scale_ratio: 56\n" +
                "    y_position: 7\n" +
                "  ia_anim_flame:\n" +
                "    path: \"font/ia_anim_flame.png\"\n" +
                "    scale_ratio: 10\n" +
                "    y_position: 8\n");

        writePng(new File(iaDir, "contents/custom_pack/resourcepack/assets/custom_pack/textures/font/ia_smile.png"), 16, 16, Color.YELLOW);
        writePng(new File(iaDir, "contents/custom_pack/resourcepack/assets/custom_pack/textures/stickers/ia_boss_sticker.png"), 128, 128, Color.MAGENTA);

        // Animated 16x32 vertical strip + mcmeta
        BufferedImage animStrip = new BufferedImage(16, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = animStrip.createGraphics();
        g.setColor(Color.ORANGE);
        g.fillRect(0, 0, 16, 16);
        g.setColor(Color.CYAN);
        g.fillRect(0, 16, 16, 16);
        g.dispose();
        File animPng = new File(iaDir, "contents/custom_pack/resourcepack/assets/custom_pack/textures/font/ia_anim_flame.png");
        animPng.getParentFile().mkdirs();
        ImageIO.write(animStrip, "PNG", animPng);
        writeText(new File(animPng.getParentFile(), "ia_anim_flame.png.mcmeta"), "{ \"animation\": { \"frametime\": 3 } }");

        PackImportManager importer = new PackImportManager(vebaData, null);
        List<PackImportManager.DetectedPluginSource> detected = importer.detectAvailableSources();
        assertEquals(1, detected.size());
        assertEquals(PackImportManager.ImportSourceType.ITEMSADDER, detected.get(0).type);
        assertEquals(3, detected.get(0).estimatedEntriesCount);

        // 1. Dry-run preview must NOT write stickers.yml or emojis.yml
        PackImportManager.ImportOptions dryOpts = new PackImportManager.ImportOptions();
        dryOpts.rawSource = "itemsadder";
        dryOpts.categoryId = "ia_migrated";
        dryOpts.dryRun = true;

        PackImportManager.ImportResult dryRes = importer.importAdvancedSync(dryOpts);
        assertTrue(dryRes.success);
        assertTrue(dryRes.dryRun);
        assertEquals(1, dryRes.stickerCount);
        assertEquals(2, dryRes.emojiCount);
        assertEquals(1, dryRes.animatedMcmetaCount);
        assertFalse(new File(vebaData, "stickers.yml").exists());
        assertFalse(new File(vebaData, "emojis.yml").exists());

        // 2. Real import
        PackImportManager.ImportOptions liveOpts = new PackImportManager.ImportOptions();
        liveOpts.rawSource = "itemsadder";
        liveOpts.categoryId = "ia_migrated";
        liveOpts.dryRun = false;

        PackImportManager.ImportResult liveRes = importer.importAdvancedSync(liveOpts);
        assertTrue(liveRes.success, liveRes.errorMessage);
        assertEquals(3, liveRes.importedCount);
        assertEquals(1, liveRes.stickerCount);
        assertEquals(2, liveRes.emojiCount);
        assertNotNull(liveRes.backupId);

        YamlConfiguration stickersCfg = YamlConfiguration.loadConfiguration(new File(vebaData, "stickers.yml"));
        YamlConfiguration emojisCfg = YamlConfiguration.loadConfiguration(new File(vebaData, "emojis.yml"));

        assertTrue(stickersCfg.contains("stickers.ia_boss_sticker"));
        assertTrue(emojisCfg.contains("emojis.ia_smile"));
        assertTrue(emojisCfg.contains("emojis.ia_anim_flame"));
        assertEquals("ia.chat.smile", emojisCfg.getString("emojis.ia_smile.permission"));
        assertEquals("ia_migrated", stickersCfg.getString("stickers.ia_boss_sticker.category"));
        assertEquals("ia_migrated_emojis", emojisCfg.getString("emojis.ia_smile.category"));

        // Verify extracted primary frame for animated emoji is square 16x16
        File importedAnim = new File(vebaData, "resource_pack/assets/minecraft/textures/font/emojis/ia_anim_flame.png");
        assertTrue(importedAnim.exists());
        BufferedImage importedAnimImg = ImageIO.read(importedAnim);
        assertEquals(16, importedAnimImg.getWidth());
        assertEquals(16, importedAnimImg.getHeight());
        assertEquals(Color.ORANGE.getRGB(), importedAnimImg.getRGB(8, 8));

        // 3. Duplicate protection: re-running without --overwrite skips all 3
        PackImportManager.ImportResult dupRes = importer.importAdvancedSync(liveOpts);
        assertFalse(dupRes.success);
        assertEquals(3, dupRes.skippedCount);

        // 4. Rollback restores clean pre-import state
        PackImportManager.ImportResult rbRes = importer.rollbackImportSync(liveRes.backupId);
        assertTrue(rbRes.success, rbRes.errorMessage);
        assertFalse(new File(vebaData, "stickers.yml").exists());
        assertFalse(new File(vebaData, "emojis.yml").exists());
        assertFalse(importedAnim.exists());
    }

    @Test
    @DisplayName("Oraxen and Nexo ZIP archive migration with wrapper directory and placeholders")
    void testOraxenAndNexoZipMigration() throws IOException {
        File pluginsDir = new File(tempRoot, "plugins");
        File vebaData = new File(pluginsDir, "VebaStickers");

        // Create Oraxen ZIP wrapped inside a top-level folder
        File zipFile = new File(vebaData, "imports/oraxen_pack.zip");
        zipFile.getParentFile().mkdirs();

        File staging = new File(tempRoot, "oraxen_staging");
        writeText(new File(staging, "MyOraxenPack/glyphs/reactions.yml"),
                "orx_gg:\n" +
                "  texture: reactions/gg.png\n" +
                "  ascent: 7\n" +
                "  height: 9\n" +
                "  placeholders:\n" +
                "    - \":gg_orx:\"\n" +
                "orx_dragon:\n" +
                "  texture: stickers/dragon.png\n" +
                "  ascent: 8\n" +
                "  height: 48\n");
        writePng(new File(staging, "MyOraxenPack/pack/textures/reactions/gg.png"), 16, 16, Color.GREEN);
        writePng(new File(staging, "MyOraxenPack/pack/textures/stickers/dragon.png"), 128, 128, Color.BLUE);

        zipDirectory(staging, zipFile);

        PackImportManager importer = new PackImportManager(vebaData, null);
        PackImportManager.ImportOptions opts = new PackImportManager.ImportOptions();
        opts.rawSource = "oraxen_pack.zip";
        opts.categoryId = "orx_pack";

        PackImportManager.ImportResult res = importer.importAdvancedSync(opts);
        assertTrue(res.success, res.errorMessage);
        assertEquals(PackImportManager.ImportSourceType.ORAXEN, res.detectedSourceType);
        assertEquals(1, res.emojiCount);
        assertEquals(1, res.stickerCount);

        YamlConfiguration emojisCfg = YamlConfiguration.loadConfiguration(new File(vebaData, "emojis.yml"));
        assertEquals(":gg_orx:", emojisCfg.getString("emojis.orx_gg.code"));
        assertTrue(new File(vebaData, "resource_pack/assets/minecraft/textures/item/stickers/orx_dragon.png").exists());

        // Also test Nexo plugin directory
        File nexoDir = new File(pluginsDir, "Nexo");
        writeText(new File(nexoDir, "glyphs/ranks.yml"),
                "nexo_vip:\n" +
                "  texture: nexo:ranks/vip.png\n" +
                "  ascent: 7\n" +
                "  height: 9\n" +
                "  is_emoji: true\n");
        writePng(new File(nexoDir, "pack/assets/nexo/textures/ranks/vip.png"), 32, 9, Color.ORANGE);

        PackImportManager.ImportOptions nexoOpts = new PackImportManager.ImportOptions();
        nexoOpts.rawSource = "nexo";
        nexoOpts.categoryId = "nexo_ranks";

        PackImportManager.ImportResult nexoRes = importer.importAdvancedSync(nexoOpts);
        assertTrue(nexoRes.success, nexoRes.errorMessage);
        assertEquals(PackImportManager.ImportSourceType.NEXO, nexoRes.detectedSourceType);
        assertEquals(1, nexoRes.emojiCount);

        YamlConfiguration emojisAfterNexo = YamlConfiguration.loadConfiguration(new File(vebaData, "emojis.yml"));
        assertTrue(emojisAfterNexo.contains("emojis.nexo_vip"));
        // Verify no Unicode collision between Oraxen and Nexo imported emojis
        assertNotEquals(emojisAfterNexo.getString("emojis.orx_gg.unicode"),
                emojisAfterNexo.getString("emojis.nexo_vip.unicode"));
    }

    @Test
    @DisplayName("Vanilla ResourcePack font JSON bitmap grid slicing and Zip Slip protection")
    void testResourcePackFontJsonAndZipSlipGuard() throws IOException {
        File pluginsDir = new File(tempRoot, "plugins");
        File vebaData = new File(pluginsDir, "VebaStickers");
        File rpDir = new File(tempRoot, "vanilla_rp");

        // 2x2 bitmap grid (32x32) with 3 filled cells and 1 empty cell
        BufferedImage sheet = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sheet.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 16, 16);
        g.setColor(Color.BLUE);
        g.fillRect(16, 0, 16, 16);
        g.setColor(Color.GREEN);
        g.fillRect(0, 16, 16, 16);
        // (16, 16) left transparent intentionally
        g.dispose();
        File texFile = new File(rpDir, "assets/minecraft/textures/font/emoji_sheet.png");
        texFile.getParentFile().mkdirs();
        ImageIO.write(sheet, "PNG", texFile);

        writeText(new File(rpDir, "assets/minecraft/font/default.json"),
                "{\n" +
                "  \"providers\": [\n" +
                "    {\n" +
                "      \"type\": \"bitmap\",\n" +
                "      \"file\": \"minecraft:font/emoji_sheet.png\",\n" +
                "      \"ascent\": 7,\n" +
                "      \"height\": 9,\n" +
                "      \"chars\": [\"\\uE001\\uE002\", \"\\uE003\\uE004\"]\n" +
                "    }\n" +
                "  ]\n" +
                "}");

        PackImportManager importer = new PackImportManager(vebaData, null);
        PackImportManager.ImportOptions opts = new PackImportManager.ImportOptions();
        opts.rawSource = rpDir.getAbsolutePath();
        opts.categoryId = "rp_emojis";
        opts.targetMode = PackImportManager.ImportTargetMode.AUTO;

        PackImportManager.ImportResult res = importer.importAdvancedSync(opts);
        assertTrue(res.success, res.errorMessage);
        assertEquals(PackImportManager.ImportSourceType.RESOURCE_PACK, res.detectedSourceType);
        // Only the 3 non-transparent cells should be imported!
        assertEquals(3, res.emojiCount);
        assertEquals(0, res.stickerCount);

        // Verify Zip Slip archive is rejected safely
        File evilZip = new File(tempRoot, "evil.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(evilZip))) {
            zos.putNextEntry(new ZipEntry("../../outside.png"));
            zos.write(new byte[]{1, 2, 3});
            zos.closeEntry();
        }
        PackImportManager.ImportOptions evilOpts = new PackImportManager.ImportOptions();
        evilOpts.rawSource = evilZip.getAbsolutePath();
        PackImportManager.ImportResult evilRes = importer.importAdvancedSync(evilOpts);
        assertFalse(evilRes.success);
        assertTrue(evilRes.errorMessage != null && evilRes.errorMessage.contains("Zip Slip"));
    }

    @Test
    @DisplayName("Overwrite mode preserves backup of overwritten textures and rollback restores them")
    void testOverwriteAndLosslessRollback() throws IOException {
        File pluginsDir = new File(tempRoot, "plugins");
        File vebaData = new File(pluginsDir, "VebaStickers");
        File srcDir = new File(tempRoot, "src_pack");
        writePng(new File(srcDir, "gem.png"), 16, 16, Color.BLUE);

        PackImportManager importer = new PackImportManager(vebaData, null);

        // Initial import forced as sticker
        PackImportManager.ImportOptions first = new PackImportManager.ImportOptions();
        first.rawSource = srcDir.getAbsolutePath();
        first.categoryId = "gems";
        first.targetMode = PackImportManager.ImportTargetMode.STICKER;
        PackImportManager.ImportResult r1 = importer.importAdvancedSync(first);
        assertTrue(r1.success);
        assertEquals(1, r1.stickerCount);

        File texOut = new File(vebaData, "resource_pack/assets/minecraft/textures/item/stickers/gem.png");
        assertTrue(texOut.exists());
        BufferedImage img1 = ImageIO.read(texOut);
        assertEquals(Color.BLUE.getRGB(), img1.getRGB(64, 64));

        // Update source texture to RED and import with --overwrite
        writePng(new File(srcDir, "gem.png"), 16, 16, Color.RED);
        PackImportManager.ImportOptions second = new PackImportManager.ImportOptions();
        second.rawSource = srcDir.getAbsolutePath();
        second.categoryId = "gems";
        second.targetMode = PackImportManager.ImportTargetMode.STICKER;
        second.overwrite = true;
        PackImportManager.ImportResult r2 = importer.importAdvancedSync(second);
        assertTrue(r2.success);
        BufferedImage img2 = ImageIO.read(texOut);
        assertEquals(Color.RED.getRGB(), img2.getRGB(64, 64));

        // Rollback second import -> texture must revert back to BLUE!
        PackImportManager.ImportResult rb = importer.rollbackImportSync(r2.backupId);
        assertTrue(rb.success);
        BufferedImage imgRestored = ImageIO.read(texOut);
        assertEquals(Color.BLUE.getRGB(), imgRestored.getRGB(64, 64));
    }

    @Test
    @DisplayName("Oraxen/Nexo rows x columns bitmap sheet slicing and nested chat.placeholders")
    void testOraxenMultiGlyphRowsColsAndChatPlaceholders() throws IOException {
        File pluginsDir = new File(tempRoot, "plugins");
        File vebaData = new File(pluginsDir, "VebaStickers");
        File oraxenDir = new File(pluginsDir, "Oraxen");

        // 2x2 grid (32x32) with 3 visible icons and 1 empty cell
        BufferedImage sheet = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sheet.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 16, 16);
        g.setColor(Color.GREEN);
        g.fillRect(16, 0, 16, 16);
        g.setColor(Color.BLUE);
        g.fillRect(0, 16, 16, 16);
        g.dispose();
        File sheetPng = new File(oraxenDir, "pack/textures/badges/sheet.png");
        sheetPng.getParentFile().mkdirs();
        ImageIO.write(sheet, "PNG", sheetPng);

        writeText(new File(oraxenDir, "glyphs/badges.yml"),
                "badge_sheet:\n" +
                "  texture: badges/sheet.png\n" +
                "  ascent: 7\n" +
                "  height: 9\n" +
                "  rows: 2\n" +
                "  columns: 2\n" +
                "  chat:\n" +
                "    placeholders:\n" +
                "      - \":badge_vip:\"\n" +
                "      - \":badge_mvp:\"\n" +
                "      - \":badge_mod:\"\n" +
                "      - \":badge_empty:\"\n");

        PackImportManager importer = new PackImportManager(vebaData, null);
        PackImportManager.ImportOptions opts = new PackImportManager.ImportOptions();
        opts.rawSource = "oraxen";
        opts.categoryId = "badges";

        PackImportManager.ImportResult res = importer.importAdvancedSync(opts);
        assertTrue(res.success, res.errorMessage);
        assertEquals(3, res.emojiCount);
        assertEquals(0, res.stickerCount);

        YamlConfiguration emojisCfg = YamlConfiguration.loadConfiguration(new File(vebaData, "emojis.yml"));
        assertTrue(emojisCfg.contains("emojis.badge_vip"));
        assertTrue(emojisCfg.contains("emojis.badge_mvp"));
        assertTrue(emojisCfg.contains("emojis.badge_mod"));
        assertFalse(emojisCfg.contains("emojis.badge_empty"));
    }

    @Test
    @DisplayName("Overwrite type switch (Sticker -> Emoji) cleans stale sticker texture and rollback restores it")
    void testOverwriteTypeSwitchAndCliFlagsBeforeSource() throws IOException {
        File pluginsDir = new File(tempRoot, "plugins");
        File vebaData = new File(pluginsDir, "VebaStickers");
        File srcDir = new File(tempRoot, "itemsadder_rp_backup");

        // Vanilla RP inside a folder whose name contains 'itemsadder' should still detect as RESOURCE_PACK
        BufferedImage iconImg = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = iconImg.createGraphics();
        g.setColor(Color.CYAN);
        g.fillRect(0, 0, 16, 16);
        g.dispose();
        File rpTex = new File(srcDir, "assets/minecraft/textures/font/gem_icon.png");
        rpTex.getParentFile().mkdirs();
        ImageIO.write(iconImg, "PNG", rpTex);
        writeText(new File(srcDir, "assets/minecraft/font/default.json"),
                "{ \"providers\": [ { \"type\": \"bitmap\", \"file\": \"minecraft:font/gem_icon.png\", \"ascent\": 7, \"height\": 9, \"chars\": [\"\\uE010\"] } ] }");

        PackImportManager importer = new PackImportManager(vebaData, null);

        // 1. Import as STICKER first
        PackImportManager.ImportOptions asSticker = new PackImportManager.ImportOptions();
        asSticker.rawSource = srcDir.getAbsolutePath();
        asSticker.categoryId = "gems";
        asSticker.targetMode = PackImportManager.ImportTargetMode.STICKER;
        PackImportManager.ImportResult r1 = importer.importAdvancedSync(asSticker);
        assertTrue(r1.success);
        assertEquals(PackImportManager.ImportSourceType.RESOURCE_PACK, r1.detectedSourceType);
        File stickerPng = new File(vebaData, "resource_pack/assets/minecraft/textures/item/stickers/gem_icon.png");
        assertTrue(stickerPng.exists());

        // 2. Overwrite as EMOJI -> stale stickerPng must be cleaned and emojis.yml populated
        PackImportManager.ImportOptions asEmoji = new PackImportManager.ImportOptions();
        asEmoji.rawSource = srcDir.getAbsolutePath();
        asEmoji.categoryId = "gems";
        asEmoji.targetMode = PackImportManager.ImportTargetMode.EMOJI;
        asEmoji.overwrite = true;
        PackImportManager.ImportResult r2 = importer.importAdvancedSync(asEmoji);
        assertTrue(r2.success, r2.errorMessage);
        assertFalse(stickerPng.exists());
        File emojiPng = new File(vebaData, "resource_pack/assets/minecraft/textures/font/emojis/gem_icon.png");
        assertTrue(emojiPng.exists());

        // 3. Rollback second import -> stickerPng and stickers.yml must be restored!
        PackImportManager.ImportResult rb = importer.rollbackImportSync(r2.backupId);
        assertTrue(rb.success);
        assertTrue(stickerPng.exists());
        assertFalse(emojiPng.exists());
        YamlConfiguration stickersCfg = YamlConfiguration.loadConfiguration(new File(vebaData, "stickers.yml"));
        assertTrue(stickersCfg.contains("stickers.gem_icon"));

        // 4. Verify CLI flags before source and standalone --dry-run
        PackImportManager.ImportOptions preFlag = StickerAdminCommand.parseImportArgs(new String[]{"import", "--dry-run", "itemsadder", "vip"});
        assertTrue(preFlag.dryRun);
        assertEquals("itemsadder", preFlag.rawSource);
        assertEquals("vip", preFlag.categoryId);

        PackImportManager.ImportOptions soloFlag = StickerAdminCommand.parseImportArgs(new String[]{"import", "--dry-run"});
        assertTrue(soloFlag.dryRun);
        assertEquals("auto", soloFlag.rawSource);
    }

    @Test
    @DisplayName("CLI Import Parser handles source-type + <zip/url/path> + shifted [category/perm/name] while preserving source-type + <category>")
    void testCliSourceTypeWithExplicitTargetVsPlainCategory() throws IOException {
        // 1. Source keyword + remote URL + shifted category, perm, display name
        PackImportManager.ImportOptions urlOpts = StickerAdminCommand.parseImportArgs(new String[]{
                "import", "itemsadder", "https://example.com/ia_pack.zip", "vip_cat", "veba.vip", "<gold>VIP", "Pack</gold>"
        });
        assertEquals(PackImportManager.ImportSourceType.ITEMSADDER, urlOpts.sourceType);
        assertEquals("https://example.com/ia_pack.zip", urlOpts.rawSource);
        assertEquals("vip_cat", urlOpts.categoryId);
        assertEquals("veba.vip", urlOpts.permission);
        assertEquals("<gold>VIP Pack</gold>", urlOpts.categoryDisplayName);

        // 2. Source keyword + .zip filename + shifted category
        PackImportManager.ImportOptions zipOpts = StickerAdminCommand.parseImportArgs(new String[]{
                "import", "oraxen", "oraxen_pack.zip", "orx_cat"
        });
        assertEquals(PackImportManager.ImportSourceType.ORAXEN, zipOpts.sourceType);
        assertEquals("oraxen_pack.zip", zipOpts.rawSource);
        assertEquals("orx_cat", zipOpts.categoryId);

        // 3. Source keyword + relative path without category
        PackImportManager.ImportOptions pathOpts = StickerAdminCommand.parseImportArgs(new String[]{
                "import", "nx", "packs/nexo_custom"
        });
        assertEquals(PackImportManager.ImportSourceType.NEXO, pathOpts.sourceType);
        assertEquals("packs/nexo_custom", pathOpts.rawSource);
        assertNull(pathOpts.categoryId);

        // 4. ResourcePack keyword + Windows path .mcpack + shifted category + flags
        PackImportManager.ImportOptions rpOpts = StickerAdminCommand.parseImportArgs(new String[]{
                "import", "rp", "C:\\packs\\vanilla.mcpack", "rp_cat", "--as", "emoji", "--dry-run"
        });
        assertEquals(PackImportManager.ImportSourceType.RESOURCE_PACK, rpOpts.sourceType);
        assertEquals("C:\\packs\\vanilla.mcpack", rpOpts.rawSource);
        assertEquals("rp_cat", rpOpts.categoryId);
        assertEquals(PackImportManager.ImportTargetMode.EMOJI, rpOpts.targetMode);
        assertTrue(rpOpts.dryRun);

        // 5. Source keyword + existing folder inside imports/ (resolved via dataFolder)
        File vebaData = new File(tempRoot, "plugins/VebaStickers");
        File importsSubdir = new File(vebaData, "imports/custom_ia_folder");
        assertTrue(importsSubdir.mkdirs());
        PackImportManager.ImportOptions folderOpts = StickerAdminCommand.parseImportArgs(new String[]{
                "import", "ia", "custom_ia_folder", "ia_cat"
        }, vebaData);
        assertEquals(PackImportManager.ImportSourceType.ITEMSADDER, folderOpts.sourceType);
        assertEquals("custom_ia_folder", folderOpts.rawSource);
        assertEquals("ia_cat", folderOpts.categoryId);

        // 6. Preserve /vsa import itemsadder <category> when arg is a plain category ID
        PackImportManager.ImportOptions catOpts = StickerAdminCommand.parseImportArgs(new String[]{
                "import", "itemsadder", "vip_pack"
        }, vebaData);
        assertEquals(PackImportManager.ImportSourceType.AUTO, catOpts.sourceType);
        assertEquals("itemsadder", catOpts.rawSource);
        assertEquals("vip_pack", catOpts.categoryId);

        // 7. items_adder alias resolves to plugins/ItemsAdder when importing plain category
        File iaDir = new File(tempRoot, "plugins/ItemsAdder");
        writeText(new File(iaDir, "contents/pack/configs/emojis.yml"),
                "info:\n  namespace: pack\nfont_images:\n  ia_star:\n    path: \"font/ia_star.png\"\n    scale_ratio: 9\n    y_position: 7\n");
        writePng(new File(iaDir, "contents/pack/resourcepack/assets/pack/textures/font/ia_star.png"), 16, 16, Color.YELLOW);
        PackImportManager importer = new PackImportManager(vebaData, null);
        PackImportManager.ImportOptions aliasOpts = StickerAdminCommand.parseImportArgs(new String[]{
                "import", "items_adder", "vip_pack", "--dry-run"
        }, vebaData);
        assertEquals("items_adder", aliasOpts.rawSource);
        PackImportManager.ImportResult aliasRes = importer.importAdvancedSync(aliasOpts);
        assertTrue(aliasRes.success, aliasRes.errorMessage);
        assertEquals(1, aliasRes.emojiCount);
    }

    @Test
    @DisplayName("CLI Import Tab-Completion supports source keywords, explicit targets, pre-flags, and rollback snapshots")
    void testCliImportTabCompletion() throws IOException {
        File vebaData = new File(tempRoot, "plugins/VebaStickers");
        File importsSubdir = new File(vebaData, "imports/my_folder");
        assertTrue(importsSubdir.mkdirs());

        List<String> archives = List.of("ia_pack.zip", "my_folder");
        List<String> categories = List.of("default", "vip_pack");
        List<String> backups = List.of("20261203_120000_ia");

        // 1. Top-level /vsa import <TAB>
        List<String> root = StickerAdminCommand.completeImportArgs(
                new String[]{"import", ""}, vebaData, archives, categories, backups);
        assertTrue(root.containsAll(List.of("detect", "auto", "itemsadder", "oraxen", "nexo", "resourcepack", "rollback", "backups", "ia_pack.zip", "my_folder")));

        // 2. Leading flag prefix /vsa import --<TAB>
        List<String> rootFlags = StickerAdminCommand.completeImportArgs(
                new String[]{"import", "--"}, vebaData, archives, categories, backups);
        assertTrue(rootFlags.containsAll(List.of("--as", "--dry-run", "--overwrite", "--category")));

        // 3. After source keyword: /vsa import itemsadder <TAB> suggests local archives + auto + categories + flags
        List<String> afterKeyword = StickerAdminCommand.completeImportArgs(
                new String[]{"import", "itemsadder", ""}, vebaData, archives, categories, backups);
        assertTrue(afterKeyword.containsAll(List.of("ia_pack.zip", "my_folder", "auto", "vip_pack", "--dry-run")));

        // 4. After source keyword + explicit target: /vsa import itemsadder ia_pack.zip <TAB> shifts category suggestions to 4th slot
        List<String> afterTarget = StickerAdminCommand.completeImportArgs(
                new String[]{"import", "itemsadder", "ia_pack.zip", ""}, vebaData, archives, categories, backups);
        assertTrue(afterTarget.containsAll(List.of("auto", "default", "vip_pack", "--as")));
        assertFalse(afterTarget.contains("ia_pack.zip"));

        // 5. Flags placed BEFORE source keyword still shift properly: /vsa import --dry-run itemsadder my_folder <TAB>
        List<String> preFlag = StickerAdminCommand.completeImportArgs(
                new String[]{"import", "--dry-run", "itemsadder", "my_folder", ""}, vebaData, archives, categories, backups);
        assertTrue(preFlag.containsAll(List.of("auto", "vip_pack", "--overwrite")));

        // 6. Plain category after source keyword does NOT suggest another category: /vsa import itemsadder vip_pack <TAB>
        List<String> afterPlainCat = StickerAdminCommand.completeImportArgs(
                new String[]{"import", "itemsadder", "vip_pack", ""}, vebaData, archives, categories, backups);
        assertTrue(afterPlainCat.contains("--dry-run"));
        assertFalse(afterPlainCat.contains("vip_pack"));

        // 7. Rollback completion: /vsa import --dry-run? no, /vsa import rollback <TAB>
        List<String> rollback = StickerAdminCommand.completeImportArgs(
                new String[]{"import", "rollback", ""}, vebaData, archives, categories, backups);
        assertEquals(List.of("latest", "20261203_120000_ia"), rollback);

        // 8. Flag value completion: /vsa import itemsadder --as <TAB>
        List<String> asValues = StickerAdminCommand.completeImportArgs(
                new String[]{"import", "itemsadder", "--as", ""}, vebaData, archives, categories, backups);
        assertEquals(List.of("auto", "emoji", "sticker"), asValues);
    }

    private void zipDirectory(File sourceDir, File targetZip) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(targetZip))) {
            zipRecursive(sourceDir, sourceDir, zos);
        }
    }

    private void zipRecursive(File root, File current, ZipOutputStream zos) throws IOException {
        File[] files = current.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                zipRecursive(root, f, zos);
            } else {
                String rel = root.toPath().relativize(f.toPath()).toString().replace('\\', '/');
                zos.putNextEntry(new ZipEntry(rel));
                Files.copy(f.toPath(), zos);
                zos.closeEntry();
            }
        }
    }
}
