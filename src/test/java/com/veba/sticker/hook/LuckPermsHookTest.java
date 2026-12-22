package com.veba.sticker.hook;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class LuckPermsHookTest {

    @Test
    public void testIsAvailableReturnsFalseWhenNotLoadedInUnitTests() {
        assertFalse(LuckPermsHook.isAvailable());
    }

    @Test
    public void testGetLoadedGroupsFallback() {
        List<String> groups = LuckPermsHook.getLoadedGroups();
        assertNotNull(groups);
        assertTrue(groups.contains("default"));
        assertTrue(groups.contains("admin"));
    }

    @Test
    public void testGroupPermissionFallbackSafe() {
        assertFalse(LuckPermsHook.hasGroupPermission("default", "vebastickers.pack.vip"));
        assertFalse(LuckPermsHook.setGroupPermission("default", "vebastickers.pack.vip", true));
    }
}
