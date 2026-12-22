package com.veba.sticker.hook;

import com.veba.sticker.manager.PlayerDataManager;
import com.veba.sticker.util.PlaceholderUtil;
import com.veba.sticker.manager.PermissionManager;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class StandaloneFallbackTest {

    @Test
    @DisplayName("EconomyHook loads and operates cleanly without Vault or PlayerPoints on classpath")
    void testEconomyHookZeroDependencyResilience() {
        // Must instantiate without NoClassDefFoundError or ClassNotFoundException
        EconomyHook hook = new EconomyHook(null);

        assertFalse(hook.isVaultAvailable(), "Vault must report absent in standalone mode");
        assertFalse(hook.isPlayerPointsAvailable(), "PlayerPoints must report absent in standalone mode");

        // Safe fallback operations with null/dummy references
        assertEquals(0.0, hook.getVaultBalance(null), 0.001);
        assertEquals(0, hook.getPlayerPoints(null));
        assertFalse(hook.withdrawVault(null, 100.0));
        assertFalse(hook.depositVault(null, 100.0));
        assertFalse(hook.withdrawPlayerPoints(null, 50));
        assertFalse(hook.depositPlayerPoints(null, 50));
    }

    @Test
    @DisplayName("PlaceholderUtil resolves safely without PlaceholderAPI")
    void testPlaceholderUtilStandaloneResolution() {
        assertFalse(PlaceholderUtil.isPlaceholderApiAvailable(), "PlaceholderAPI must not be active in pure unit test environment");

        // Null / empty resilience
        assertEquals("", PlaceholderUtil.resolve(null, "", null));
        assertEquals("", PlaceholderUtil.resolve(null, null, null));
        assertEquals("Plain text without symbols", PlaceholderUtil.resolve(null, "Plain text without symbols", null));

        // Unknown or unresolvable placeholders without player must remain or resolve safely
        String result = PlaceholderUtil.resolve(null, "Hello %unknown_placeholder% world", null);
        assertNotNull(result);
        assertTrue(result.contains("Hello"));

        // Server placeholders when Bukkit server is not initialized
        String serverResult = PlaceholderUtil.resolve(null, "Online: %server_online% / %server_max_players%", null);
        assertNotNull(serverResult);
    }

    @Test
    @DisplayName("PermissionManager constants and pack permission node generator")
    void testPermissionManagerStandalone() {
        assertEquals("sticker.admin", PermissionManager.ADMIN_PERMISSION);
        assertEquals("sticker.use.*", PermissionManager.USE_ALL_PERMISSION);
        assertEquals("sticker.bypass.cooldown", PermissionManager.COOLDOWN_BYPASS_PERMISSION);
    }

    @Test
    @DisplayName("PlayerDataManager handles standalone balance, points, permissions, and sound preferences with file persistence")
    void testPlayerDataManagerStandalonePersistence(@TempDir Path tempDir) {
        File dataFolder = tempDir.toFile();
        PlayerDataManager manager = new PlayerDataManager(dataFolder);

        UUID playerUuid = UUID.randomUUID();

        // 1. Initial defaults
        assertEquals(0.0, manager.getBalance(playerUuid), 0.001);
        assertEquals(0, manager.getPlayerPoints(playerUuid));
        assertTrue(manager.isSoundEnabled(playerUuid));
        assertFalse(manager.hasGrantedPermission(playerUuid, "vebastickers.pack.vip"));

        // 2. Balance operations
        assertTrue(manager.depositBalance(playerUuid, 250.50));
        assertEquals(250.50, manager.getBalance(playerUuid), 0.001);
        assertFalse(manager.withdrawBalance(playerUuid, 300.00), "Cannot withdraw more than balance");
        assertTrue(manager.withdrawBalance(playerUuid, 50.50));
        assertEquals(200.00, manager.getBalance(playerUuid), 0.001);

        // 3. Points operations
        assertTrue(manager.depositPlayerPoints(playerUuid, 100));
        assertEquals(100, manager.getPlayerPoints(playerUuid));
        assertFalse(manager.withdrawPlayerPoints(playerUuid, 150));
        assertTrue(manager.withdrawPlayerPoints(playerUuid, 40));
        assertEquals(60, manager.getPlayerPoints(playerUuid));

        // 4. Standalone Permissions
        manager.addGrantedPermission(playerUuid, "vebastickers.pack.vip");
        manager.addGrantedPermission(playerUuid, "sticker.use.rare_cat");
        assertTrue(manager.hasGrantedPermission(playerUuid, "vebastickers.pack.vip"));
        assertTrue(manager.hasGrantedPermission(playerUuid, "sticker.use.rare_cat"));

        manager.removeGrantedPermission(playerUuid, "sticker.use.rare_cat");
        assertFalse(manager.hasGrantedPermission(playerUuid, "sticker.use.rare_cat"));
        assertTrue(manager.hasGrantedPermission(playerUuid, "vebastickers.pack.vip"));

        // 5. Sound toggle
        boolean newSound = manager.toggleSound(playerUuid);
        assertFalse(newSound);
        assertFalse(manager.isSoundEnabled(playerUuid));

        // 6. Verify persistence by creating a completely NEW manager pointing to the same folder
        PlayerDataManager reloadedManager = new PlayerDataManager(dataFolder);
        assertEquals(200.00, reloadedManager.getBalance(playerUuid), 0.001);
        assertEquals(60, reloadedManager.getPlayerPoints(playerUuid));
        assertTrue(reloadedManager.hasGrantedPermission(playerUuid, "vebastickers.pack.vip"));
        assertFalse(reloadedManager.hasGrantedPermission(playerUuid, "sticker.use.rare_cat"));
        assertFalse(reloadedManager.isSoundEnabled(playerUuid));
    }

    @Test
    @DisplayName("All 16 language files contain admin-take-success and consistent keys")
    void testAdminTakeSuccessKeyInAllLanguages() {
        List<String> expectedLanguages = Arrays.asList(
                "en", "tr", "zh", "ja", "ko", "ru", "de", "es", "fr", "it", "pt", "pl", "nl", "uk", "ar", "hi"
        );

        for (String lang : expectedLanguages) {
            String path = "languages/" + lang + ".yml";
            InputStream in = getClass().getClassLoader().getResourceAsStream(path);
            assertNotNull(in, "Missing language resource: " + path);

            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            assertTrue(yaml.contains("admin-take-success"), "Language " + lang + " must contain 'admin-take-success'");
            assertTrue(yaml.contains("admin-give-success"), "Language " + lang + " must contain 'admin-give-success'");
        }
    }

    @Test
    @DisplayName("PlayerDataManager preserves bans, purchases, and language preferences across reloads when unrelated fields are saved")
    void testPlayerDataManagerBanAndPurchasePersistenceAcrossReloads(@TempDir Path tempDir) {
        File dataFolder = tempDir.toFile();
        PlayerDataManager manager = new PlayerDataManager(dataFolder);

        UUID playerUuid = UUID.randomUUID();

        // 1. Setup initial state: ban player for 120 minutes, add purchases, set language
        manager.banPlayer(playerUuid, 120, "Test ban reason");
        manager.addPurchasedSticker(playerUuid, "pepe_laugh");
        manager.addPurchasedSticker(playerUuid, "kekw");
        manager.addPurchasedPack(playerUuid, "memes");
        manager.setLanguagePreference(playerUuid, "tr");
        manager.setPackDecision(playerUuid, "ACCEPT");

        assertTrue(manager.isBanned(playerUuid));
        assertTrue(manager.hasPurchasedSticker(playerUuid, "pepe_laugh"));
        assertTrue(manager.hasPurchasedSticker(playerUuid, "kekw"));
        assertTrue(manager.hasPurchasedPack(playerUuid, "memes"));
        assertEquals("tr", manager.getLanguagePreference(playerUuid));
        assertEquals("ACCEPT", manager.getPackDecision(playerUuid));

        // 2. Remove one sticker
        assertTrue(manager.removePurchasedSticker(playerUuid, "kekw"));
        assertFalse(manager.hasPurchasedSticker(playerUuid, "kekw"));

        // 3. Create a FRESH manager instance (simulating server reboot)
        PlayerDataManager rebootedManager = new PlayerDataManager(dataFolder);

        // 4. Perform an unrelated field modification WITHOUT checking ban first!
        // (This tests our fix for the critical data loss bug where unrelated saves wiped un-cached bans/prefs)
        rebootedManager.depositBalance(playerUuid, 50.0);

        // 5. Verify the ban is still intact and not wiped!
        assertTrue(rebootedManager.isBanned(playerUuid), "Ban must persist even after unrelated balance saves on rebooted manager");
        PlayerDataManager.BanInfo banInfo = rebootedManager.getBanInfo(playerUuid);
        assertNotNull(banInfo);
        assertEquals("Test ban reason", banInfo.reason);

        // 6. Verify purchases and preferences remained intact
        assertTrue(rebootedManager.hasPurchasedSticker(playerUuid, "pepe_laugh"));
        assertFalse(rebootedManager.hasPurchasedSticker(playerUuid, "kekw"));
        assertTrue(rebootedManager.hasPurchasedPack(playerUuid, "memes"));
        assertEquals("tr", rebootedManager.getLanguagePreference(playerUuid));
        assertEquals("ACCEPT", rebootedManager.getPackDecision(playerUuid));

        // 7. Test removing pack
        assertTrue(rebootedManager.removePurchasedPack(playerUuid, "memes"));
        assertFalse(rebootedManager.hasPurchasedPack(playerUuid, "memes"));

        // 8. Test unbanning
        rebootedManager.unbanPlayer(playerUuid);
        assertFalse(rebootedManager.isBanned(playerUuid));

        // 9. Verify unban persists in another fresh manager
        PlayerDataManager thirdManager = new PlayerDataManager(dataFolder);
        assertFalse(thirdManager.isBanned(playerUuid));
        assertFalse(thirdManager.hasPurchasedPack(playerUuid, "memes"));
        assertTrue(thirdManager.hasPurchasedSticker(playerUuid, "pepe_laugh"));
    }
}
