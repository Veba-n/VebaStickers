package com.veba.sticker.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class ServerVersionTest {

    @AfterEach
    void tearDown() {
        ServerVersion.resetTestVersion();
    }

    @Test
    @DisplayName("MC 1.12.2 detection, Tier V1_12, OptiFine CIT enabled, no modern features")
    void testVersion1_12_2() {
        ServerVersion.setTestVersion(1, 12, 2, "1.12.2", "CraftBukkit", false);

        assertEquals(1, ServerVersion.getMajor());
        assertEquals(12, ServerVersion.getMinor());
        assertEquals(2, ServerVersion.getPatch());
        assertEquals(ServerVersion.Tier.V1_12, ServerVersion.getTier());
        assertEquals("1.12.x (Legacy / OptiFine CIT)", ServerVersion.getTierName());

        assertFalse(ServerVersion.supportsHexColors(), "1.12 must not support hex colors");
        assertFalse(ServerVersion.supportsCustomModelData(), "1.12 must not support CustomModelData");
        assertFalse(ServerVersion.supportsModernMaterials(), "1.12 must not support 1.13+ flattened materials");
        assertFalse(ServerVersion.supportsItemsPaperJson(), "1.12 must not support items/paper.json");
        assertFalse(ServerVersion.supportsTextDisplay(), "1.12 must not support TextDisplay");
        assertTrue(ServerVersion.supportsOptifineCit(), "1.12 must use OptiFine CIT fallback");
        assertFalse(ServerVersion.isPaper(), "Should not report paper");
    }

    @Test
    @DisplayName("MC 1.13.2 detection, Tier V1_13_TO_1_15, modern materials enabled, no CMD")
    void testVersion1_13_2() {
        ServerVersion.setTestVersion(1, 13, 2, "1.13.2", "Spigot", false);

        assertEquals(ServerVersion.Tier.V1_13_TO_1_15, ServerVersion.getTier());
        assertFalse(ServerVersion.supportsHexColors());
        assertFalse(ServerVersion.supportsCustomModelData());
        assertTrue(ServerVersion.supportsModernMaterials(), "1.13 must support modern flattened materials");
        assertFalse(ServerVersion.supportsItemsPaperJson());
        assertFalse(ServerVersion.supportsTextDisplay());
        assertFalse(ServerVersion.supportsOptifineCit(), "1.13 is modern materials tier, not 1.12 OptiFine tier");
    }

    @Test
    @DisplayName("MC 1.14.4 detection, Tier V1_13_TO_1_15, CustomModelData enabled, no OptiFine CIT")
    void testVersion1_14_4() {
        ServerVersion.setTestVersion(1, 14, 4, "1.14.4", "Paper", true);

        assertEquals(ServerVersion.Tier.V1_13_TO_1_15, ServerVersion.getTier());
        assertFalse(ServerVersion.supportsHexColors(), "1.14 does not support RGB hex in chat");
        assertTrue(ServerVersion.supportsCustomModelData(), "1.14 introduced CustomModelData");
        assertTrue(ServerVersion.supportsModernMaterials());
        assertFalse(ServerVersion.supportsItemsPaperJson());
        assertFalse(ServerVersion.supportsTextDisplay());
        assertFalse(ServerVersion.supportsOptifineCit(), "1.14+ has native CMD, OptiFine CIT not needed");
        assertTrue(ServerVersion.isPaper());
    }

    @Test
    @DisplayName("MC 1.16.5 detection, Tier V1_16_TO_1_20, Hex colors enabled")
    void testVersion1_16_5() {
        ServerVersion.setTestVersion(1, 16, 5, "1.16.5", "Paper", true);

        assertEquals(ServerVersion.Tier.V1_16_TO_1_20, ServerVersion.getTier());
        assertTrue(ServerVersion.supportsHexColors(), "1.16+ supports RGB hex colors");
        assertTrue(ServerVersion.supportsCustomModelData());
        assertTrue(ServerVersion.supportsModernMaterials());
        assertFalse(ServerVersion.supportsItemsPaperJson());
        assertFalse(ServerVersion.supportsTextDisplay());
    }

    @Test
    @DisplayName("MC 1.20.4 detection, Tier V1_16_TO_1_20, TextDisplay enabled")
    void testVersion1_20_4() {
        ServerVersion.setTestVersion(1, 20, 4, "1.20.4", "Purpur", true);

        assertEquals(ServerVersion.Tier.V1_16_TO_1_20, ServerVersion.getTier());
        assertTrue(ServerVersion.supportsHexColors());
        assertTrue(ServerVersion.supportsCustomModelData());
        assertTrue(ServerVersion.supportsModernMaterials());
        assertFalse(ServerVersion.supportsItemsPaperJson());
        assertTrue(ServerVersion.supportsTextDisplay(), "1.20.4 supports TextDisplay");
    }

    @Test
    @DisplayName("MC 1.21.4 detection, Tier V1_21_PLUS, items/paper.json enabled")
    void testVersion1_21_4() {
        ServerVersion.setTestVersion(1, 21, 4, "1.21.4", "Paper", true);

        assertEquals(ServerVersion.Tier.V1_21_PLUS, ServerVersion.getTier());
        assertEquals("1.21.x+ (Modern Drop / Items JSON)", ServerVersion.getTierName());
        assertTrue(ServerVersion.supportsHexColors());
        assertTrue(ServerVersion.supportsCustomModelData());
        assertTrue(ServerVersion.supportsModernMaterials());
        assertTrue(ServerVersion.supportsItemsPaperJson(), "1.21.4+ uses assets/minecraft/items/paper.json");
        assertTrue(ServerVersion.supportsTextDisplay());
    }

    @Test
    @DisplayName("Future Calendar Release MC 26.1 detection, Tier V1_21_PLUS")
    void testFutureVersion26_1() {
        ServerVersion.setTestVersion(26, 1, 0, "26.1", "Paper", true);

        assertEquals(ServerVersion.Tier.V1_21_PLUS, ServerVersion.getTier());
        assertTrue(ServerVersion.supportsHexColors());
        assertTrue(ServerVersion.supportsCustomModelData());
        assertTrue(ServerVersion.supportsModernMaterials());
        assertTrue(ServerVersion.supportsItemsPaperJson());
        assertTrue(ServerVersion.supportsTextDisplay());
    }

    @Test
    @DisplayName("Hex color downsampling for pre-1.16 servers prevents §x artifacts")
    void testColorDownsamplingPre116() {
        // Configure 1.12.2 environment
        ServerVersion.setTestVersion(1, 12, 2, "1.12.2", "CraftBukkit", false);
        assertFalse(ServerVersion.supportsHexColors());

        String hexInput = "<#FF0000>Pure Red</#FF0000>";
        String legacy = ColorUtil.toLegacy(hexInput);

        // Pre-1.16 should NOT contain "§x" or "§#" which causes corruption on 1.12 clients
        assertFalse(legacy.contains("§x"), "Legacy 1.12 output must not contain §x hex sequences: " + legacy);
        assertFalse(legacy.contains("§#"), "Legacy 1.12 output must not contain §# hex sequences: " + legacy);
        // It must contain standard red (§c or §4)
        assertTrue(legacy.contains("§c") || legacy.contains("§4"), "Downsampled color should map to red (§c/§4): " + legacy);
        assertTrue(legacy.contains("Pure Red"), "Original text must be preserved");
    }

    @Test
    @DisplayName("Hex colors preserved on 1.16+ servers")
    void testHexColorsOn116Plus() {
        // Configure 1.21.4 environment
        ServerVersion.setTestVersion(1, 21, 4, "1.21.4", "Paper", true);
        assertTrue(ServerVersion.supportsHexColors());

        String hexInput = "<#FF0000>Pure Red</#FF0000>";
        String legacy = ColorUtil.toLegacy(hexInput);

        assertTrue(legacy.contains("§#ff0000") || legacy.toLowerCase().contains("§x§f§f§0§0§0§0") || legacy.contains("§#FF0000"),
                "1.16+ output must serialize RGB hex: " + legacy);
        assertTrue(legacy.contains("Pure Red"));
    }

    @Test
    @DisplayName("ItemUtil air detection edge cases")
    void testItemUtilIsAir() {
        assertTrue(ItemUtil.isAir((org.bukkit.inventory.ItemStack) null));
        assertTrue(ItemUtil.isAir((org.bukkit.Material) null));
        assertTrue(ItemUtil.isAir(org.bukkit.Material.AIR));
        assertFalse(ItemUtil.isAir(org.bukkit.Material.PAPER));
    }

    @Test
    @DisplayName("Real-world server distribution parsing: Spigot 1.12.2")
    void testParseSpigot1_12_2() {
        ServerVersion.ParsedVersion pv = ServerVersion.parseVersion("CraftBukkit", "git-Spigot-dcd1643-e60fc34 (MC: 1.12.2)", "1.12.2-R0.1-SNAPSHOT");
        assertEquals("Spigot", pv.brand);
        assertEquals(1, pv.major);
        assertEquals(12, pv.minor);
        assertEquals(2, pv.patch);
        assertEquals("1.12.2", pv.rawMinecraftVersion);
        assertEquals(ServerVersion.Tier.V1_12, pv.tier);
    }

    @Test
    @DisplayName("Real-world server distribution parsing: Paper 1.12.2")
    void testParsePaper1_12_2() {
        ServerVersion.ParsedVersion pv = ServerVersion.parseVersion("CraftBukkit", "git-Paper-1618 (MC: 1.12.2)", "1.12.2-R0.1-SNAPSHOT");
        assertEquals("Paper", pv.brand);
        assertEquals(1, pv.major);
        assertEquals(12, pv.minor);
        assertEquals(2, pv.patch);
        assertEquals(ServerVersion.Tier.V1_12, pv.tier);
    }

    @Test
    @DisplayName("Real-world server distribution parsing: Spigot 1.13.2")
    void testParseSpigot1_13_2() {
        ServerVersion.ParsedVersion pv = ServerVersion.parseVersion("CraftBukkit", "git-Spigot-1a3504a-dfbfa3b (MC: 1.13.2)", "1.13.2-R0.1-SNAPSHOT");
        assertEquals("Spigot", pv.brand);
        assertEquals(1, pv.major);
        assertEquals(13, pv.minor);
        assertEquals(2, pv.patch);
        assertEquals(ServerVersion.Tier.V1_13_TO_1_15, pv.tier);
    }

    @Test
    @DisplayName("Real-world server distribution parsing: Paper 1.14.4")
    void testParsePaper1_14_4() {
        ServerVersion.ParsedVersion pv = ServerVersion.parseVersion("Paper", "git-Paper-243 (MC: 1.14.4)", "1.14.4-R0.1-SNAPSHOT");
        assertEquals("Paper", pv.brand);
        assertEquals(1, pv.major);
        assertEquals(14, pv.minor);
        assertEquals(4, pv.patch);
        assertEquals(ServerVersion.Tier.V1_13_TO_1_15, pv.tier);
    }

    @Test
    @DisplayName("Real-world server distribution parsing: Paper 1.16.5")
    void testParsePaper1_16_5() {
        ServerVersion.ParsedVersion pv = ServerVersion.parseVersion("Paper", "git-Paper-794 (MC: 1.16.5)", "1.16.5-R0.1-SNAPSHOT");
        assertEquals("Paper", pv.brand);
        assertEquals(1, pv.major);
        assertEquals(16, pv.minor);
        assertEquals(5, pv.patch);
        assertEquals(ServerVersion.Tier.V1_16_TO_1_20, pv.tier);
    }

    @Test
    @DisplayName("Real-world server distribution parsing: Purpur 1.20.4")
    void testParsePurpur1_20_4() {
        ServerVersion.ParsedVersion pv = ServerVersion.parseVersion("Purpur", "git-Purpur-2175 (MC: 1.20.4)", "1.20.4-R0.1-SNAPSHOT");
        assertEquals("Purpur", pv.brand);
        assertEquals(1, pv.major);
        assertEquals(20, pv.minor);
        assertEquals(4, pv.patch);
        assertEquals(ServerVersion.Tier.V1_16_TO_1_20, pv.tier);
    }

    @Test
    @DisplayName("Real-world server distribution parsing: Paper 1.21.4")
    void testParsePaper1_21_4() {
        ServerVersion.ParsedVersion pv = ServerVersion.parseVersion("Paper", "git-Paper-150 (MC: 1.21.4)", "1.21.4-R0.1-SNAPSHOT");
        assertEquals("Paper", pv.brand);
        assertEquals(1, pv.major);
        assertEquals(21, pv.minor);
        assertEquals(4, pv.patch);
        assertEquals(ServerVersion.Tier.V1_21_PLUS, pv.tier);
    }

    @Test
    @DisplayName("Real-world server distribution parsing: Mohist 1.12.2")
    void testParseMohist1_12_2() {
        ServerVersion.ParsedVersion pv = ServerVersion.parseVersion("CraftBukkit", "git-Mohist-1.12.2-321 (MC: 1.12.2)", "1.12.2-R0.1-SNAPSHOT");
        assertEquals("Mohist", pv.brand);
        assertEquals(1, pv.major);
        assertEquals(12, pv.minor);
        assertEquals(2, pv.patch);
        assertEquals(ServerVersion.Tier.V1_12, pv.tier);
    }

    @Test
    @DisplayName("Real-world server distribution parsing: CatServer 1.16.5 (no MC: tag)")
    void testParseCatServer1_16_5() {
        ServerVersion.ParsedVersion pv = ServerVersion.parseVersion("CraftBukkit", "git-CatServer-1.16.5-1234", "1.16.5-R0.1-SNAPSHOT");
        assertEquals("CatServer", pv.brand);
        assertEquals(1, pv.major);
        assertEquals(16, pv.minor);
        assertEquals(5, pv.patch);
        assertEquals(ServerVersion.Tier.V1_16_TO_1_20, pv.tier);
    }

    @Test
    @DisplayName("Real-world server distribution parsing: Calendar Release MC 26.1")
    void testParseFuture26_1() {
        ServerVersion.ParsedVersion pv = ServerVersion.parseVersion("Paper", "git-Paper-1 (MC: 26.1)", "26.1-R0.1-SNAPSHOT");
        assertEquals("Paper", pv.brand);
        assertEquals(26, pv.major);
        assertEquals(1, pv.minor);
        assertEquals(0, pv.patch);
        assertEquals(ServerVersion.Tier.V1_21_PLUS, pv.tier);
    }
}
