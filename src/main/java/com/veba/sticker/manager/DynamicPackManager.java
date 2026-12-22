package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.model.StickerSizeProfile;
import com.veba.sticker.util.ImageProcessor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class DynamicPackManager {

    private final StickerPlugin plugin;
    private final File packDir;
    private final File fontJsonFile;
    private final File fontTexturesDir;
    private final File fontDir;
    private final File itemTexturesDir;
    private final File itemModelsDir;
    private final File itemsDefDir;
    private final File citDir;
    private final File zipOutputFile;

    public DynamicPackManager(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
        this.packDir = new File(plugin.getDataFolder(), "resource_pack");
        this.fontJsonFile = new File(packDir, "assets/minecraft/font/default.json");
        this.fontTexturesDir = new File(packDir, "assets/minecraft/textures/font/stickers");
        this.fontDir = new File(packDir, "assets/minecraft/textures/font");
        this.itemTexturesDir = new File(packDir, "assets/minecraft/textures/item/stickers");
        this.itemModelsDir = new File(packDir, "assets/minecraft/models/item/stickers");
        this.itemsDefDir = new File(packDir, "assets/minecraft/items");
        this.citDir = new File(packDir, "assets/minecraft/mcpatcher/cit/stickers");
        this.zipOutputFile = new File(plugin.getDataFolder(), "VebaStickers_ResourcePack.zip");

        setupInitialDirectories();
    }

    private void setupInitialDirectories() {
        if (!packDir.exists())
            packDir.mkdirs();
        if (!fontTexturesDir.exists())
            fontTexturesDir.mkdirs();
        if (!fontDir.exists())
            fontDir.mkdirs();
        if (!itemTexturesDir.exists())
            itemTexturesDir.mkdirs();
        if (!itemModelsDir.exists())
            itemModelsDir.mkdirs();
        if (!itemsDefDir.exists())
            itemsDefDir.mkdirs();
        if (!citDir.exists())
            citDir.mkdirs();

        File mcmeta = new File(packDir, "pack.mcmeta");
        writeStringToFile(mcmeta, "{\n" +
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
                "}");
    }

    private void cleanupLegacyFiles() {
        if (itemTexturesDir.exists()) {
            File[] files = itemTexturesDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.getName().contains("_tile_")) f.delete();
                }
            }
        }
        if (itemModelsDir.exists()) {
            File[] files = itemModelsDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.getName().contains("_tile_")) f.delete();
                }
            }
        }
    }

    private void cleanupLegacyFontTextures() {
        if (fontTexturesDir.exists()) {
            File[] files = fontTexturesDir.listFiles();
            if (files != null) {
                for (File f : files) f.delete();
            }
            fontTexturesDir.delete();
        }
    }

    /**
     * Fully autonomous generation & sync:
     * - Discovers all stickers from StickerManager
     * - Extracts embedded template PNGs if missing
     * - Saves single 128x128 retina texture per sticker (zero duplication)
     * - Generates standard model JSON + 2.6x mega showcase model JSON (sharing same PNG)
     * - Auto-generates 1.21.4 items/paper.json and 1.16-1.20 models/item/paper.json
     * - Auto-generates font/default.json pointing to the unified texture path
     * - Compresses into ZIP with Level 9 compression and updates SHA-1 hash
     */
    public synchronized String generateAndSyncPack() {
        try {
            setupInitialDirectories();
            cleanupLegacyFiles();

            List<Sticker> stickers = new ArrayList<>(plugin.getStickerManager().getAllStickers());
            stickers.sort(Comparator.comparing(Sticker::getId));

            List<ItemModelEntry> entries = new ArrayList<>();
            Map<String, BufferedImage> imagesMap = new HashMap<>();
            StringBuilder fontProviders = new StringBuilder();
            boolean firstFont = true;

            for (Sticker sticker : stickers) {
                String id = sticker.getId().toLowerCase();
                int baseCmd = sticker.getCustomModelData();
                if (baseCmd <= 0) {
                    baseCmd = 1000 + Math.abs(id.hashCode() % 8000);
                }
                int megaCmd = baseCmd + 50000;

                // 1. Locate or extract texture
                BufferedImage fullImg = loadOrExtractTexture(id);

                if (fullImg != null) {
                    // Save single optimized 128x128 Retina image in itemTexturesDir
                    BufferedImage optimized = ImageProcessor.processToRgbaPng(fullImg, 128, true);
                    ImageProcessor.savePng(optimized, new File(itemTexturesDir, id + ".png"));
                    imagesMap.put(id, optimized);

                    // Generate standard item model JSON (1.0x scale for 28-slot WhatsApp Grid)
                    writeModelJson(new File(itemModelsDir, id + ".json"), "minecraft:item/stickers/" + id, false);
                    entries.add(new ItemModelEntry(baseCmd, "minecraft:item/stickers/" + id));

                    // Generate mega item model JSON (only for stickers)
                    if (sticker.isSticker()) {
                        writeModelJson(new File(itemModelsDir, id + "_mega.json"), "minecraft:item/stickers/" + id, true);
                        entries.add(new ItemModelEntry(megaCmd, "minecraft:item/stickers/" + id + "_mega"));

                        // Generate OptiFine CIT for 1.12.x legacy client support
                        writeCitProperties(new File(citDir, id + ".properties"), sticker);
                    }
                } else {
                    plugin.getLogger().warning("Sticker/Emoji image not found: " + id);
                }

                // Font providers pointing directly to unified texture path
                if (sticker.isEmoji()) {
                    if (!sticker.getUnicode().isEmpty()) {
                        if (!firstFont)
                            fontProviders.append(",\n");
                        int h = sticker.getFontHeight() > 0 ? sticker.getFontHeight() : 9;
                        int a = sticker.getFontAscent() > 0 ? sticker.getFontAscent() : 7;
                        fontProviders.append(buildFontProvider(id, sticker.getUnicode(), h, a));
                        firstFont = false;
                    }
                } else {
                    if (!sticker.getUnicode().isEmpty()) {
                        if (!firstFont)
                            fontProviders.append(",\n");
                        fontProviders.append(buildFontProvider(id, sticker.getUnicode(), 10, 8));
                        firstFont = false;
                    }
                    if (!sticker.getLargeUnicode().isEmpty() && !sticker.getLargeUnicode().equals(sticker.getUnicode())) {
                        if (!firstFont)
                            fontProviders.append(",\n");
                        fontProviders.append(buildFontProvider(id, sticker.getLargeUnicode(), 56, 7));
                        firstFont = false;
                    }
                }
            }

            // Clean redundant legacy font/stickers copies after extraction (before writing gui_mega_bg.png)
            cleanupLegacyFontTextures();

            // 2. Generate 1.12.x High-Resolution Unicode Font Sheet(s) (2048x2048 grid)
            generateUnicodeSheets(stickers, imagesMap);

            // 2.5 Generate & Register Modern SVG GUI Icons & Textures (CMD: 90001 - 90010)
            generateModernGuiAssets(entries);

            // 3. Generate 1.21.4 items/paper.json & models/item/paper.json
            entries.sort(Comparator.comparingDouble(e -> e.customModelData));
            writeItemsPaperJson(entries);
            writeModelsPaperJson(entries);

            // 4. Write font/default.json with negative space and mega GUI backdrop support
            StringBuilder fullFontJson = new StringBuilder();
            fullFontJson.append("{\n  \"providers\": [\n");

            // 4.1 Negative space provider
            fullFontJson.append("    {\n");
            fullFontJson.append("      \"type\": \"space\",\n");
            fullFontJson.append("      \"advances\": {\n");
            fullFontJson.append("        \"\\uF801\": -1,\n");
            fullFontJson.append("        \"\\uF802\": -2,\n");
            fullFontJson.append("        \"\\uF803\": -3,\n");
            fullFontJson.append("        \"\\uF804\": -4,\n");
            fullFontJson.append("        \"\\uF805\": -5,\n");
            fullFontJson.append("        \"\\uF806\": -6,\n");
            fullFontJson.append("        \"\\uF807\": -7,\n");
            fullFontJson.append("        \"\\uF808\": -8,\n");
            fullFontJson.append("        \"\\uF809\": -9,\n");
            fullFontJson.append("        \"\\uF80A\": -10,\n");
            fullFontJson.append("        \"\\uF810\": -16,\n");
            fullFontJson.append("        \"\\uF820\": -32,\n");
            fullFontJson.append("        \"\\uF840\": -64,\n");
            fullFontJson.append("        \"\\uF880\": -128,\n");
            fullFontJson.append("        \"\\uF8EF\": -167,\n");
            fullFontJson.append("        \"\\uF8F0\": -168,\n");
            fullFontJson.append("        \"\\uF8F1\": -169,\n");
            fullFontJson.append("        \"\\uF8F2\": -170,\n");
            fullFontJson.append("        \"\\uF8FF\": -176\n");
            fullFontJson.append("      }\n");
            fullFontJson.append("    },\n");

            // 4.2 Mega Vitrin Container Background Overlay (for vanilla 1.21 clients)
            fullFontJson.append("    {\n");
            fullFontJson.append("      \"type\": \"bitmap\",\n");
            fullFontJson.append("      \"file\": \"minecraft:font/stickers/gui_mega_bg.png\",\n");
            fullFontJson.append("      \"ascent\": 14,\n");
            fullFontJson.append("      \"height\": 222,\n");
            fullFontJson.append("      \"chars\": [\n");
            fullFontJson.append("        \"\\uEE01\"\n");
            fullFontJson.append("      ]\n");
            fullFontJson.append("    }");

            if (fontProviders.length() > 0) {
                fullFontJson.append(",\n").append(fontProviders);
            }
            fullFontJson.append("\n  ]\n}");
            writeStringToFile(fontJsonFile, fullFontJson.toString());

            // 5. Build ZIP and get SHA-1
            String sha1 = rebuildZip();
            plugin.getLogger().info("[Pack] " + stickers.size() + " sticker, " + entries.size() + " model entries — SHA-1: " + sha1);
            return sha1;
        } catch (Exception e) {
            plugin.getLogger().severe("Error generating automatic resource pack: " + e.getMessage());
            e.printStackTrace();
            return "";
        }
    }

    private BufferedImage loadOrExtractTexture(String id) {
        // 1. Check dynamic pack item textures
        File itemFile = new File(itemTexturesDir, id + ".png");
        if (itemFile.exists()) {
            try {
                return ImageIO.read(itemFile);
            } catch (IOException ignored) {
            }
        }

        // 2. Check dynamic pack font textures
        File fontFile = new File(fontTexturesDir, id + ".png");
        if (fontFile.exists()) {
            try {
                return ImageIO.read(fontFile);
            } catch (IOException ignored) {
            }
        }

        // 3. Check imported emoji textures, sample_resource_pack, bedrock_pack, or project root folders
        File[] candidatePaths = {
                new File(plugin.getDataFolder(),
                        "resource_pack/assets/minecraft/textures/font/emojis/" + id + ".png"),
                new File(plugin.getDataFolder().getParentFile().getParentFile(),
                        "sample_resource_pack/assets/minecraft/textures/font/stickers/" + id + ".png"),
                new File(plugin.getDataFolder().getParentFile().getParentFile(),
                        "sample_resource_pack/assets/minecraft/textures/font/emojis/" + id + ".png"),
                new File(plugin.getDataFolder().getParentFile().getParentFile(),
                        "sample_resource_pack/assets/minecraft/textures/item/stickers/" + id + ".png"),
                new File(plugin.getDataFolder(), "bedrock_pack/textures/items/" + id + ".png"),
                new File(plugin.getDataFolder().getParentFile().getParentFile(), "Stickerlar/" + id + ".png")
        };
        for (File candidate : candidatePaths) {
            if (candidate.exists()) {
                try {
                    return ImageIO.read(candidate);
                } catch (IOException ignored) {
                }
            }
        }

        // 4. Try extracting from JAR pack_template or assets/default_emojis
        String[] jarPaths = {
                "pack_template/assets/minecraft/textures/item/stickers/" + id + ".png",
                "pack_template/assets/minecraft/textures/font/stickers/" + id + ".png",
                "pack_template/assets/minecraft/textures/font/emojis/" + id + ".png",
                "assets/default_emojis/" + id + ".png"
        };
        for (String jarPath : jarPaths) {
            try (InputStream in = plugin.getResource(jarPath)) {
                if (in != null) {
                    BufferedImage img = ImageIO.read(in);
                    if (img != null)
                        return img;
                }
            } catch (IOException ignored) {
            }
        }

        // 5. If it's an emoji with a fallbackChar or icon, dynamically render a crisp 32x32 font sprite
        Sticker item = plugin.getStickerManager().getStickerById(id);
        if (item != null && item.isEmoji() && !item.getFallbackChar().isEmpty()) {
            return createEmojiFallbackImage(item.getFallbackChar());
        }

        return null;
    }

    private BufferedImage createEmojiFallbackImage(String symbol) {
        BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = img.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 24));
        java.awt.FontMetrics fm = g2d.getFontMetrics();
        int x = (32 - fm.stringWidth(symbol)) / 2;
        int y = ((32 - fm.getHeight()) / 2) + fm.getAscent();
        g2d.setColor(java.awt.Color.WHITE);
        g2d.drawString(symbol, x, y);
        g2d.dispose();

        // Safety verification: if system font failed to draw (0 alpha), draw visible fallback box
        boolean hasPixels = false;
        for (int py = 0; py < 32 && !hasPixels; py++) {
            for (int px = 0; px < 32; px++) {
                if (((img.getRGB(px, py) >> 24) & 0xFF) > 0) {
                    hasPixels = true;
                    break;
                }
            }
        }
        if (!hasPixels) {
            Graphics2D gFb = img.createGraphics();
            gFb.setColor(new java.awt.Color(255, 170, 0));
            gFb.fillRoundRect(2, 2, 28, 28, 8, 8);
            gFb.setColor(java.awt.Color.BLACK);
            gFb.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 18));
            gFb.drawString("?", 10, 22);
            gFb.dispose();
        }
        return img;
    }

    private void writeModelJson(File modelFile, String texturePath, boolean isMega) {
        String json;
        if (isMega) {
            json = "{\n" +
                    "  \"parent\": \"minecraft:item/generated\",\n" +
                    "  \"oversized_in_gui\": true,\n" +
                    "  \"textures\": {\n" +
                    "    \"layer0\": \"" + texturePath + "\"\n" +
                    "  },\n" +
                    "  \"display\": {\n" +
                    "    \"gui\": {\n" +
                    "      \"rotation\": [0, 0, 0],\n" +
                    "      \"translation\": [0, 0, 0],\n" +
                    "      \"scale\": [2.6, 2.6, 1.0]\n" +
                    "    }\n" +
                    "  }\n" +
                    "}";
        } else {
            json = "{\n" +
                    "  \"parent\": \"minecraft:item/generated\",\n" +
                    "  \"textures\": {\n" +
                    "    \"layer0\": \"" + texturePath + "\"\n" +
                    "  }\n" +
                    "}";
        }
        writeStringToFile(modelFile, json);
    }

    private void writeModelJson(File modelFile, String texturePath) {
        writeModelJson(modelFile, texturePath, false);
    }

    private void generateModernGuiAssets(List<ItemModelEntry> entries) {
        File uiTexturesDir = new File(packDir, "assets/minecraft/textures/item/stickers/ui");
        File guiTexturesDir = new File(packDir, "assets/minecraft/textures/gui/stickers");
        if (!uiTexturesDir.exists()) uiTexturesDir.mkdirs();
        if (!guiTexturesDir.exists()) guiTexturesDir.mkdirs();

        // 1. Copy or extract embedded UI assets from jar
        String[] uiIcons = {
                "tab_all", "tab_favorites", "tab_recents",
                "btn_search", "btn_sound_on", "btn_sound_off",
                "btn_lang", "nav_prev", "nav_next", "btn_close", "slot_border", "slot_vitrin_border"
        };

        for (String icon : uiIcons) {
            File targetPng = new File(uiTexturesDir, icon + ".png");
            try (InputStream in = plugin.getResource("pack_template/assets/minecraft/textures/item/stickers/ui/" + icon + ".png")) {
                if (in != null) {
                    java.nio.file.Files.copy(in, targetPng.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (Exception ignored) {}
        }

        // Copy custom chest GUI backgrounds (Gallery & Mega Vitrin container textures)
        File containerDir = new File(packDir, "assets/minecraft/textures/gui/container");
        if (!containerDir.exists()) containerDir.mkdirs();

        String[] containerGuis = { "generic_54.png", "veba_gallery_54.png", "veba_mega_54.png" };
        for (String guiFile : containerGuis) {
            File targetGuiPng = new File(containerDir, guiFile);
            try (InputStream in = plugin.getResource("pack_template/assets/minecraft/textures/gui/container/" + guiFile)) {
                if (in != null) {
                    java.nio.file.Files.copy(in, targetGuiPng.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (Exception ignored) {}
        }

        // Copy font background textures for vanilla 1.21 title overlay
        File fontStickersDir = new File(packDir, "assets/minecraft/textures/font/stickers");
        if (!fontStickersDir.exists()) fontStickersDir.mkdirs();
        File targetMegaBg = new File(fontStickersDir, "gui_mega_bg.png");
        try (InputStream in = plugin.getResource("pack_template/assets/minecraft/textures/font/stickers/gui_mega_bg.png")) {
            if (in != null) {
                java.nio.file.Files.copy(in, targetMegaBg.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception ignored) {}

        // Copy OptiFine/OptiGUI container rule for automatic 3x3 switching
        File optifineContainerDir = new File(packDir, "assets/minecraft/optifine/gui/container");
        if (!optifineContainerDir.exists()) optifineContainerDir.mkdirs();
        File chestProp = new File(optifineContainerDir, "chest.properties");
        try (InputStream in = plugin.getResource("pack_template/assets/minecraft/optifine/gui/container/chest.properties")) {
            if (in != null) {
                java.nio.file.Files.copy(in, chestProp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception ignored) {}

        // 2. Generate item models and entries for each modern UI icon
        int startCmd = 90001;
        for (String icon : uiIcons) {
            File modelFile = new File(itemModelsDir, "ui_" + icon + ".json");
            writeModelJson(modelFile, "minecraft:item/stickers/ui/" + icon, false);
            entries.add(new ItemModelEntry(startCmd++, "minecraft:item/stickers/ui_" + icon));
        }
    }

    private void writeItemsPaperJson(List<ItemModelEntry> entries) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"oversized_in_gui\": true,\n");
        sb.append("  \"model\": {\n");
        sb.append("    \"type\": \"minecraft:range_dispatch\",\n");
        sb.append("    \"property\": \"minecraft:custom_model_data\",\n");
        sb.append("    \"index\": 0,\n");
        sb.append("    \"entries\": [\n");

        for (int i = 0; i < entries.size(); i++) {
            ItemModelEntry entry = entries.get(i);
            sb.append("      {\n");
            sb.append("        \"threshold\": ").append((double) entry.customModelData).append(",\n");
            sb.append("        \"model\": {\n");
            sb.append("          \"type\": \"minecraft:model\",\n");
            sb.append("          \"model\": \"").append(entry.modelPath).append("\"\n");
            sb.append("        }\n");
            sb.append("      }").append(i < entries.size() - 1 ? "," : "").append("\n");
        }

        sb.append("    ],\n");
        sb.append("    \"fallback\": {\n");
        sb.append("      \"type\": \"minecraft:model\",\n");
        sb.append("      \"model\": \"minecraft:item/paper\"\n");
        sb.append("    }\n");
        sb.append("  }\n");
        sb.append("}");

        writeStringToFile(new File(itemsDefDir, "paper.json"), sb.toString());
    }

    private void writeModelsPaperJson(List<ItemModelEntry> entries) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"parent\": \"minecraft:item/generated\",\n");
        sb.append("  \"textures\": {\n" +
                "    \"layer0\": \"minecraft:item/paper\"\n" +
                "  },\n");
        sb.append("  \"overrides\": [\n");

        for (int i = 0; i < entries.size(); i++) {
            ItemModelEntry entry = entries.get(i);
            sb.append("    { \"predicate\": { \"custom_model_data\": ")
                    .append(entry.customModelData)
                    .append(" }, \"model\": \"")
                    .append(entry.modelPath)
                    .append("\" }")
                    .append(i < entries.size() - 1 ? "," : "")
                    .append("\n");
        }

        sb.append("  ]\n");
        sb.append("}");

        File modelsPaperDir = new File(packDir, "assets/minecraft/models/item");
        if (!modelsPaperDir.exists())
            modelsPaperDir.mkdirs();
        writeStringToFile(new File(modelsPaperDir, "paper.json"), sb.toString());
    }

    private String buildFontProvider(String id, String unicode, int height, int ascent) {
        String escaped = String.format("\\u%04X", (int) unicode.charAt(0));
        return "    {\n" +
                "      \"type\": \"bitmap\",\n" +
                "      \"file\": \"minecraft:item/stickers/" + id + ".png\",\n" +
                "      \"ascent\": " + ascent + ",\n" +
                "      \"height\": " + height + ",\n" +
                "      \"chars\": [\n" +
                "        \"" + escaped + "\"\n" +
                "      ]\n" +
                "    }";
    }

    private void generateUnicodeSheets(List<Sticker> stickers, Map<String, BufferedImage> imagesMap) {
        Map<Integer, List<Sticker>> pageMap = new HashMap<>();
        for (Sticker s : stickers) {
            String u = s.getUnicode();
            if (u != null && !u.isEmpty()) {
                int cp = u.codePointAt(0);
                int page = (cp >> 8) & 0xFF;
                pageMap.computeIfAbsent(page, k -> new ArrayList<>()).add(s);
            }
        }

        int glyphSize = 128;
        int sheetSize = glyphSize * 16; // 2048x2048

        for (Map.Entry<Integer, List<Sticker>> entry : pageMap.entrySet()) {
            int page = entry.getKey();
            List<Sticker> pageStickers = entry.getValue();

            BufferedImage sheet = new BufferedImage(sheetSize, sheetSize, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2d = sheet.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            boolean drawnAny = false;
            for (Sticker s : pageStickers) {
                int cp = s.getUnicode().codePointAt(0);
                int index = cp & 0xFF;
                int col = index % 16;
                int row = index / 16;
                int x = col * glyphSize;
                int y = row * glyphSize;

                BufferedImage img = imagesMap.get(s.getId().toLowerCase());
                if (img != null) {
                    g2d.drawImage(img, x, y, glyphSize, glyphSize, null);
                    drawnAny = true;
                }
            }
            g2d.dispose();

            if (drawnAny) {
                String hexPage = String.format("%02x", page);
                File targetSheet = new File(fontDir, "unicode_page_" + hexPage + ".png");
                try {
                    ImageProcessor.savePng(sheet, targetSheet);
                } catch (Exception e) {
                    plugin.getLogger().warning("Could not save unicode font page (" + hexPage + "): " + e.getMessage());
                }
            }
        }
    }

    private void writeCitProperties(File citFile, Sticker sticker) {
        String id = sticker.getId().toLowerCase();
        String code = sticker.getCode().replace(":", "");
        String prop = "# VebaStickers - OptiFine CIT Rule for 1.12.x Legacy Clients\n" +
                "# Links directly to texture without duplicating files on disk\n" +
                "type=item\n" +
                "items=minecraft:paper\n" +
                "texture=minecraft:item/stickers/" + id + "\n" +
                "nbt.display.Lore[*]=ipattern:*" + code + "*\n";
        writeStringToFile(citFile, prop);
    }

    /**
     * Compresses the pack directory into a ZIP and calculates SHA-1 hash.
     */
    public synchronized String rebuildZip() throws Exception {
        if (zipOutputFile.exists()) {
            zipOutputFile.delete();
        }

        try (FileOutputStream fos = new FileOutputStream(zipOutputFile);
                ZipOutputStream zos = new ZipOutputStream(fos)) {
            zos.setLevel(java.util.zip.Deflater.BEST_COMPRESSION);
            zipDirectory(packDir, packDir, zos);
        }

        // Mirror to project root
        try {
            File rootZip = new File(plugin.getDataFolder().getParentFile().getParentFile(),
                    "VebaStickers_ResourcePack.zip");
            java.nio.file.Files.copy(zipOutputFile.toPath(), rootZip.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ignored) {
        }

        String sha1 = calculateSha1(zipOutputFile);
        return sha1;
    }

    private void zipDirectory(File rootDir, File currentDir, ZipOutputStream zos) throws IOException {
        File[] files = currentDir.listFiles();
        if (files == null)
            return;

        // Sort files alphabetically to ensure deterministic entry order across all
        // OS/filesystems
        Arrays.sort(files, Comparator.comparing(File::getName));

        byte[] buffer = new byte[8192];
        for (File file : files) {
            if (file.isDirectory()) {
                zipDirectory(rootDir, file, zos);
            } else {
                String relativePath = rootDir.toURI().relativize(file.toURI()).getPath();
                ZipEntry entry = new ZipEntry(relativePath);
                // Fix timestamp to Unix Epoch / DOS base time for reproducible byte-for-byte
                // build
                entry.setTime(0L);
                zos.putNextEntry(entry);
                try (FileInputStream fis = new FileInputStream(file)) {
                    int bytesRead;
                    while ((bytesRead = fis.read(buffer)) != -1) {
                        zos.write(buffer, 0, bytesRead);
                    }
                }
                zos.closeEntry();

                // Virtual linking: 1.12.x legacy plural texture alias (zero copy on disk)
                if (relativePath.startsWith("assets/minecraft/textures/item/stickers/")) {
                    String pluralPath = relativePath.replace("textures/item/", "textures/items/");
                    ZipEntry virtualEntry = new ZipEntry(pluralPath);
                    virtualEntry.setTime(0L);
                    zos.putNextEntry(virtualEntry);
                    try (FileInputStream fis = new FileInputStream(file)) {
                        int bytesRead;
                        while ((bytesRead = fis.read(buffer)) != -1) {
                            zos.write(buffer, 0, bytesRead);
                        }
                    }
                    zos.closeEntry();
                }
            }
        }
    }

    private String calculateSha1(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        try (InputStream is = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = is.read(buffer)) > 0) {
                digest.update(buffer, 0, read);
            }
        }
        byte[] hash = digest.digest();
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private void writeStringToFile(File file, String content) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists())
                parent.mkdirs();
            try (BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
                writer.write(content);
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Could not write file: " + file.getName() + " - " + e.getMessage());
        }
    }

    public CompletableFuture<Sticker> addNewStickerAsync(
            @NotNull String id,
            @NotNull String imageSource,
            @NotNull String code,
            @NotNull String category,
            @NotNull String displayName,
            String permission,
            @NotNull StickerSizeProfile profile) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                // 1. Process & Save Image (128x128 Retina)
                BufferedImage original = ImageProcessor.loadImage(imageSource);
                BufferedImage processed = ImageProcessor.processToRgbaPng(original, 128, true);

                File targetPng = new File(itemTexturesDir, id + ".png");
                ImageProcessor.savePng(processed, targetPng);

                // 2. Allocate Unicode
                String compactUnicode = allocateNextCompactUnicode();
                String largeUnicode = allocateNextLargeUnicode();
                int nextCmd = 1000 + plugin.getStickerManager().getAllStickers().size() + 1;

                // 3. Update stickers.yml
                File stickersFile = new File(plugin.getDataFolder(), "stickers.yml");
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(stickersFile);
                String path = "stickers." + id;
                yaml.set(path + ".name", displayName);
                yaml.set(path + ".code", code);
                yaml.set(path + ".unicode", compactUnicode);
                yaml.set(path + ".large-unicode", largeUnicode);
                yaml.set(path + ".category", category);
                yaml.set(path + ".icon-material", "PAPER");
                yaml.set(path + ".custom-model-data", nextCmd);
                if (permission != null && !permission.isEmpty()) {
                    yaml.set(path + ".permission", permission);
                }
                yaml.save(stickersFile);

                // 4. Reload Stickers in memory
                plugin.getStickerManager().loadStickers();

                // 5. Generate & Sync Pack
                generateAndSyncPack();
                plugin.getResourcePackManager().updateCachedSha1();

                return plugin.getStickerManager().getStickerById(id);
            } catch (Exception e) {
                plugin.getLogger().severe("Error adding new sticker: " + e.getMessage());
                throw new RuntimeException(e);
            }
        });
    }

    public CompletableFuture<Boolean> removeStickerAsync(@NotNull String id) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                String cleanId = id.toLowerCase();
                boolean removed = false;

                // 1. Remove from stickers.yml
                File stickersFile = new File(plugin.getDataFolder(), "stickers.yml");
                if (stickersFile.exists()) {
                    YamlConfiguration yaml = YamlConfiguration.loadConfiguration(stickersFile);
                    if (yaml.contains("stickers." + cleanId)) {
                        yaml.set("stickers." + cleanId, null);
                        yaml.save(stickersFile);
                        removed = true;
                    }
                }

                // Remove from emojis.yml if present
                File emojisFile = new File(plugin.getDataFolder(), "emojis.yml");
                if (emojisFile.exists()) {
                    YamlConfiguration emojiYaml = YamlConfiguration.loadConfiguration(emojisFile);
                    if (emojiYaml.contains("emojis." + cleanId)) {
                        emojiYaml.set("emojis." + cleanId, null);
                        emojiYaml.save(emojisFile);
                        removed = true;
                    }
                }

                // 2. Clean up texture files
                new File(itemTexturesDir, cleanId + ".png").delete();
                new File(fontTexturesDir, cleanId + ".png").delete();
                new File(new File(plugin.getDataFolder(), "resource_pack/assets/minecraft/textures/font/emojis"), cleanId + ".png").delete();
                for (int i = 0; i < 9; i++) {
                    new File(itemTexturesDir, cleanId + "_tile_" + i + ".png").delete();
                }

                // 3. Clean up model JSON files (standard + mega)
                new File(itemModelsDir, cleanId + ".json").delete();
                new File(itemModelsDir, cleanId + "_mega.json").delete();
                for (int i = 0; i < 9; i++) {
                    new File(itemModelsDir, cleanId + "_tile_" + i + ".json").delete();
                }

                // 4. Reload in-memory stickers
                com.veba.sticker.util.SchedulerUtil.runGlobal(plugin, () -> {
                    plugin.getStickerManager().loadStickers();
                });

                // 5. Re-generate & Sync pack
                generateAndSyncPack();
                plugin.getResourcePackManager().updateCachedSha1();

                return removed;
            } catch (Exception e) {
                plugin.getLogger().severe("Error removing sticker: " + e.getMessage());
                return false;
            }
        });
    }

    public CompletableFuture<Boolean> deleteStickerAsync(@NotNull String id) {
        return removeStickerAsync(id);
    }

    public CompletableFuture<Boolean> moveStickerCategoryAsync(@NotNull String stickerId, @NotNull String newCategory) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                String cleanId = stickerId.toLowerCase();
                String cleanCat = newCategory.toLowerCase();

                File stickersFile = new File(plugin.getDataFolder(), "stickers.yml");
                if (stickersFile.exists()) {
                    YamlConfiguration yaml = YamlConfiguration.loadConfiguration(stickersFile);
                    if (yaml.contains("stickers." + cleanId)) {
                        yaml.set("stickers." + cleanId + ".category", cleanCat);
                        yaml.save(stickersFile);

                        com.veba.sticker.util.SchedulerUtil.runGlobal(plugin, () -> {
                            plugin.getStickerManager().loadStickers();
                        });
                        return true;
                    }
                }

                File emojisFile = new File(plugin.getDataFolder(), "emojis.yml");
                if (emojisFile.exists()) {
                    YamlConfiguration emojiYaml = YamlConfiguration.loadConfiguration(emojisFile);
                    if (emojiYaml.contains("emojis." + cleanId)) {
                        emojiYaml.set("emojis." + cleanId + ".category", cleanCat);
                        emojiYaml.save(emojisFile);

                        com.veba.sticker.util.SchedulerUtil.runGlobal(plugin, () -> {
                            plugin.getStickerManager().loadStickers();
                        });
                        return true;
                    }
                }

                return false;
            } catch (Exception e) {
                plugin.getLogger().severe("Error moving sticker category: " + e.getMessage());
                return false;
            }
        });
    }

    public CompletableFuture<Boolean> updateStickerPermissionAsync(@NotNull String stickerId, String permission) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                String cleanId = stickerId.toLowerCase();
                File stickersFile = new File(plugin.getDataFolder(), "stickers.yml");
                if (stickersFile.exists()) {
                    YamlConfiguration yaml = YamlConfiguration.loadConfiguration(stickersFile);
                    if (yaml.contains("stickers." + cleanId)) {
                        if (permission == null || permission.trim().isEmpty() || "none".equalsIgnoreCase(permission)) {
                            yaml.set("stickers." + cleanId + ".permission", null);
                        } else {
                            yaml.set("stickers." + cleanId + ".permission", permission.trim());
                        }
                        yaml.save(stickersFile);

                        com.veba.sticker.util.SchedulerUtil.runGlobal(plugin, () -> {
                            plugin.getStickerManager().loadStickers();
                        });
                        return true;
                    }
                }

                File emojisFile = new File(plugin.getDataFolder(), "emojis.yml");
                if (emojisFile.exists()) {
                    YamlConfiguration emojiYaml = YamlConfiguration.loadConfiguration(emojisFile);
                    if (emojiYaml.contains("emojis." + cleanId)) {
                        if (permission == null || permission.trim().isEmpty() || "none".equalsIgnoreCase(permission)) {
                            emojiYaml.set("emojis." + cleanId + ".permission", null);
                        } else {
                            emojiYaml.set("emojis." + cleanId + ".permission", permission.trim());
                        }
                        emojiYaml.save(emojisFile);

                        com.veba.sticker.util.SchedulerUtil.runGlobal(plugin, () -> {
                            plugin.getStickerManager().loadStickers();
                        });
                        return true;
                    }
                }

                return false;
            } catch (Exception e) {
                plugin.getLogger().severe("Error updating sticker permission: " + e.getMessage());
                return false;
            }
        });
    }

    public boolean createOrUpdateCategory(@NotNull String categoryId, @NotNull String name, @NotNull String iconMaterial, String permission, String description) {
        try {
            String catKey = categoryId.toLowerCase().replaceAll("[^a-z0-9_]", "_");

            File emojisFile = new File(plugin.getDataFolder(), "emojis.yml");
            if (emojisFile.exists()) {
                YamlConfiguration emojiYaml = YamlConfiguration.loadConfiguration(emojisFile);
                if (emojiYaml.contains("categories." + catKey)) {
                    String path = "categories." + catKey;
                    emojiYaml.set(path + ".name", name);
                    emojiYaml.set(path + ".icon", iconMaterial);
                    if (permission != null && !permission.trim().isEmpty() && !"none".equalsIgnoreCase(permission)) {
                        emojiYaml.set(path + ".permission", permission.trim());
                    } else {
                        emojiYaml.set(path + ".permission", null);
                    }
                    if (description != null && !description.isEmpty()) {
                        emojiYaml.set(path + ".description", description);
                    }
                    emojiYaml.save(emojisFile);
                    plugin.getStickerManager().loadStickers();
                    return true;
                }
            }

            File stickersFile = new File(plugin.getDataFolder(), "stickers.yml");
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(stickersFile);

            String path = "categories." + catKey;
            yaml.set(path + ".name", name);
            yaml.set(path + ".icon", iconMaterial);
            if (permission != null && !permission.trim().isEmpty() && !"none".equalsIgnoreCase(permission)) {
                yaml.set(path + ".permission", permission.trim());
            } else {
                yaml.set(path + ".permission", null);
            }
            if (description != null && !description.isEmpty()) {
                yaml.set(path + ".description", description);
            }

            yaml.save(stickersFile);
            plugin.getStickerManager().loadStickers();
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("Error creating or updating category: " + e.getMessage());
            return false;
        }
    }

    public boolean deleteCategory(@NotNull String categoryId, @NotNull String fallbackCategory) {
        try {
            String catKey = categoryId.toLowerCase();
            String targetCat = fallbackCategory.toLowerCase();

            File stickersFile = new File(plugin.getDataFolder(), "stickers.yml");
            if (stickersFile.exists()) {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(stickersFile);
                ConfigurationSection sec = yaml.getConfigurationSection("stickers");
                if (sec != null) {
                    for (String key : sec.getKeys(false)) {
                        String c = sec.getString(key + ".category", "");
                        if (catKey.equalsIgnoreCase(c)) {
                            sec.set(key + ".category", targetCat);
                        }
                    }
                }
                yaml.set("categories." + catKey, null);
                yaml.save(stickersFile);
            }

            File emojisFile = new File(plugin.getDataFolder(), "emojis.yml");
            if (emojisFile.exists()) {
                YamlConfiguration emojiYaml = YamlConfiguration.loadConfiguration(emojisFile);
                ConfigurationSection emSec = emojiYaml.getConfigurationSection("emojis");
                if (emSec != null) {
                    for (String key : emSec.getKeys(false)) {
                        String c = emSec.getString(key + ".category", "");
                        if (catKey.equalsIgnoreCase(c)) {
                            emSec.set(key + ".category", targetCat);
                        }
                    }
                }
                emojiYaml.set("categories." + catKey, null);
                emojiYaml.save(emojisFile);
            }

            plugin.getStickerManager().loadStickers();
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("Error deleting category: " + e.getMessage());
            return false;
        }
    }

    public static class IntegrityReport {
        public int totalStickers = 0;
        public int validTextures = 0;
        public int validTiles = 0;
        public int validModels = 0;
        public List<String> issues = new ArrayList<>();
        public boolean zipExists = false;
        public long zipSizeBytes = 0;
        public String sha1 = "";
        public boolean httpRunning = false;
        public int httpPort = 0;
        public String deliveryMethod = "Unknown";
        public String packUrl = "";

        public boolean isHealthy() {
            return issues.isEmpty() && zipExists && !deliveryMethod.equals("Not Configured");
        }
    }

    public synchronized IntegrityReport verifyIntegrity() {
        IntegrityReport report = new IntegrityReport();
        Collection<Sticker> stickers = plugin.getStickerManager().getAllStickers();
        report.totalStickers = stickers.size();

        for (Sticker s : stickers) {
            String id = s.getId().toLowerCase();
            File itemTex = new File(itemTexturesDir, id + ".png");
            File modelJson = new File(itemModelsDir, id + ".json");
            File megaJson = new File(itemModelsDir, id + "_mega.json");

            if (itemTex.exists()) {
                report.validTextures++;
            } else {
                report.issues.add("Missing Texture: " + id + ".png");
            }

            if (modelJson.exists()) {
                report.validModels++;
            } else {
                report.issues.add("Missing Model: " + id + ".json");
            }

            if (s.isSticker()) {
                if (megaJson.exists()) {
                    report.validTiles++;
                } else {
                    report.issues.add("Missing Mega Model: " + id + "_mega.json");
                }
            }
        }

        File zip = plugin.getResourcePackManager().getPackZipFile();
        if (zip != null && zip.exists()) {
            report.zipExists = true;
            report.zipSizeBytes = zip.length();
            report.sha1 = plugin.getResourcePackManager().getCachedSha1();
        }

        // Pack delivery status (null-safe for new PackDeliveryManager architecture)
        com.veba.sticker.pack.PackHttpServer httpServer = plugin.getResourcePackManager().getHttpServer();
        if (httpServer != null) {
            report.httpRunning = httpServer.isRunning();
            report.httpPort = httpServer.getPort();
        }

        report.deliveryMethod = plugin.getResourcePackManager().getDeliveryMethodDisplay();
        report.packUrl = plugin.getResourcePackManager().resolvePackUrl(null);

        return report;
    }

    public CompletableFuture<Integer> scanAndSyncStickersDirectoryAsync(File directory) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (directory == null || !directory.exists() || !directory.isDirectory()) {
                    return 0;
                }

                File[] files = directory.listFiles();
                if (files == null || files.length == 0) {
                    return 0;
                }

                int imported = 0;
                for (File file : files) {
                    if (file.isDirectory()) {
                        continue;
                    }
                    String name = file.getName().toLowerCase();
                    if (!name.endsWith(".png") && !name.endsWith(".webp") && !name.endsWith(".jpg")
                            && !name.endsWith(".jpeg")) {
                        continue;
                    }

                    String rawId = name.substring(0, name.lastIndexOf('.')).replaceAll("[^a-zA-Z0-9_]", "_")
                            .toLowerCase();
                    if (rawId.isEmpty())
                        continue;

                    BufferedImage img = ImageProcessor.loadImage(file.getAbsolutePath());
                    if (img == null)
                        continue;

                    BufferedImage processed = ImageProcessor.processToRgbaPng(img, 128, true);
                    ImageProcessor.savePng(processed, new File(itemTexturesDir, rawId + ".png"));
                    imported++;
                }

                if (imported > 0) {
                    generateAndSyncPack();
                    plugin.getResourcePackManager().updateCachedSha1();
                    plugin.getBedrockPackManager().exportBedrockPackAsync();
                }

                return imported;
            } catch (Exception e) {
                plugin.getLogger().severe("Error scanning directory: " + e.getMessage());
                return 0;
            }
        });
    }

    public synchronized String allocateNextUnicode(int startHex, int endHex) {
        Set<String> used = new HashSet<>();
        for (Sticker sticker : plugin.getStickerManager().getAllStickers()) {
            if (!sticker.getUnicode().isEmpty()) {
                used.add(sticker.getUnicode());
            }
            if (!sticker.getLargeUnicode().isEmpty()) {
                used.add(sticker.getLargeUnicode());
            }
        }

        for (int i = startHex; i <= endHex; i++) {
            String unicodeChar = String.valueOf((char) i);
            if (!used.contains(unicodeChar)) {
                return unicodeChar;
            }
        }
        return String.valueOf((char) startHex);
    }

    public String allocateNextCompactUnicode() {
        return allocateNextUnicode(0xE000, 0xEFFF);
    }

    public String allocateNextLargeUnicode() {
        return allocateNextUnicode(0xF000, 0xF8FF);
    }

    private static class ItemModelEntry {
        final int customModelData;
        final String modelPath;

        ItemModelEntry(int customModelData, String modelPath) {
            this.customModelData = customModelData;
            this.modelPath = modelPath;
        }
    }
}
