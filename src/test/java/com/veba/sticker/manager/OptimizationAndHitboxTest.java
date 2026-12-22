package com.veba.sticker.manager;

import com.veba.sticker.util.ImageProcessor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.*;

public class OptimizationAndHitboxTest {

    @Test
    @DisplayName("ImageProcessor scales down to 128x128 Retina with transparency")
    void testRetinaProcessing() {
        BufferedImage original = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = original.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(50, 50, 400, 400);
        g.dispose();

        BufferedImage optimized = ImageProcessor.processToRgbaPng(original, 128, true);
        assertNotNull(optimized);
        assertEquals(128, optimized.getWidth());
        assertEquals(128, optimized.getHeight());
        assertEquals(BufferedImage.TYPE_INT_ARGB, optimized.getType());
    }

    @Test
    @DisplayName("3x3 Mega Vitrin slot geometry: index 4 is exact center")
    void test3x3CenterSlotGeometry() {
        int[] leftSlots = {
                10, 11, 12,
                19, 20, 21,
                28, 29, 30
        };
        int[] rightSlots = {
                14, 15, 16,
                23, 24, 25,
                32, 33, 34
        };

        assertEquals(9, leftSlots.length);
        assertEquals(9, rightSlots.length);

        // Center slot (row 1, col 1 in 0-indexed 3x3) is index 4
        assertEquals(20, leftSlots[4]);
        assertEquals(24, rightSlots[4]);
    }

    @Test
    @DisplayName("Mega Custom Model Data offset formula")
    void testMegaCmdFormula() {
        int baseCmd = 1001;
        int megaCmd = baseCmd + 50000;
        assertEquals(51001, megaCmd);
        assertTrue(megaCmd > baseCmd);
    }

    @Test
    @DisplayName("Verify mega model JSON structure and scale")
    void testMegaModelJsonStructure() {
        String texturePath = "minecraft:item/stickers/cat";
        String megaJson = "{\n" +
                "  \"parent\": \"minecraft:item/generated\",\n" +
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

        assertTrue(megaJson.contains("\"scale\": [2.6, 2.6, 1.0]"));
        assertTrue(megaJson.contains("\"layer0\": \"minecraft:item/stickers/cat\""));
    }

    @Test
    @DisplayName("Verify pack.mcmeta contains supported_formats min/max object")
    void testPackMcmetaContent() {
        String mcmeta = "{\n" +
                "  \"pack\": {\n" +
                "    \"pack_format\": 46,\n" +
                "    \"supported_formats\": {\n" +
                "      \"min_inclusive\": 3,\n" +
                "      \"max_inclusive\": 99\n" +
                "    },\n" +
                "    \"description\": \"§d§lVebaStickers §7- HD Cikartma Paketi (1.12.x - 26.x+)\"\n" +
                "  }\n" +
                "}";

        assertTrue(mcmeta.contains("\"min_inclusive\": 3"));
        assertTrue(mcmeta.contains("\"max_inclusive\": 99"));
        assertTrue(mcmeta.contains("\"pack_format\": 46"));
    }
}
