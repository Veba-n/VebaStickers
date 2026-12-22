package com.veba.sticker.manager;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class SetupManagerTest {

    @TempDir
    File tempDir;

    @Test
    @DisplayName("Verify setup configuration persistence and version tracking")
    void testSetupStatePersistence() throws IOException {
        File setupFile = new File(tempDir, "setup_state.yml");
        YamlConfiguration config = new YamlConfiguration();
        
        config.set("initial-setup-completed", false);
        config.set("last-seen-version", "1.9.1");
        config.set("configured-by", "Admin");
        config.set("configured-at", 123456789L);
        config.save(setupFile);

        assertTrue(setupFile.exists());

        YamlConfiguration loaded = YamlConfiguration.loadConfiguration(setupFile);
        assertFalse(loaded.getBoolean("initial-setup-completed"));
        assertEquals("1.9.1", loaded.getString("last-seen-version"));
        assertEquals("Admin", loaded.getString("configured-by"));
        assertEquals(123456789L, loaded.getLong("configured-at"));
    }

    @Test
    @DisplayName("Verify version comparison logic for new updates")
    void testVersionComparison() {
        String currentVersion = "2.0.0";
        String lastSeenVersion = "1.9.2";

        boolean isNewVersion = !currentVersion.equalsIgnoreCase(lastSeenVersion);
        assertTrue(isNewVersion, "Setup prompt should trigger when version changes");

        lastSeenVersion = "2.0.0";
        isNewVersion = !currentVersion.equalsIgnoreCase(lastSeenVersion);
        assertFalse(isNewVersion, "Setup prompt should not trigger when version matches");
    }
}
