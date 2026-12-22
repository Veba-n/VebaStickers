package com.veba.sticker.pack;

import com.veba.sticker.StickerPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Manages the server.properties resource-pack fields to provide
 * native Minecraft resource pack delivery without requiring an
 * additional HTTP port.
 *
 * When the internal HTTP server cannot bind (common on shared hosting),
 * this provider writes the pack URL directly into server.properties
 * so Minecraft's built-in mechanism handles delivery during the
 * client handshake — no extra port needed.
 *
 * Fields managed:
 *   resource-pack=<URL>
 *   resource-pack-sha1=<hash>
 *   resource-pack-prompt=<message>
 *   require-resource-pack=<true/false>
 */
public class ServerPropertiesPackProvider {

    private final StickerPlugin plugin;
    private final File serverPropertiesFile;

    public ServerPropertiesPackProvider(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
        // server.properties is in the server root directory
        this.serverPropertiesFile = new File(
                plugin.getDataFolder().getParentFile().getParentFile(),
                "server.properties"
        );
    }

    /**
     * Write or update the resource-pack URL and SHA-1 hash in server.properties.
     *
     * @param url  The full HTTP(S) URL to the resource pack ZIP
     * @param sha1 The SHA-1 hash of the ZIP (can be empty)
     * @return true if successfully written
     */
    public boolean writePackUrl(@NotNull String url, @Nullable String sha1) {
        if (!serverPropertiesFile.exists() || !serverPropertiesFile.canWrite()) {
            plugin.getLogger().warning("[ServerProperties] Cannot access server.properties: " +
                    serverPropertiesFile.getAbsolutePath());
            return false;
        }

        try {
            List<String> lines = Files.readAllLines(serverPropertiesFile.toPath(), StandardCharsets.UTF_8);
            List<String> newLines = new ArrayList<>();

            boolean foundUrl = false;
            boolean foundSha1 = false;
            boolean foundPrompt = false;

            for (String line : lines) {
                String trimmed = line.trim();

                if (trimmed.startsWith("resource-pack=") && !trimmed.startsWith("resource-pack-")) {
                    newLines.add("resource-pack=" + url);
                    foundUrl = true;
                } else if (trimmed.startsWith("resource-pack-sha1=")) {
                    newLines.add("resource-pack-sha1=" + (sha1 != null ? sha1 : ""));
                    foundSha1 = true;
                } else if (trimmed.startsWith("resource-pack-prompt=")) {
                    newLines.add("resource-pack-prompt=" + escapePropertiesValue(
                            "\\u00a76\\u00a7l✦ Veba Stickers Pack ✦\\n\\u00a77Please accept to see HD chat stickers!"));
                    foundPrompt = true;
                } else {
                    newLines.add(line);
                }
            }

            // Add missing properties at the end
            if (!foundUrl) {
                newLines.add("resource-pack=" + url);
            }
            if (!foundSha1) {
                newLines.add("resource-pack-sha1=" + (sha1 != null ? sha1 : ""));
            }
            if (!foundPrompt) {
                newLines.add("resource-pack-prompt=" + escapePropertiesValue(
                        "\\u00a76\\u00a7l✦ Veba Stickers Pack ✦\\n\\u00a77Please accept to see HD chat stickers!"));
            }

            // Write atomically — write to temp file first, then move
            File tempFile = new File(serverPropertiesFile.getParentFile(), "server.properties.tmp");
            Files.write(tempFile.toPath(), newLines, StandardCharsets.UTF_8);
            Files.move(tempFile.toPath(), serverPropertiesFile.toPath(), StandardCopyOption.REPLACE_EXISTING);

            plugin.getLogger().info("[ServerProperties] Updated server.properties with resource-pack URL: " + url);
            return true;

        } catch (IOException e) {
            plugin.getLogger().severe("[ServerProperties] Failed to write server.properties: " + e.getMessage());
            return false;
        }
    }

    /**
     * Read the current resource-pack URL from server.properties.
     */
    @Nullable
    public String readCurrentPackUrl() {
        if (!serverPropertiesFile.exists()) return null;

        try {
            List<String> lines = Files.readAllLines(serverPropertiesFile.toPath(), StandardCharsets.UTF_8);
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.startsWith("resource-pack=") && !trimmed.startsWith("resource-pack-")) {
                    String value = trimmed.substring("resource-pack=".length()).trim();
                    return value.isEmpty() ? null : value;
                }
            }
        } catch (IOException e) {
            plugin.getLogger().warning("[ServerProperties] Cannot read server.properties: " + e.getMessage());
        }
        return null;
    }

    /**
     * Clear the resource-pack fields from server.properties.
     * Called when the plugin is disabled to avoid stale pack URLs.
     */
    public void clearPackUrl() {
        if (!serverPropertiesFile.exists() || !serverPropertiesFile.canWrite()) return;

        try {
            List<String> lines = Files.readAllLines(serverPropertiesFile.toPath(), StandardCharsets.UTF_8);
            List<String> newLines = new ArrayList<>();

            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.startsWith("resource-pack=") && !trimmed.startsWith("resource-pack-")) {
                    newLines.add("resource-pack=");
                } else if (trimmed.startsWith("resource-pack-sha1=")) {
                    newLines.add("resource-pack-sha1=");
                } else {
                    newLines.add(line);
                }
            }

            Files.write(serverPropertiesFile.toPath(), newLines, StandardCharsets.UTF_8);
            plugin.getLogger().info("[ServerProperties] Cleared resource-pack fields from server.properties.");
        } catch (IOException e) {
            plugin.getLogger().warning("[ServerProperties] Failed to clear server.properties: " + e.getMessage());
        }
    }

    /**
     * Check if server.properties currently has a VebaStickers pack URL set.
     */
    public boolean isActive() {
        String url = readCurrentPackUrl();
        return url != null && !url.isEmpty();
    }

    private String escapePropertiesValue(String value) {
        return value.replace("\\", "\\\\");
    }
}
