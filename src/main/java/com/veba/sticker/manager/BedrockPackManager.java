package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import org.jetbrains.annotations.NotNull;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class BedrockPackManager {

    private final StickerPlugin plugin;
    private final File bedrockPackDir;
    private final File outputMcPackFile;

    // Updated UUIDs to trigger fresh pack load on Bedrock clients
    private static final String HEADER_UUID = "a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d";
    private static final String MODULE_UUID = "b2c3d4e5-f6a7-5b8c-9d0e-1f2a3b4c5d6e";

    public BedrockPackManager(StickerPlugin plugin) {
        this.plugin = plugin;
        this.bedrockPackDir = new File(plugin.getDataFolder(), "bedrock_pack");
        this.outputMcPackFile = new File(plugin.getDataFolder(), "VebaStickers_Bedrock.mcpack");
        initDirs();
    }

    private void initDirs() {
        if (bedrockPackDir.exists()) {
            deleteDirectory(bedrockPackDir);
        }
        bedrockPackDir.mkdirs();
        new File(bedrockPackDir, "textures/font/stickers").mkdirs();
        new File(bedrockPackDir, "textures/font").mkdirs();
        new File(bedrockPackDir, "textures/items").mkdirs();
        new File(bedrockPackDir, "textures/stickers").mkdirs();
        new File(bedrockPackDir, "font").mkdirs();
    }

    private void deleteDirectory(File file) {
        if (file.isDirectory()) {
            File[] entries = file.listFiles();
            if (entries != null) {
                for (File entry : entries) {
                    deleteDirectory(entry);
                }
            }
        }
        file.delete();
    }

    /**
     * Calculates a deterministic SHA-256 hash of all active stickers, their metadata, and texture bytes.
     * If assets do not change, the hash, UUIDs, and version stay 100% identical, allowing Bedrock clients to use their local cache (0 MB download).
     */
    public String calculatePackContentHash() {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            List<Sticker> stickers = new ArrayList<>(plugin.getStickerManager().getAllStickers());
            stickers.sort(Comparator.comparing(Sticker::getId));

            byte[] buf = new byte[4096];
            for (Sticker s : stickers) {
                md.update(s.getId().getBytes(StandardCharsets.UTF_8));
                md.update(s.getCode().getBytes(StandardCharsets.UTF_8));
                md.update(s.getUnicode().getBytes(StandardCharsets.UTF_8));
                md.update(s.getLargeUnicode().getBytes(StandardCharsets.UTF_8));

                File png = findStickerSourcePng(s.getId());
                if (png != null && png.exists()) {
                    md.update(String.valueOf(png.length()).getBytes(StandardCharsets.UTF_8));
                    try (InputStream fis = new FileInputStream(png)) {
                        int r;
                        while ((r = fis.read(buf)) != -1) {
                            md.update(buf, 0, r);
                        }
                    } catch (Exception ignored) {}
                }
            }
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "veba_bedrock_pack_default";
        }
    }

    private File findStickerSourcePng(String stickerId) {
        List<File> searchDirs = new ArrayList<>();
        searchDirs.add(new File(plugin.getDataFolder(), "resource_pack/assets/minecraft/textures/font/stickers"));
        searchDirs.add(new File(plugin.getDataFolder(), "resource_pack/assets/minecraft/textures/font/emojis"));
        searchDirs.add(new File(plugin.getDataFolder(), "resource_pack/assets/minecraft/textures/item/stickers"));
        if (plugin.getDataFolder().getParentFile() != null && plugin.getDataFolder().getParentFile().getParentFile() != null) {
            searchDirs.add(new File(plugin.getDataFolder().getParentFile().getParentFile(), "sample_resource_pack/assets/minecraft/textures/font/stickers"));
            searchDirs.add(new File(plugin.getDataFolder().getParentFile().getParentFile(), "sample_resource_pack/assets/minecraft/textures/item/stickers"));
        }
        for (File dir : searchDirs) {
            File candidate = new File(dir, stickerId + ".png");
            if (candidate.exists()) return candidate;
        }

        // Check if extracted to cache or extract directly from JAR pack_template
        File cacheDir = new File(plugin.getDataFolder(), "cache/textures");
        File cached = new File(cacheDir, stickerId + ".png");
        if (cached.exists()) return cached;

        String[] jarPaths = {
                "pack_template/assets/minecraft/textures/item/stickers/" + stickerId + ".png",
                "pack_template/assets/minecraft/textures/font/stickers/" + stickerId + ".png",
                "pack_template/assets/minecraft/textures/font/emojis/" + stickerId + ".png",
                "assets/default_emojis/" + stickerId + ".png"
        };
        for (String jarPath : jarPaths) {
            try (InputStream in = plugin.getResource(jarPath)) {
                if (in != null) {
                    if (!cacheDir.exists()) cacheDir.mkdirs();
                    Files.copy(in, cached.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    return cached;
                }
            } catch (Exception ignored) {
            }
        }

        // If it's an emoji with fallback char, create fallback image
        Sticker item = plugin.getStickerManager().getStickerById(stickerId);
        if (item != null && item.isEmoji() && item.getFallbackChar() != null && !item.getFallbackChar().isEmpty()) {
            try {
                if (!cacheDir.exists()) cacheDir.mkdirs();
                BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2d = img.createGraphics();
                g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2d.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 24));
                FontMetrics fm = g2d.getFontMetrics();
                int x = (32 - fm.stringWidth(item.getFallbackChar())) / 2;
                int y = ((32 - fm.getHeight()) / 2) + fm.getAscent();
                g2d.setColor(Color.WHITE);
                g2d.drawString(item.getFallbackChar(), x, y);
                g2d.dispose();
                ImageIO.write(img, "PNG", cached);
                return cached;
            } catch (Exception ignored) {
            }
        }

        return null;
    }

    /**
     * Generates a native Bedrock .mcpack resource pack with valid manifest.json,
     * native font glyph sprite sheets (glyph_E1.png, glyph_E2.png, glyph_F0.png) avoiding Xbox controller button collisions.
     */
    public CompletableFuture<File> exportBedrockPackAsync() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                initDirs();

                // 1. Calculate deterministic content hash based on active sticker assets
                // If assets didn't change, version and UUIDs remain constant -> Mobile client uses local cache (0 MB download).
                // If assets changed (new stickers added), version and UUIDs update -> Mobile client downloads update once.
                String contentHash = calculatePackContentHash();
                int patchVersion = Math.abs(contentHash.hashCode() % 10000);
                String dynamicHeaderUuid = UUID.nameUUIDFromBytes(("VebaBedrockHeader_" + contentHash).getBytes(StandardCharsets.UTF_8)).toString();
                String dynamicModuleUuid = UUID.nameUUIDFromBytes(("VebaBedrockModule_" + contentHash).getBytes(StandardCharsets.UTF_8)).toString();

                File manifestFile = new File(bedrockPackDir, "manifest.json");
                String manifestContent = "{\n" +
                        "  \"format_version\": 2,\n" +
                        "  \"header\": {\n" +
                        "    \"description\": \"VebaStickers Bedrock Edition HD Pack v2.0." + patchVersion + "\",\n" +
                        "    \"name\": \"VebaStickers Bedrock\",\n" +
                        "    \"uuid\": \"" + dynamicHeaderUuid + "\",\n" +
                        "    \"version\": [2, 0, " + patchVersion + "],\n" +
                        "    \"min_engine_version\": [1, 16, 0]\n" +
                        "  },\n" +
                        "  \"modules\": [\n" +
                        "    {\n" +
                        "      \"description\": \"VebaStickers Font & Textures for Geyser/Bedrock\",\n" +
                        "      \"type\": \"resources\",\n" +
                        "      \"uuid\": \"" + dynamicModuleUuid + "\",\n" +
                        "      \"version\": [2, 0, " + patchVersion + "]\n" +
                        "    }\n" +
                        "  ]\n" +
                        "}";
                writeStringToFile(manifestFile, manifestContent);

                // 2. Copy textures exclusively for all active registered stickers
                File bedrockFontTextures = new File(bedrockPackDir, "textures/font/stickers");
                File bedrockItemTextures = new File(bedrockPackDir, "textures/items");
                File bedrockStickerTextures = new File(bedrockPackDir, "textures/stickers");

                List<String> textureListEntries = new ArrayList<>();
                List<Sticker> sortedStickers = new ArrayList<>(plugin.getStickerManager().getAllStickers());
                sortedStickers.sort(Comparator.comparing(Sticker::getId));

                for (Sticker s : sortedStickers) {
                    String stickerId = s.getId();
                    File sourcePng = findStickerSourcePng(stickerId);

                    if (sourcePng != null && sourcePng.exists()) {
                        Files.copy(sourcePng.toPath(), new File(bedrockFontTextures, stickerId + ".png").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        Files.copy(sourcePng.toPath(), new File(bedrockItemTextures, stickerId + ".png").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        Files.copy(sourcePng.toPath(), new File(bedrockStickerTextures, stickerId + ".png").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);

                        textureListEntries.add("textures/font/stickers/" + stickerId);
                        textureListEntries.add("textures/items/" + stickerId);
                        textureListEntries.add("textures/stickers/" + stickerId);
                    } else {
                        plugin.getLogger().warning("[Bedrock] Sticker image not found: " + stickerId);
                    }
                }

                // 3. Generate Bedrock Native Glyph Sprite Sheets for Chat (glyph_E0.png, glyph_E1.png, glyph_E2.png, glyph_F0.png)
                generateGlyphSheets(bedrockPackDir);
                textureListEntries.add("font/glyph_E0");
                textureListEntries.add("font/glyph_E1");
                textureListEntries.add("font/glyph_E2");
                textureListEntries.add("font/glyph_F0");
                textureListEntries.add("textures/font/glyph_E0");
                textureListEntries.add("textures/font/glyph_E1");
                textureListEntries.add("textures/font/glyph_E2");
                textureListEntries.add("textures/font/glyph_F0");

                // 4. Generate Bedrock textures_list.json
                File texturesListFile = new File(bedrockPackDir, "textures/textures_list.json");
                StringBuilder tlist = new StringBuilder("[\n");
                for (int i = 0; i < textureListEntries.size(); i++) {
                    tlist.append("  \"").append(textureListEntries.get(i)).append("\"");
                    if (i < textureListEntries.size() - 1) tlist.append(",");
                    tlist.append("\n");
                }
                tlist.append("]");
                writeStringToFile(texturesListFile, tlist.toString());

                // 5. Generate Bedrock item_texture.json
                File itemTextureFile = new File(bedrockPackDir, "textures/item_texture.json");
                StringBuilder itex = new StringBuilder("{\n" +
                        "  \"resource_pack_name\": \"VebaStickers\",\n" +
                        "  \"texture_name\": \"atlas.items\",\n" +
                        "  \"texture_data\": {\n");
                
                int sIndex = 0;
                for (Sticker s : plugin.getStickerManager().getAllStickers()) {
                    if (sIndex > 0) itex.append(",\n");
                    itex.append("    \"").append(s.getId()).append("\": {\n")
                        .append("      \"textures\": \"textures/items/").append(s.getId()).append("\"\n")
                        .append("    }");
                    sIndex++;
                }
                itex.append("\n  }\n}");
                writeStringToFile(itemTextureFile, itex.toString());

                // 6. Generate Bedrock font/default_font.json
                // Ascent and height tuned so glyphs align with text line and don't overlap lines above or below.
                // E0/E1/E2 inline: ascent=8, height=9 (fits perfectly in 9px line height)
                // F0 large: ascent=8, height=36 (aligns with text baseline, extends 28px downward, completely avoiding overlap with messages above)
                // Generate Bedrock font/default_font.json with full 16 rows for complete 256 glyph coverage
                File defaultFontFile = new File(bedrockPackDir, "font/default_font.json");
                StringBuilder fontJsonBuilder = new StringBuilder("{\n  \"providers\": [\n");
                
                String[] sheets = {"textures/font/glyph_E0.png", "textures/font/glyph_E1.png", "textures/font/glyph_E2.png", "textures/font/glyph_F0.png"};
                int[] ascents = {8, 8, 8, 8};
                int[] heights = {9, 9, 9, 36};
                char[] prefixes = {'E', 'E', 'E', 'F'};
                char[] secondChars = {'0', '1', '2', '0'};

                for (int s = 0; s < sheets.length; s++) {
                    if (s > 0) fontJsonBuilder.append(",\n");
                    fontJsonBuilder.append("    {\n")
                            .append("      \"type\": \"bitmap\",\n")
                            .append("      \"file\": \"").append(sheets[s]).append("\",\n")
                            .append("      \"ascent\": ").append(ascents[s]).append(",\n")
                            .append("      \"height\": ").append(heights[s]).append(",\n")
                            .append("      \"chars\": [\n");
                    
                    for (int row = 0; row < 16; row++) {
                        String hexRow = Integer.toHexString(row).toUpperCase();
                        fontJsonBuilder.append("        \"");
                        for (int col = 0; col < 16; col++) {
                            String hexCol = Integer.toHexString(col).toUpperCase();
                            fontJsonBuilder.append("\\u").append(prefixes[s]).append(secondChars[s]).append(hexRow).append(hexCol);
                        }
                        fontJsonBuilder.append("\"");
                        if (row < 15) fontJsonBuilder.append(",");
                        fontJsonBuilder.append("\n");
                    }
                    fontJsonBuilder.append("      ]\n    }");
                }
                fontJsonBuilder.append("\n  ]\n}");
                writeStringToFile(defaultFontFile, fontJsonBuilder.toString());

                // 7. Generate Bedrock glyph font mapping metadata
                File fontJson = new File(bedrockPackDir, "font/glyph_mapping.json");
                StringBuilder sb = new StringBuilder("{\n  \"stickers\": [\n");
                int count = 0;
                for (Sticker s : sortedStickers) {
                    if (count > 0) sb.append(",\n");
                    sb.append("    {\"id\": \"").append(s.getId()).append("\", \"code\": \"").append(s.getCode())
                            .append("\", \"unicode\": \"").append(s.getUnicode()).append("\"}");
                    count++;
                }
                sb.append("\n  ]\n}");
                writeStringToFile(fontJson, sb.toString());

                // 8. Zip into .mcpack
                zipDirectory(bedrockPackDir, outputMcPackFile);

                // 8. Auto-copy to Geyser packs folder
                File serverPlugins = plugin.getDataFolder().getParentFile();
                if (serverPlugins != null && serverPlugins.exists()) {
                    String[] geyserFolderNames = {"Geyser-Spigot", "Geyser", "geyser"};
                    for (String folderName : geyserFolderNames) {
                        File geyserDir = new File(serverPlugins, folderName);
                        if (geyserDir.exists() && geyserDir.isDirectory()) {
                            File geyserPacks = new File(geyserDir, "packs");
                            if (!geyserPacks.exists()) {
                                geyserPacks.mkdirs();
                            }
                            File geyserTarget = new File(geyserPacks, "VebaStickers_Bedrock.mcpack");
                            Files.copy(outputMcPackFile.toPath(), geyserTarget.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                            plugin.getLogger().info("[Bedrock] Pack automatically copied to " + folderName + "/packs folder!");
                        }
                    }
                }

                plugin.getLogger().info("[Bedrock] Bedrock pack generated successfully: " + outputMcPackFile.getName());
                return outputMcPackFile;
            } catch (Exception e) {
                plugin.getLogger().severe("[Bedrock] Error while generating pack: " + e.getMessage());
                throw new RuntimeException(e);
            }
        });
    }

    /**
     * Builds standard 16x16 glyph sprite sheet atlases for Bedrock (glyph_E0.png, glyph_E1.png, glyph_E2.png, glyph_F0.png).
     * U+E000-E0FF is avoided because it collides with vanilla Xbox/Controller buttons (e.g. U+E001 is Xbox B button).
     * Generates glyph_E0.png, glyph_E1.png, glyph_E2.png, and glyph_F0.png for the Bedrock resource pack.
     * glyph_E0.png overrides the vanilla Xbox controller button sheet — sticker images are
     * placed at the exact unicode slot defined in stickers.yml (e.g. \uE001 → slot 1 → Pepe Kek).
     * Once the server Bedrock pack is applied, \uE001 renders our sticker, not the Xbox B button.
     * glyph_E2.png covers emojis in range \uE200 - \uE2FF.
     */
    private void generateGlyphSheets(File targetPackDir) {
        File fontDir = new File(targetPackDir, "font");
        File texturesFontDir = new File(targetPackDir, "textures/font");
        fontDir.mkdirs();
        texturesFontDir.mkdirs();

        int cellSize = 64; // 64x64 HD per glyph slot → 1024x1024 atlas
        int sheetSize = cellSize * 16;

        // glyph_E0.png: overrides U+E000-E0FF (vanilla Xbox buttons replaced by our stickers)
        BufferedImage e0Sheet = new BufferedImage(sheetSize, sheetSize, BufferedImage.TYPE_INT_ARGB);
        // glyph_E1.png: custom PUA U+E100-E1FF
        BufferedImage e1Sheet = new BufferedImage(sheetSize, sheetSize, BufferedImage.TYPE_INT_ARGB);
        // glyph_E2.png: custom emojis U+E200-E2FF
        BufferedImage e2Sheet = new BufferedImage(sheetSize, sheetSize, BufferedImage.TYPE_INT_ARGB);
        // glyph_F0.png: large versions of stickers at U+F000-F0FF
        BufferedImage f0Sheet = new BufferedImage(sheetSize, sheetSize, BufferedImage.TYPE_INT_ARGB);

        Graphics2D gE0 = e0Sheet.createGraphics();
        Graphics2D gE1 = e1Sheet.createGraphics();
        Graphics2D gE2 = e2Sheet.createGraphics();
        Graphics2D gF0 = f0Sheet.createGraphics();

        RenderingHints hints = new RenderingHints(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        hints.put(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        hints.put(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        gE0.setRenderingHints(hints);
        gE1.setRenderingHints(hints);
        gE2.setRenderingHints(hints);
        gF0.setRenderingHints(hints);

        File itemsDir = new File(targetPackDir, "textures/items");
        int drawn = 0;

        List<Sticker> sortedStickers = new ArrayList<>(plugin.getStickerManager().getAllStickers());
        sortedStickers.sort(Comparator.comparing(Sticker::getId));

        for (Sticker sticker : sortedStickers) {
            File imgFile = new File(itemsDir, sticker.getId() + ".png");
            if (!imgFile.exists()) {
                plugin.getLogger().warning("[Bedrock] Sticker PNG not found: " + imgFile.getAbsolutePath());
                continue;
            }

            try {
                BufferedImage img = ImageIO.read(imgFile);
                if (img == null) continue;

                // Write sticker into glyph_E0.png, glyph_E1.png, and glyph_E2.png at exact slots
                String u = sticker.getUnicode();
                if (u != null && !u.isEmpty()) {
                    int cp = u.codePointAt(0);
                    if (cp >= 0xE000 && cp <= 0xE0FF) {
                        int offset = cp - 0xE000;
                        int row = offset / 16;
                        int col = offset % 16;
                        gE0.drawImage(img, col * cellSize, row * cellSize, cellSize, cellSize, null);
                        gE1.drawImage(img, col * cellSize, row * cellSize, cellSize, cellSize, null);
                        drawn++;
                    } else if (cp >= 0xE100 && cp <= 0xE1FF) {
                        int offset = cp - 0xE100;
                        int row = offset / 16;
                        int col = offset % 16;
                        gE1.drawImage(img, col * cellSize, row * cellSize, cellSize, cellSize, null);
                        drawn++;
                    } else if (cp >= 0xE200 && cp <= 0xE2FF) {
                        int offset = cp - 0xE200;
                        int row = offset / 16;
                        int col = offset % 16;
                        gE2.drawImage(img, col * cellSize, row * cellSize, cellSize, cellSize, null);
                        drawn++;
                    }
                }

                // Write large version into glyph_F0.png at its F0xx slot
                String lu = sticker.getLargeUnicode();
                if (lu != null && !lu.isEmpty()) {
                    int cp = lu.codePointAt(0);
                    if (cp >= 0xF000 && cp <= 0xF0FF) {
                        int offset = cp - 0xF000;
                        int row = offset / 16;
                        int col = offset % 16;
                        gF0.drawImage(img, col * cellSize, row * cellSize, cellSize, cellSize, null);
                    }
                }
            } catch (Exception e) {
                plugin.getLogger().warning("[Bedrock] Failed to draw glyph: " + sticker.getId() + " - " + e.getMessage());
            }
        }

        gE0.dispose();
        gE1.dispose();
        gE2.dispose();
        gF0.dispose();

        try {
            ImageIO.write(e0Sheet, "PNG", new File(fontDir, "glyph_E0.png"));
            ImageIO.write(e0Sheet, "PNG", new File(texturesFontDir, "glyph_E0.png"));
            ImageIO.write(e1Sheet, "PNG", new File(fontDir, "glyph_E1.png"));
            ImageIO.write(e1Sheet, "PNG", new File(texturesFontDir, "glyph_E1.png"));
            ImageIO.write(e2Sheet, "PNG", new File(fontDir, "glyph_E2.png"));
            ImageIO.write(e2Sheet, "PNG", new File(texturesFontDir, "glyph_E2.png"));
            ImageIO.write(f0Sheet, "PNG", new File(fontDir, "glyph_F0.png"));
            ImageIO.write(f0Sheet, "PNG", new File(texturesFontDir, "glyph_F0.png"));
            plugin.getLogger().info("[Bedrock] glyph_E0.png + glyph_E1.png + glyph_E2.png + glyph_F0.png generated (" + drawn + " glyphs)");
        } catch (IOException e) {
            plugin.getLogger().warning("[Bedrock] Could not save glyph atlases: " + e.getMessage());
        }
    }

    private void zipDirectory(File sourceDir, File zipFile) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(zipFile);
             ZipOutputStream zos = new ZipOutputStream(fos)) {
            zipSubFolder(sourceDir, sourceDir, zos);
        }
    }

    private void zipSubFolder(File rootDir, File currentDir, ZipOutputStream zos) throws IOException {
        File[] files = currentDir.listFiles();
        if (files == null) return;

        Arrays.sort(files, Comparator.comparing(File::getName));

        for (File file : files) {
            if (file.isDirectory()) {
                zipSubFolder(rootDir, file, zos);
            } else {
                String relativePath = rootDir.toURI().relativize(file.toURI()).getPath();
                ZipEntry entry = new ZipEntry(relativePath);
                entry.setTime(0L);
                zos.putNextEntry(entry);
                try (FileInputStream fis = new FileInputStream(file)) {
                    byte[] buffer = new byte[8192];
                    int length;
                    while ((length = fis.read(buffer)) > 0) {
                        zos.write(buffer, 0, length);
                    }
                }
                zos.closeEntry();
            }
        }
    }

    private void writeStringToFile(File file, String content) throws IOException {
        if (!file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
        }
        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            writer.write(content);
        }
    }

    public File getOutputMcPackFile() {
        return outputMcPackFile;
    }
}
