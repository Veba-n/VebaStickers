package com.veba.sticker.hook;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class GeyserHookTest {

    @Test
    public void testGeyserHookClassLoadSafety() {
        // Ensure GeyserHook class can be loaded by JVM without NoClassDefFoundError
        assertDoesNotThrow(() -> {
            Class<?> clazz = Class.forName("com.veba.sticker.hook.GeyserHook");
            assertNotNull(clazz);
        });
    }

    @Test
    public void testGeyserHookPackPromptMethod() {
        assertDoesNotThrow(() -> {
            Class<?> clazz = Class.forName("com.veba.sticker.hook.GeyserHook");
            assertNotNull(clazz.getMethod("openBedrockPackPrompt", org.bukkit.entity.Player.class));
            assertNotNull(clazz.getMethod("openBedrockWelcomePrompt", org.bukkit.entity.Player.class));
            assertNotNull(clazz.getMethod("isBedrockPlayer", org.bukkit.entity.Player.class));
        });
    }
}
