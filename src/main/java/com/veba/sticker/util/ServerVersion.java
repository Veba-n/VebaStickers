package com.veba.sticker.util;

import org.bukkit.Bukkit;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Universal Minecraft Runtime Server Version Detector (MC 1.12.x - 1.21.x+ & 26.x+).
 *
 * Detects server brand, major, minor, and patch versions, and exposes capability
 * flags for graceful degradation across four distinct architectural tiers:
 * - 1.12.x (Legacy): OptiFine CIT matching, 2048x2048 unicode sheets, legacy durability items, 16-color downsampling
 * - 1.13.x - 1.15.x: Modern flattened materials, 1.14+ CustomModelData, legacy 16-color downsampling
 * - 1.16.x - 1.20.x: Hex RGB colors & MiniMessage, CustomModelData item predicate models
 * - 1.21.x+: 1.21.4+ items/*.json range dispatch definitions, Adventure native chat engine
 */
public final class ServerVersion {

    public enum Tier {
        V1_12("1.12.x (Legacy / OptiFine CIT)"),
        V1_13_TO_1_15("1.13.x - 1.15.x (Modern Materials)"),
        V1_16_TO_1_20("1.16.x - 1.20.x (Hex / MiniMessage / CMD)"),
        V1_21_PLUS("1.21.x+ (Modern Drop / Items JSON)");

        private final String displayName;

        Tier(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private static final Pattern VERSION_PATTERN = Pattern.compile("(\\d+)\\.(\\d+)(?:\\.(\\d+))?");
    private static final Pattern MC_VERSION_PATTERN = Pattern.compile("\\(MC: (\\d+)\\.(\\d+)(?:\\.(\\d+))?\\)");

    private static int major = 1;
    private static int minor = 20;
    private static int patch = 4;
    private static String rawMinecraftVersion = "1.20.4";
    private static String serverName = "Paper";
    private static boolean isPaper = false;
    private static boolean isFolia = false;
    private static Tier currentTier = Tier.V1_16_TO_1_20;
    private static boolean initialized = false;
    private static boolean testOverride = false;

    static {
        init();
    }

    private ServerVersion() {}

    public static class ParsedVersion {
        public final int major;
        public final int minor;
        public final int patch;
        public final String rawMinecraftVersion;
        public final String brand;
        public final Tier tier;

        public ParsedVersion(int major, int minor, int patch, String rawMinecraftVersion, String brand, Tier tier) {
            this.major = major;
            this.minor = minor;
            this.patch = patch;
            this.rawMinecraftVersion = rawMinecraftVersion;
            this.brand = brand;
            this.tier = tier;
        }
    }

    public static synchronized void init() {
        if (testOverride) {
            return;
        }

        try {
            // Check if Folia is present
            try {
                Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
                isFolia = true;
            } catch (Throwable ignored) {
                isFolia = false;
            }

            if (Bukkit.getServer() == null) {
                // Testing environment default fallback
                applyVersion(1, 20, 4, "1.20.4", "Paper");
                isPaper = true;
                return;
            }

            String sName = Bukkit.getName() != null ? Bukkit.getName() : "CraftBukkit";
            String bukkitVer = Bukkit.getBukkitVersion();
            String verString = Bukkit.getVersion();

            ParsedVersion parsed = parseVersion(sName, verString, bukkitVer);
            applyVersion(parsed.major, parsed.minor, parsed.patch, parsed.rawMinecraftVersion, parsed.brand);

            // Paper detection
            if ("Paper".equalsIgnoreCase(parsed.brand) || "Purpur".equalsIgnoreCase(parsed.brand)) {
                isPaper = true;
            } else {
                try {
                    Class.forName("io.papermc.paper.event.player.AsyncChatEvent");
                    isPaper = true;
                } catch (Throwable ignored) {
                    isPaper = false;
                }
            }
        } catch (Throwable t) {
            applyVersion(1, 20, 4, "1.20.4", "Bukkit");
        }
    }

    /**
     * Parses server name, version string, and bukkit version into a structured ParsedVersion.
     * Exposed for unit testing across arbitrary server distributions (Spigot, Paper, Mohist, etc.)
     */
    public static ParsedVersion parseVersion(String sName, String verString, String bukkitVer) {
        String brand = sName != null && !sName.isEmpty() ? sName : "CraftBukkit";

        if (verString != null) {
            String lower = verString.toLowerCase(Locale.ROOT);
            if (lower.contains("purpur")) {
                brand = "Purpur";
            } else if (lower.contains("paper")) {
                brand = "Paper";
            } else if (lower.contains("spigot")) {
                brand = "Spigot";
            } else if (lower.contains("mohist")) {
                brand = "Mohist";
            } else if (lower.contains("catserver")) {
                brand = "CatServer";
            } else if (lower.contains("magma")) {
                brand = "Magma";
            } else if (lower.contains("arclight")) {
                brand = "Arclight";
            }
        }

        int dMajor = 1;
        int dMinor = 20;
        int dPatch = 4;
        String dRaw = "1.20.4";
        boolean parsed = false;

        if (verString != null) {
            Matcher mcMatcher = MC_VERSION_PATTERN.matcher(verString);
            if (mcMatcher.find()) {
                dMajor = Integer.parseInt(mcMatcher.group(1));
                dMinor = Integer.parseInt(mcMatcher.group(2));
                dPatch = mcMatcher.group(3) != null ? Integer.parseInt(mcMatcher.group(3)) : 0;
                dRaw = dMajor + "." + dMinor + (mcMatcher.group(3) != null ? "." + dPatch : "");
                parsed = true;
            }
        }

        if (!parsed && bukkitVer != null) {
            Matcher vMatcher = VERSION_PATTERN.matcher(bukkitVer);
            if (vMatcher.find()) {
                dMajor = Integer.parseInt(vMatcher.group(1));
                dMinor = Integer.parseInt(vMatcher.group(2));
                dPatch = vMatcher.group(3) != null ? Integer.parseInt(vMatcher.group(3)) : 0;
                dRaw = dMajor + "." + dMinor + (vMatcher.group(3) != null ? "." + dPatch : "");
                parsed = true;
            }
        }

        if (!parsed && verString != null) {
            Matcher vMatcher = VERSION_PATTERN.matcher(verString);
            if (vMatcher.find()) {
                dMajor = Integer.parseInt(vMatcher.group(1));
                dMinor = Integer.parseInt(vMatcher.group(2));
                dPatch = vMatcher.group(3) != null ? Integer.parseInt(vMatcher.group(3)) : 0;
                dRaw = dMajor + "." + dMinor + (vMatcher.group(3) != null ? "." + dPatch : "");
                parsed = true;
            }
        }

        Tier tier;
        if (dMajor == 1) {
            if (dMinor <= 12) {
                tier = Tier.V1_12;
            } else if (dMinor <= 15) {
                tier = Tier.V1_13_TO_1_15;
            } else if (dMinor <= 20) {
                tier = Tier.V1_16_TO_1_20;
            } else {
                tier = Tier.V1_21_PLUS;
            }
        } else if (dMajor > 1) {
            tier = Tier.V1_21_PLUS;
        } else {
            tier = Tier.V1_12;
        }

        return new ParsedVersion(dMajor, dMinor, dPatch, dRaw, brand, tier);
    }

    private static void applyVersion(int maj, int min, int pat, String raw, String name) {
        major = maj;
        minor = min;
        patch = pat;
        rawMinecraftVersion = raw;
        serverName = name;
        initialized = true;

        if (major == 1) {
            if (minor <= 12) {
                currentTier = Tier.V1_12;
            } else if (minor <= 15) {
                currentTier = Tier.V1_13_TO_1_15;
            } else if (minor <= 20) {
                currentTier = Tier.V1_16_TO_1_20;
            } else {
                currentTier = Tier.V1_21_PLUS;
            }
        } else if (major > 1) {
            currentTier = Tier.V1_21_PLUS;
        } else {
            currentTier = Tier.V1_12;
        }
    }

    /**
     * For unit testing: overrides the detected version.
     */
    public static synchronized void setTestVersion(int maj, int min, int pat, String raw, String name, boolean paper) {
        testOverride = true;
        isPaper = paper;
        applyVersion(maj, min, pat, raw, name);
    }

    public static synchronized void setTestVersion(int maj, int min, int pat) {
        setTestVersion(maj, min, pat, maj + "." + min + (pat > 0 ? "." + pat : ""), "Paper", true);
    }

    /**
     * Resets any test override back to auto-detected runtime server version.
     */
    public static synchronized void resetTestVersion() {
        testOverride = false;
        init();
    }

    public static int getMajor() { return major; }
    public static int getMinor() { return minor; }
    public static int getPatch() { return patch; }
    public static String getMinecraftVersion() { return rawMinecraftVersion; }
    public static String getServerName() { return serverName; }
    public static String getPlatform() { return serverName; }
    public static Tier getTier() { return currentTier; }
    public static String getTierName() { return currentTier.getDisplayName(); }
    public static String getFullVersion() { return serverName + " " + rawMinecraftVersion; }

    public static boolean isPaper() { return isPaper; }
    public static boolean isFolia() { return isFolia; }

    public static boolean is1_12() { return currentTier == Tier.V1_12; }
    public static boolean is1_13_to_1_15() { return currentTier == Tier.V1_13_TO_1_15; }
    public static boolean is1_16_to_1_20() { return currentTier == Tier.V1_16_TO_1_20; }
    public static boolean is1_21_plus() { return currentTier == Tier.V1_21_PLUS; }

    public static boolean isAtLeast(int reqMajor, int reqMinor) {
        return isAtLeast(reqMajor, reqMinor, 0);
    }

    public static boolean isAtLeast(int reqMajor, int reqMinor, int reqPatch) {
        if (major > reqMajor) return true;
        if (major < reqMajor) return false;
        if (minor > reqMinor) return true;
        if (minor < reqMinor) return false;
        return patch >= reqPatch;
    }

    public static boolean isAtMost(int maxMajor, int maxMinor) {
        return isAtMost(maxMajor, maxMinor, Integer.MAX_VALUE);
    }

    public static boolean isAtMost(int maxMajor, int maxMinor, int maxPatch) {
        if (major < maxMajor) return true;
        if (major > maxMajor) return false;
        if (minor < maxMinor) return true;
        if (minor > maxMinor) return false;
        return patch <= maxPatch;
    }

    // Architectural Capability Flags
    public static boolean supportsHexColors() {
        return major > 1 || (major == 1 && minor >= 16);
    }

    public static boolean supportsCustomModelData() {
        return major > 1 || (major == 1 && minor >= 14);
    }

    public static boolean supportsModernMaterials() {
        return major > 1 || (major == 1 && minor >= 13);
    }

    public static boolean supportsItemsPaperJson() {
        return major > 1 || (major == 1 && isAtLeast(1, 21, 4));
    }

    public static boolean supportsTextDisplay() {
        return isAtLeast(1, 19, 4);
    }

    public static boolean supportsOptifineCit() {
        return is1_12();
    }
}
