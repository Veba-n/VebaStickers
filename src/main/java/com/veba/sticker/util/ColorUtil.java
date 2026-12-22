package com.veba.sticker.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class ColorUtil {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer AMPERSAND_SERIALIZER = LegacyComponentSerializer.legacyAmpersand();
    private static final LegacyComponentSerializer SECTION_SERIALIZER_NO_HEX = LegacyComponentSerializer.builder().character('§').build();
    private static final LegacyComponentSerializer SECTION_SERIALIZER_HEX = LegacyComponentSerializer.builder().character('§').hexColors().build();
    private static final PlainTextComponentSerializer PLAIN_SERIALIZER = PlainTextComponentSerializer.plainText();
    
    // Matches legacy color codes like &a, &c, &0-9, &l, &r or §a, §c etc.
    private static final Pattern LEGACY_PATTERN = Pattern.compile("(?i)[&§][0-9a-fk-or]");

    private static final Map<String, Component> PARSE_CACHE = new ConcurrentHashMap<>(128);
    private static final Map<String, Component> PARSE_GUI_CACHE = new ConcurrentHashMap<>(128);
    private static final int MAX_CACHE_SIZE = 1000;

    public static void clearCaches() {
        PARSE_CACHE.clear();
        PARSE_GUI_CACHE.clear();
    }

    private ColorUtil() {}

    /**
     * Parses text containing MiniMessage tags or legacy '&' color codes into an Adventure Component.
     */
    @NotNull
    public static Component parse(@NotNull String text) {
        if (text.isEmpty()) {
            return Component.empty();
        }
        Component cached = PARSE_CACHE.get(text);
        if (cached != null) {
            return cached;
        }
        Component parsed = parseInternal(text);
        if (PARSE_CACHE.size() < MAX_CACHE_SIZE) {
            PARSE_CACHE.put(text, parsed);
        }
        return parsed;
    }

    @NotNull
    private static Component parseInternal(@NotNull String text) {
        // MiniMessage strictly rejects legacy '§' codes; skip MiniMessage when '§' is present.
        if (text.indexOf('§') == -1 && text.contains("<") && text.contains(">")) {
            try {
                return MINI_MESSAGE.deserialize(text);
            } catch (Exception e) {
                // Fallback to legacy if minimessage fails
            }
        }

        // If string contains legacy & or § color codes
        if (LEGACY_PATTERN.matcher(text).find()) {
            if (text.contains("&") && text.indexOf('§') == -1) {
                return AMPERSAND_SERIALIZER.deserialize(text);
            } else {
                return ServerVersion.supportsHexColors()
                        ? SECTION_SERIALIZER_HEX.deserialize(text)
                        : SECTION_SERIALIZER_NO_HEX.deserialize(text);
            }
        }

        // Plain text
        return Component.text(text);
    }

    /**
     * Parses Spigot legacy section-formatted strings (e.g. AsyncPlayerChatEvent format + displayName)
     * without invoking MiniMessage, preventing '<Player>' angle-bracket interference.
     */
    @NotNull
    public static Component parseLegacySection(@Nullable String text) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        return ServerVersion.supportsHexColors()
                ? SECTION_SERIALIZER_HEX.deserialize(text)
                : SECTION_SERIALIZER_NO_HEX.deserialize(text);
    }

    /**
     * Safely sends a Component to a CommandSender (Player or Console).
     * Uses native Paper Adventure if available; falls back to legacy String on Spigot/1.12.2.
     */
    public static void sendMessage(@Nullable CommandSender sender, @Nullable Component component) {
        if (sender == null || component == null) return;
        if (ServerVersion.isPaper()) {
            try {
                sender.sendMessage(component);
                return;
            } catch (Throwable ignored) {}
        }
        sender.sendMessage(toLegacy(component));
    }

    /**
     * Safely sends a formatted string to a CommandSender.
     */
    public static void sendMessage(@Nullable CommandSender sender, @Nullable String text) {
        if (sender == null || text == null) return;
        if (ServerVersion.isPaper()) {
            try {
                sender.sendMessage(parse(text));
                return;
            } catch (Throwable ignored) {}
        }
        sender.sendMessage(toLegacy(text));
    }

    /**
     * Creates a non-italic item title/lore component (standard for clean custom GUI items).
     */
    @NotNull
    public static Component parseGuiText(@NotNull String text) {
        if (text.isEmpty()) {
            return Component.empty();
        }
        Component cached = PARSE_GUI_CACHE.get(text);
        if (cached != null) {
            return cached;
        }
        Component parsed = parse(text).decoration(TextDecoration.ITALIC, false);
        if (PARSE_GUI_CACHE.size() < MAX_CACHE_SIZE) {
            PARSE_GUI_CACHE.put(text, parsed);
        }
        return parsed;
    }

    /**
     * Converts a Component into a plain text string (stripping all colors).
     */
    @NotNull
    public static String toPlainText(@NotNull Component component) {
        return PLAIN_SERIALIZER.serialize(component);
    }

    /**
     * Strips all Minecraft legacy color codes (§ and &) as well as MiniMessage tags from a string.
     */
    @NotNull
    public static String stripColor(@NotNull String text) {
        if (text == null || text.isEmpty()) return "";
        return text.replaceAll("<[^>]*>", "").replaceAll("(?i)[&§][0-9a-fk-or]", "").trim();
    }

    /**
     * Strips all colors and formatting from an Adventure Component, returning plain text.
     */
    @NotNull
    public static String stripColor(@NotNull Component component) {
        if (component == null) return "";
        return PLAIN_SERIALIZER.serialize(component).trim();
    }

    /**
     * Converts MiniMessage format directly.
     */
    @NotNull
    public static Component parseMiniMessage(@NotNull String text) {
        return MINI_MESSAGE.deserialize(text);
    }

    /**
     * Converts a Component into version-aware legacy § color codes while preserving Java Unicode symbols.
     * When running on 1.12 - 1.15 servers, downsamples hex colors to the closest 16 standard colors.
     */
    @NotNull
    public static String toLegacy(@NotNull Component component) {
        if (component == null) return "";
        try {
            if (ServerVersion.supportsHexColors()) {
                return SECTION_SERIALIZER_HEX.serialize(component);
            } else {
                return SECTION_SERIALIZER_NO_HEX.serialize(component);
            }
        } catch (Exception e) {
            return PLAIN_SERIALIZER.serialize(component);
        }
    }

    /**
     * Converts MiniMessage / Ampersand text into version-aware legacy § color codes while keeping Java Unicode symbols.
     */
    @NotNull
    public static String toLegacy(@NotNull String text) {
        if (text == null || text.isEmpty()) return "";
        try {
            Component comp = parse(text);
            String legacy = ServerVersion.supportsHexColors()
                    ? SECTION_SERIALIZER_HEX.serialize(comp)
                    : SECTION_SERIALIZER_NO_HEX.serialize(comp);
            return legacy.replaceAll("<[^>]*>", "");
        } catch (Exception e) {
            return text.replaceAll("<[^>]*>", "");
        }
    }

    /**
     * Converts MiniMessage / Component / Ampersand text into Bedrock-compatible legacy § color codes,
     * flattening multi-character gradients and normalizing non-Bedrock symbols.
     */
    @NotNull
    public static String toBedrockLegacy(@NotNull String text) {
        if (text == null || text.isEmpty()) return "";
        try {
            Component comp = parse(text);
            String legacy = ServerVersion.supportsHexColors()
                    ? SECTION_SERIALIZER_HEX.serialize(comp)
                    : SECTION_SERIALIZER_NO_HEX.serialize(comp);
            legacy = legacy.replaceAll("<[^>]*>", "");
            if (text.contains("<gradient:") || text.contains("<color:#")) {
                String plain = PLAIN_SERIALIZER.serialize(comp);
                String firstCode = "§f";
                if (legacy.startsWith("§") && legacy.length() >= 2) {
                    firstCode = legacy.substring(0, 2);
                }
                return cleanBedrockText(firstCode + plain);
            }
            return cleanBedrockText(legacy);
        } catch (Exception e) {
            return cleanBedrockText(text.replaceAll("<[^>]*>", ""));
        }
    }

    /**
     * Cleans unrenderable emojis, unsupported symbols, and MiniMessage/HTML tags (<gradient...>, <b>, etc.)
     * for Bedrock and legacy engines, while preserving valid Private Use Area (PUA) sticker glyphs (\uE000 to \uF8FF).
     */
    @NotNull
    public static String cleanBedrockText(@NotNull String text) {
        if (text == null || text.isEmpty()) return "";

        // First strip all HTML / MiniMessage tags (<gradient:...>, </gradient>, <b>, </b>, <yellow>, etc.)
        String sanitized = text.replaceAll("<[^>]*>", "")
                .replace("✦", "*")
                .replace("═", "-")
                .replace("✓", "+")
                .replace("✖", "-")
                .replace("⭐", "*")
                .replace("📁", ">")
                .replace("🕒", "*")
                .replace("🔊", "*")
                .replace("🔇", "*")
                .replace("🔍", "")
                .replace("📨", ">")
                .replace("📖", "*")
                .replace("«", "<<")
                .replace("»", ">>")
                .replace("🛡️", "*")
                .replace("😄", "")
                .replace("✨", "*");

        StringBuilder sb = new StringBuilder();
        for (char c : sanitized.toCharArray()) {
            // Keep valid sticker unicode glyphs (E000-F8FF) and printable characters
            if (Character.isISOControl(c) && c != '\n' && c != '\r') {
                continue;
            }
            sb.append(c);
        }
        return sb.toString().trim();
    }
}
