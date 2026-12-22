package com.veba.sticker.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ImageProcessor {

    private ImageProcessor() {}

    /**
     * Downloads an image from a URL or loads from a local file path.
     * Supports PNG, JPEG, WebP, GIF, BMP etc.
     */
    @NotNull
    public static BufferedImage loadImage(@NotNull String source) throws IOException {
        if (source.startsWith("http://") || source.startsWith("https://")) {
            URL url = new URL(source);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) VebaStickers/1.0");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);

            try (InputStream in = conn.getInputStream()) {
                BufferedImage img = ImageIO.read(in);
                if (img == null) {
                    throw new IOException("Image could not be read or unsupported format! (Must be PNG, JPEG, WebP, or GIF)");
                }
                return img;
            }
        } else {
            File file = new File(source);
            if (!file.exists()) {
                throw new FileNotFoundException("Specified file was not found: " + source);
            }
            BufferedImage img = ImageIO.read(file);
            if (img == null) {
                throw new IOException("Local file could not be read: " + source);
            }
            return img;
        }
    }

    /**
     * Converts and resizes any image into a crystal-clear HD RGBA PNG (e.g. 128x128, 256x256)
     * with Aspect Ratio preservation and transparent padding so images are never distorted.
     */
    @NotNull
    public static BufferedImage processToRgbaPng(@NotNull BufferedImage original, int targetSize, boolean preserveAspect) {
        BufferedImage canvas = new BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = canvas.createGraphics();

        try {
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
            g2d.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
            g2d.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);

            if (!preserveAspect) {
                g2d.drawImage(original, 0, 0, targetSize, targetSize, null);
            } else {
                int origW = original.getWidth();
                int origH = original.getHeight();

                double scale = Math.min((double) targetSize / origW, (double) targetSize / origH);
                int drawW = (int) Math.round(origW * scale);
                int drawH = (int) Math.round(origH * scale);

                int x = (targetSize - drawW) / 2;
                int y = (targetSize - drawH) / 2;

                g2d.drawImage(original, x, y, drawW, drawH, null);
            }
        } finally {
            g2d.dispose();
        }

        return canvas;
    }

    @NotNull
    public static BufferedImage processToRgbaPng(@NotNull BufferedImage original, int targetSize) {
        return processToRgbaPng(original, targetSize, true);
    }

    /**
     * Slices any image into 9 equal tiles (3x3 grid) for seamless mega-vitrine display.
     * Returned list contains 9 tiles ordered:
     * 0: Top-Left,   1: Top-Mid,   2: Top-Right
     * 3: Mid-Left,   4: Center,    5: Mid-Right
     * 6: Bot-Left,   7: Bot-Mid,   8: Bot-Right
     */
    @NotNull
    public static List<BufferedImage> sliceInto3x3Tiles(@NotNull BufferedImage image) {
        List<BufferedImage> tiles = new ArrayList<>(9);
        int w = image.getWidth();
        int h = image.getHeight();

        double tileW = (double) w / 3.0;
        double tileH = (double) h / 3.0;

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int x = (int) Math.round(col * tileW);
                int y = (int) Math.round(row * tileH);
                int nextX = (int) Math.round((col + 1) * tileW);
                int nextY = (int) Math.round((row + 1) * tileH);
                int cropW = Math.min(w - x, nextX - x);
                int cropH = Math.min(h - y, nextY - y);

                BufferedImage tile = new BufferedImage(cropW, cropH, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = tile.createGraphics();
                try {
                    g.drawImage(image.getSubimage(x, y, cropW, cropH), 0, 0, null);
                } finally {
                    g.dispose();
                }
                tiles.add(tile);
            }
        }

        return tiles;
    }

    /**
     * Saves a BufferedImage to a PNG file.
     */
    public static void savePng(@NotNull BufferedImage image, @NotNull File targetFile) throws IOException {
        File parent = targetFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        ImageIO.write(image, "PNG", targetFile);
    }

    /**
     * Parsed Minecraft .png.mcmeta animation metadata.
     */
    public static final class McmetaInfo {
        public final boolean animated;
        public final int frameTime;
        public final int width;
        public final int height;
        public final List<Integer> frames;

        public McmetaInfo(boolean animated, int frameTime, int width, int height, @NotNull List<Integer> frames) {
            this.animated = animated;
            this.frameTime = Math.max(1, frameTime);
            this.width = Math.max(0, width);
            this.height = Math.max(0, height);
            this.frames = Collections.unmodifiableList(frames);
        }
    }

    @Nullable
    public static McmetaInfo parseMcmeta(@Nullable File mcmetaFile) {
        if (mcmetaFile == null || !mcmetaFile.exists() || !mcmetaFile.isFile()) {
            return null;
        }
        try {
            String json = Files.readString(mcmetaFile.toPath(), StandardCharsets.UTF_8);
            return parseMcmetaJson(json);
        } catch (Exception ignored) {
            return null;
        }
    }

    @Nullable
    public static McmetaInfo parseMcmetaJson(@Nullable String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            JsonElement parsed = JsonParser.parseString(json);
            if (!parsed.isJsonObject()) return null;
            JsonObject root = parsed.getAsJsonObject();
            if (!root.has("animation") || !root.get("animation").isJsonObject()) {
                return null;
            }
            JsonObject anim = root.getAsJsonObject("animation");
            int frameTime = anim.has("frametime") && anim.get("frametime").isJsonPrimitive()
                    ? anim.get("frametime").getAsInt() : 1;
            int width = anim.has("width") && anim.get("width").isJsonPrimitive()
                    ? anim.get("width").getAsInt() : 0;
            int height = anim.has("height") && anim.get("height").isJsonPrimitive()
                    ? anim.get("height").getAsInt() : 0;
            List<Integer> frames = new ArrayList<>();
            if (anim.has("frames") && anim.get("frames").isJsonArray()) {
                JsonArray arr = anim.getAsJsonArray("frames");
                for (JsonElement el : arr) {
                    if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                        frames.add(el.getAsInt());
                    } else if (el.isJsonObject()) {
                        JsonObject obj = el.getAsJsonObject();
                        if (obj.has("index") && obj.get("index").isJsonPrimitive()) {
                            frames.add(obj.get("index").getAsInt());
                        }
                    }
                }
            }
            return new McmetaInfo(true, frameTime, width, height, frames);
        } catch (Exception ignored) {
            return null;
        }
    }

    /**
     * Extracts the primary frame from an animated sprite sheet when a .mcmeta file
     * or explicit sprite-row count is present. Non-animated images are returned unchanged.
     */
    @NotNull
    public static BufferedImage extractPrimaryFrame(@NotNull BufferedImage image, @Nullable File mcmetaFile) {
        return extractPrimaryFrame(image, mcmetaFile, 1);
    }

    @NotNull
    public static BufferedImage extractPrimaryFrame(@NotNull BufferedImage image, @Nullable File mcmetaFile, int explicitRows) {
        int imgW = image.getWidth();
        int imgH = image.getHeight();
        if (imgW <= 0 || imgH <= 0) {
            return image;
        }

        McmetaInfo meta = parseMcmeta(mcmetaFile);
        if (meta != null && meta.animated) {
            int fw = meta.width > 0 ? Math.min(imgW, meta.width) : imgW;
            int fh;
            if (meta.height > 0) {
                fh = Math.min(imgH, meta.height);
            } else if (imgH > fw) {
                fh = fw;
            } else {
                fh = imgH;
            }
            fw = Math.max(1, fw);
            fh = Math.max(1, fh);

            int frameIndex = (!meta.frames.isEmpty() && meta.frames.get(0) >= 0) ? meta.frames.get(0) : 0;
            int cols = Math.max(1, imgW / fw);
            int row = frameIndex / cols;
            int col = frameIndex % cols;
            int x = col * fw;
            int y = row * fh;
            if (x + fw > imgW || y + fh > imgH) {
                x = 0;
                y = 0;
                fw = Math.min(fw, imgW);
                fh = Math.min(fh, imgH);
            }
            return copySubimage(image, x, y, fw, fh);
        }

        if (explicitRows > 1 && imgH >= explicitRows) {
            int fh = Math.max(1, imgH / explicitRows);
            return copySubimage(image, 0, 0, imgW, fh);
        }

        return image;
    }

    /**
     * Slices a bitmap sprite sheet into (rows x cols) grid cells in row-major order.
     */
    @NotNull
    public static List<BufferedImage> sliceBitmapGrid(@NotNull BufferedImage image, int rows, int cols) {
        int safeRows = Math.max(1, rows);
        int safeCols = Math.max(1, cols);
        List<BufferedImage> cells = new ArrayList<>(safeRows * safeCols);
        int w = image.getWidth();
        int h = image.getHeight();
        double cellW = (double) w / safeCols;
        double cellH = (double) h / safeRows;

        for (int r = 0; r < safeRows; r++) {
            for (int c = 0; c < safeCols; c++) {
                int x = (int) Math.round(c * cellW);
                int y = (int) Math.round(r * cellH);
                int nextX = (int) Math.round((c + 1) * cellW);
                int nextY = (int) Math.round((r + 1) * cellH);
                int cw = Math.max(1, Math.min(w - x, nextX - x));
                int ch = Math.max(1, Math.min(h - y, nextY - y));
                cells.add(copySubimage(image, x, y, cw, ch));
            }
        }
        return cells;
    }

    public static boolean hasVisiblePixels(@NotNull BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (((image.getRGB(x, y) >>> 24) & 0xFF) > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    @NotNull
    private static BufferedImage copySubimage(@NotNull BufferedImage source, int x, int y, int width, int height) {
        BufferedImage copy = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = copy.createGraphics();
        try {
            g.drawImage(source.getSubimage(x, y, width, height), 0, 0, null);
        } finally {
            g.dispose();
        }
        return copy;
    }
}
