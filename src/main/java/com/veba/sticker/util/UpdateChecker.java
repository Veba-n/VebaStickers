package com.veba.sticker.util;

import com.veba.sticker.StickerPlugin;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks for plugin updates via GitHub Releases API (with Modrinth fallback).
 * Features one-click in-game auto-downloading directly into Bukkit's plugins/update/ folder.
 */
public class UpdateChecker implements Listener {

    private final StickerPlugin plugin;
    private final String currentVersion;
    private String latestVersion = null;
    private boolean updateAvailable = false;
    private String releasePageUrl = null;
    private String jarDownloadUrl = null;
    private String releaseNotes = null;
    private boolean isDownloading = false;

    // Modrinth project slug fallback
    private static final String MODRINTH_PROJECT_SLUG = "vebastickers";
    private static final String MODRINTH_API_URL =
            "https://api.modrinth.com/v2/project/" + MODRINTH_PROJECT_SLUG + "/version?limit=1&loaders=[\"paper\",\"spigot\",\"bukkit\"]";

    public UpdateChecker(StickerPlugin plugin) {
        this.plugin = plugin;
        this.currentVersion = plugin.getDescription().getVersion();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Check for updates asynchronously (non-blocking).
     */
    public CompletableFuture<Boolean> checkAsync() {
        return CompletableFuture.supplyAsync(() -> {
            boolean enabled = plugin.getConfig().getBoolean("updates.check-updates", true);
            if (!enabled) {
                return false;
            }

            String githubRepo = plugin.getConfig().getString("updates.github-repo", "Veba-n/VebaStickers");
            boolean found = checkGitHubReleases(githubRepo);

            // Fallback to Modrinth if GitHub release not found
            if (!found) {
                found = checkModrinth();
            }

            if (updateAvailable) {
                plugin.getLogger().info("[UpdateChecker] A new version is available: v" + latestVersion +
                        " (current: v" + currentVersion + ") -> " + (releasePageUrl != null ? releasePageUrl : "GitHub"));
            } else {
                plugin.getLogger().info("[UpdateChecker] VebaStickers is up to date (v" + currentVersion + ").");
            }

            return updateAvailable;
        });
    }

    private boolean checkGitHubReleases(String repo) {
        if (repo == null || repo.trim().isEmpty()) return false;
        try {
            String apiUrl = "https://api.github.com/repos/" + repo.trim() + "/releases/latest";
            URL url = new URL(apiUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "VebaStickers/" + currentVersion);
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);

            int code = conn.getResponseCode();
            if (code != 200) {
                plugin.getLogger().fine("[UpdateChecker] GitHub API returned HTTP " + code);
                return false;
            }

            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }

            String json = sb.toString();
            String tagName = extractJsonField(json, "tag_name");
            if (tagName == null || tagName.isEmpty()) {
                return false;
            }

            this.latestVersion = tagName.replaceFirst("^v", "").trim();
            this.releasePageUrl = extractJsonField(json, "html_url");
            this.releaseNotes = extractJsonField(json, "body");

            // Find direct .jar asset download URL
            this.jarDownloadUrl = extractJarAssetUrl(json);
            this.updateAvailable = isNewerVersion(latestVersion, currentVersion);
            return true;
        } catch (Exception e) {
            plugin.getLogger().fine("[UpdateChecker] GitHub check failed: " + e.getMessage());
            return false;
        }
    }

    private boolean checkModrinth() {
        try {
            URL url = new URL(MODRINTH_API_URL);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "VebaStickers/" + currentVersion);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);

            if (conn.getResponseCode() != 200) {
                return false;
            }

            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }

            String json = sb.toString();
            String versionNumber = extractJsonField(json, "version_number");
            if (versionNumber != null && !versionNumber.isEmpty()) {
                this.latestVersion = versionNumber.replaceFirst("^v", "").trim();
                this.releasePageUrl = "https://modrinth.com/plugin/" + MODRINTH_PROJECT_SLUG;
                this.updateAvailable = isNewerVersion(latestVersion, currentVersion);
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    /**
     * Downloads the latest JAR file asynchronously and places it inside Bukkit's plugins/update/ directory.
     */
    public CompletableFuture<Boolean> downloadAndApplyUpdateAsync(CommandSender sender) {
        if (isDownloading) {
            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() +
                    "<yellow>An update download is already in progress. Please wait...</yellow>"));
            return CompletableFuture.completedFuture(false);
        }

        if (jarDownloadUrl == null || jarDownloadUrl.trim().isEmpty()) {
            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() +
                    "<red>Direct JAR download link not available. Please visit: </red><aqua><click:open_url:'" +
                    (releasePageUrl != null ? releasePageUrl : "https://github.com") + "'><u>" +
                    (releasePageUrl != null ? releasePageUrl : "GitHub") + "</u></click></aqua>"));
            return CompletableFuture.completedFuture(false);
        }

        isDownloading = true;
        sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() +
                "<gold>⏳ Downloading VebaStickers <yellow>v" + (latestVersion != null ? latestVersion : "") +
                "</yellow> from GitHub Releases...</gold>"));

        return CompletableFuture.supplyAsync(() -> {
            try {
                File pluginsDir = plugin.getDataFolder().getParentFile();
                File updateDir = new File(pluginsDir, "update");
                if (!updateDir.exists()) {
                    updateDir.mkdirs();
                }

                File runningJar = null;
                try {
                    runningJar = new File(plugin.getClass().getProtectionDomain().getCodeSource().getLocation().toURI());
                } catch (Exception ignored) {}

                String jarName = (runningJar != null && runningJar.getName().endsWith(".jar"))
                        ? runningJar.getName()
                        : "VebaStickers.jar";

                File targetJar = new File(updateDir, jarName);
                File tempJar = new File(updateDir, jarName + ".download");

                HttpURLConnection conn = openConnectionFollowingRedirects(jarDownloadUrl);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);

                int responseCode = conn.getResponseCode();
                if (responseCode < 200 || responseCode >= 300) {
                    throw new IOException("HTTP error response: " + responseCode);
                }

                long totalBytes = 0;
                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(tempJar)) {
                    byte[] buffer = new byte[8192];
                    int len;
                    while ((len = in.read(buffer)) != -1) {
                        out.write(buffer, 0, len);
                        totalBytes += len;
                    }
                }

                // Verify size and ZIP magic bytes (0x50 0x4B 0x03 0x04)
                if (totalBytes < 50_000) {
                    tempJar.delete();
                    throw new IOException("Downloaded file is too small (" + totalBytes + " bytes). Download likely corrupted.");
                }

                byte[] header = new byte[4];
                try (FileInputStream fis = new FileInputStream(tempJar)) {
                    fis.read(header);
                }
                if (header[0] != 0x50 || header[1] != 0x4B) {
                    tempJar.delete();
                    throw new IOException("Downloaded file is not a valid JAR archive.");
                }

                // Move temp to target inside plugins/update/
                Files.move(tempJar.toPath(), targetJar.toPath(), StandardCopyOption.REPLACE_EXISTING);

                // Clean up any old duplicate VebaStickers*.jar in plugins/ to prevent paper-remapped ambiguous name conflicts
                final File currentJarFile = runningJar;
                File[] existingJars = pluginsDir.listFiles((dir, name) ->
                        name.toLowerCase().startsWith("vebastickers") && name.toLowerCase().endsWith(".jar"));
                if (existingJars != null && currentJarFile != null) {
                    for (File f : existingJars) {
                        if (!f.getAbsolutePath().equals(currentJarFile.getAbsolutePath()) &&
                            !f.getName().equals(jarName)) {
                            try {
                                f.delete();
                            } catch (Exception ignored) {}
                        }
                    }
                }

                isDownloading = false;
                final long finalKb = totalBytes / 1024;
                final String finalJarName = jarName;
                SchedulerUtil.runSender(plugin, sender, () -> {
                    sender.sendMessage(ColorUtil.parse("<dark_gray>────────────────────────────────────────</dark_gray>"));
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() +
                            "<green><b>✔ Update Successfully Downloaded! (" + finalKb + " KB)</b></green>"));
                    sender.sendMessage(ColorUtil.parse(" <gray>Saved to: </gray><yellow>plugins/update/" + finalJarName + "</yellow>"));
                    sender.sendMessage(ColorUtil.parse(" <gold>▶ Next Step:</gold> <white>Restart the server to automatically apply <b>v" + latestVersion + "</b>!</white>"));
                    sender.sendMessage(ColorUtil.parse("<dark_gray>────────────────────────────────────────</dark_gray>"));
                });

                return true;
            } catch (Exception e) {
                isDownloading = false;
                plugin.getLogger().warning("[UpdateChecker] Download failed: " + e.getMessage());
                SchedulerUtil.runSender(plugin, sender, () -> {
                    sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() +
                            "<red>Failed to auto-download update: " + e.getMessage() + "</red>"));
                    if (releasePageUrl != null) {
                        sender.sendMessage(ColorUtil.parse(" <gray>Manual download: </gray><aqua><click:open_url:'" +
                                releasePageUrl + "'><u>" + releasePageUrl + "</u></click></aqua>"));
                    }
                });
                return false;
            }
        });
    }

    private HttpURLConnection openConnectionFollowingRedirects(String urlStr) throws IOException {
        String currentUrl = urlStr;
        for (int i = 0; i < 6; i++) {
            URL url = new URL(currentUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "VebaStickers/" + currentVersion);
            conn.setInstanceFollowRedirects(false);

            int status = conn.getResponseCode();
            if (status == HttpURLConnection.HTTP_MOVED_TEMP || status == HttpURLConnection.HTTP_MOVED_PERM
                    || status == HttpURLConnection.HTTP_SEE_OTHER || status == 307 || status == 308) {
                String newUrl = conn.getHeaderField("Location");
                if (newUrl != null) {
                    currentUrl = newUrl;
                    continue;
                }
            }
            return conn;
        }
        throw new IOException("Too many redirects: " + urlStr);
    }

    /**
     * Notify admin players on join if an update is available.
     */
    @EventHandler
    public void onAdminJoin(PlayerJoinEvent event) {
        if (!updateAvailable || latestVersion == null) return;
        if (!plugin.getConfig().getBoolean("updates.notify-admins", true)) return;

        Player player = event.getPlayer();
        if (!player.hasPermission("sticker.admin")) return;

        SchedulerUtil.runEntityLater(plugin, player, () -> {
            if (!player.isOnline()) return;

            player.sendMessage(ColorUtil.parse("<dark_gray>────────────────────────────────────────</dark_gray>"));
            player.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() +
                    "<gradient:#FF8C00:#FFD700><b>✦ VebaStickers Update Available! ✦</b></gradient>"));
            player.sendMessage(ColorUtil.parse(" <gray>Current: </gray><red>v" + currentVersion +
                    "</red> <dark_gray>➔</dark_gray> <gray>Latest: </gray><green>v" + latestVersion + "</green>"));
            player.sendMessage(ColorUtil.parse(""));

            String updateButton = "<click:run_command:'/vsa update download'><hover:show_text:'<green>Click to download and install automatically into plugins/update/!</green>'><gold><b>[⚡ Click to 1-Click Update]</b></gold></hover></click>";
            String releaseButton = releasePageUrl != null
                    ? " <dark_gray>|</dark_gray> <click:open_url:'" + releasePageUrl + "'><hover:show_text:'<gray>View release notes on GitHub</gray>'><aqua><b>[🌐 Release Notes]</b></aqua></hover></click>"
                    : "";

            player.sendMessage(ColorUtil.parse(" " + updateButton + releaseButton));
            player.sendMessage(ColorUtil.parse("<dark_gray>────────────────────────────────────────</dark_gray>"));
        }, 50L);
    }

    private boolean isNewerVersion(String remote, String local) {
        try {
            String[] remoteParts = remote.replaceAll("[^0-9.]", "").split("\\.");
            String[] localParts = local.replaceAll("[^0-9.]", "").split("\\.");

            int maxLen = Math.max(remoteParts.length, localParts.length);
            for (int i = 0; i < maxLen; i++) {
                int r = i < remoteParts.length ? Integer.parseInt(remoteParts[i]) : 0;
                int l = i < localParts.length ? Integer.parseInt(localParts[i]) : 0;
                if (r > l) return true;
                if (r < l) return false;
            }
        } catch (NumberFormatException ignored) {}
        return false;
    }

    private String extractJsonField(String json, String field) {
        String searchKey = "\"" + field + "\":\"";
        int idx = json.indexOf(searchKey);
        if (idx == -1) return null;
        int start = idx + searchKey.length();
        int end = json.indexOf("\"", start);
        if (end == -1) return null;
        return json.substring(start, end).replace("\\\"", "\"");
    }

    private String extractJarAssetUrl(String json) {
        Pattern pattern = Pattern.compile("\"browser_download_url\":\"(https://[^\"]+?\\.jar)\"");
        Matcher matcher = pattern.matcher(json);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    // ── Getters ─────────────────────────────────────────────────────────────

    public boolean isUpdateAvailable() {
        return updateAvailable;
    }

    public String getLatestVersion() {
        return latestVersion;
    }

    public String getCurrentVersion() {
        return currentVersion;
    }

    public String getReleasePageUrl() {
        return releasePageUrl;
    }

    public String getJarDownloadUrl() {
        return jarDownloadUrl;
    }

    public String getReleaseNotes() {
        return releaseNotes;
    }

    public boolean isDownloading() {
        return isDownloading;
    }
}
