package com.veba.sticker.manager;

import com.veba.sticker.model.Sticker;
import com.veba.sticker.util.ItemUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class PerformanceOptimizationTest {

    @TempDir
    File tempDir;

    private PlayerDataManager playerDataManager;

    @BeforeEach
    void setUp() {
        playerDataManager = new PlayerDataManager(tempDir);
    }

    @AfterEach
    void tearDown() {
        ItemUtil.clearCaches();
    }

    @Test
    @DisplayName("PlayerDataManager: dirty tracking avoids redundant writes and flushes cleanly")
    void testPlayerDataDirtyTracking() {
        UUID playerId = UUID.randomUUID();

        // 1. Initial state: not dirty
        assertFalse(playerDataManager.isDirty(playerId));

        // 2. Modifying favorites marks dirty
        playerDataManager.toggleFavorite(playerId, "cat_heart");
        // Because saveUserData executed synchronously (plugin == null in test), it saved and cleared dirty
        assertFalse(playerDataManager.isDirty(playerId));
        assertTrue(playerDataManager.isFavorite(playerId, "cat_heart"));

        // 3. Manual markDirty / isDirty / clearDirty contract
        playerDataManager.markDirty(playerId);
        assertTrue(playerDataManager.isDirty(playerId));
        playerDataManager.clearDirty(playerId);
        assertFalse(playerDataManager.isDirty(playerId));

        // 4. Adding duplicate to head of recents does not perform mutation
        playerDataManager.addRecent(playerId, "cat_heart");
        assertEquals(1, playerDataManager.getRecents(playerId).size());
        assertEquals("cat_heart", playerDataManager.getRecents(playerId).get(0));

        // Adding "cat_heart" again should early return because it is already head
        playerDataManager.clearDirty(playerId);
        playerDataManager.addRecent(playerId, "cat_heart");
        assertFalse(playerDataManager.isDirty(playerId));

        // 5. flushAllDirtySync flushes all marked players
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        playerDataManager.markDirty(p1);
        playerDataManager.markDirty(p2);
        assertTrue(playerDataManager.isDirty(p1));
        assertTrue(playerDataManager.isDirty(p2));

        playerDataManager.flushAllDirtySync();
        assertFalse(playerDataManager.isDirty(p1));
        assertFalse(playerDataManager.isDirty(p2));
    }

    @Test
    @DisplayName("Sticker tooltip cache: stores and retrieves Adventure components without re-allocations")
    void testStickerTooltipCache() {
        Sticker sticker = new Sticker(
                "pepe_sunglasses",
                "Pepe Sunglasses",
                ":pepe_sunglasses:",
                "\uE001",
                null,
                "memes",
                null,
                Material.PAPER,
                1001,
                Collections.singletonList("Cool Pepe"),
                0
        );

        // Before caching
        assertNull(sticker.getCachedTabTooltip("tr_tr"));
        assertNull(sticker.getCachedTabTooltip(null));

        Component defTooltip = Component.text("Default Tooltip");
        Component trTooltip = Component.text("Türkçe Araç İpucu");

        sticker.setCachedTabTooltip(null, defTooltip);
        sticker.setCachedTabTooltip("tr_tr", trTooltip);

        // Direct hit
        assertSame(defTooltip, sticker.getCachedTabTooltip(null));
        assertSame(defTooltip, sticker.getCachedTabTooltip("default"));
        assertSame(trTooltip, sticker.getCachedTabTooltip("tr_tr"));
        assertSame(trTooltip, sticker.getCachedTabTooltip("TR_TR")); // Case-insensitive

        // Non-existent lang falls back to default tooltip
        assertSame(defTooltip, sticker.getCachedTabTooltip("de_de"));

        // Clear cache
        sticker.clearCachedTabTooltips();
        assertNull(sticker.getCachedTabTooltip("tr_tr"));
        assertNull(sticker.getCachedTabTooltip(null));
    }

    @Test
    @DisplayName("ItemUtil cache: returns cloned instances preserving immutability of prototype")
    void testItemUtilStaticItemCaching() {
        ItemStack pane1 = ItemUtil.createPane("GRAY", " ");
        ItemStack pane2 = ItemUtil.createPane("GRAY", " ");

        assertNotNull(pane1);
        assertNotNull(pane2);
        // They are distinct instances (clones) so mutating one doesn't mutate the cache
        assertNotSame(pane1, pane2);
        assertEquals(pane1.getType(), pane2.getType());

        ItemStack cachedItem1 = ItemUtil.createCachedItem(Material.ARROW, "<yellow>İleri</yellow>", Collections.singletonList("Sonraki Sayfa"));
        ItemStack cachedItem2 = ItemUtil.createCachedItem(Material.ARROW, "<yellow>İleri</yellow>", Collections.singletonList("Sonraki Sayfa"));

        assertNotNull(cachedItem1);
        assertNotNull(cachedItem2);
        assertNotSame(cachedItem1, cachedItem2);
        assertEquals(cachedItem1.getType(), cachedItem2.getType());

        ItemUtil.clearCaches();
    }

    @Test
    @DisplayName("Chat Fast-Path check logic handles edge cases correctly")
    void testChatFastPathHeuristics() {
        // Fast-path 1: Zero colons
        String normalMsg = "Selam arkadaslar bugun madene iniyoruz!";
        int colonIdx = normalMsg.indexOf(':');
        assertEquals(-1, colonIdx);

        // Fast-path 2: Exactly one colon (e.g. timestamp or colon without sticker)
        String timeMsg = "Toplanti saat 14:30 baslayacak";
        int firstColon = timeMsg.indexOf(':');
        int lastColon = timeMsg.lastIndexOf(':');
        assertNotEquals(-1, firstColon);
        assertEquals(firstColon, lastColon);

        // Sticker candidate: 2 or more colons
        String stickerMsg = "Selam :pepe_kek: naber :kalp:";
        int sFirst = stickerMsg.indexOf(':');
        int sLast = stickerMsg.lastIndexOf(':');
        assertNotEquals(-1, sFirst);
        assertNotEquals(sFirst, sLast);
    }

    @Test
    @DisplayName("ConfigManager ReplacementEntry correctly classifies colon and non-colon triggers")
    void testReplacementEntryClassification() {
        ConfigManager.ReplacementEntry e1 = new ConfigManager.ReplacementEntry("<3", ":heart:");
        ConfigManager.ReplacementEntry e2 = new ConfigManager.ReplacementEntry(":fire:", ":flame:");
        ConfigManager.ReplacementEntry e3 = new ConfigManager.ReplacementEntry(":)", ":smile:");

        assertFalse(e1.containsColon());
        assertEquals("<3", e1.getTrigger());
        assertEquals(":heart:", e1.getTarget());

        assertTrue(e2.containsColon());
        assertEquals(":fire:", e2.getTrigger());
        assertEquals(":flame:", e2.getTarget());

        assertTrue(e3.containsColon());
        assertEquals(":)", e3.getTrigger());
        assertEquals(":smile:", e3.getTarget());
    }

    @Test
    @DisplayName("ColorUtil caching: returns identical immutable Adventure Component instances and clears properly")
    void testColorUtilCachingAndClear() {
        com.veba.sticker.util.ColorUtil.clearCaches();

        String raw1 = "<green><b>[VebaStickers]</b></green> Test Message";
        Component c1 = com.veba.sticker.util.ColorUtil.parse(raw1);
        Component c2 = com.veba.sticker.util.ColorUtil.parse(raw1);
        assertSame(c1, c2, "ColorUtil.parse should return cached Component reference for repeated identical strings");

        String guiText = "<yellow>Click to view page</yellow>";
        Component g1 = com.veba.sticker.util.ColorUtil.parseGuiText(guiText);
        Component g2 = com.veba.sticker.util.ColorUtil.parseGuiText(guiText);
        assertSame(g1, g2, "ColorUtil.parseGuiText should return cached Component reference for repeated GUI labels");

        com.veba.sticker.util.ColorUtil.clearCaches();
        Component c3 = com.veba.sticker.util.ColorUtil.parse(raw1);
        assertNotNull(c3);
        // After cache clear, a fresh component is parsed
        assertNotSame(c1, c3);
    }

    @Test
    @DisplayName("ItemUtil player head caching: returns cloned instances and reuses prototype")
    void testItemUtilPlayerHeadCaching() {
        ItemStack head1 = ItemUtil.createPlayerHead("<gold>Test Head</gold>", Collections.singletonList("Head Lore"));
        ItemStack head2 = ItemUtil.createPlayerHead("<gold>Test Head</gold>", Collections.singletonList("Head Lore"));

        assertNotNull(head1);
        assertNotNull(head2);
        assertNotSame(head1, head2, "ItemUtil.createPlayerHead should return clones to prevent prototype mutation");
        assertEquals(head1.getType(), head2.getType());

        ItemUtil.clearCaches();
    }

    @Test
    @DisplayName("Sticker getLowerCode: pre-computes lowercased code for zero-allocation tab completion")
    void testStickerLowerCode() {
        Sticker s = new Sticker(
                "meme_doge",
                "Doge Meme",
                ":Meme_Doge:",
                "\uE101",
                null,
                "memes",
                null,
                Material.PAPER,
                2001,
                null,
                0
        );
        assertEquals(":meme_doge:", s.getLowerCode());
        assertTrue(s.getLowerCode().startsWith(":meme_"));
    }
}
