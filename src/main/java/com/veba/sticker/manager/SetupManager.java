package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.util.ColorUtil;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import com.veba.sticker.util.SoundUtil;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;

/**
 * Manages first-time administrative onboarding, version upgrade announcements,
 * the interactive Book & Quill setup wizard, and 1-click default content management.
 */
public class SetupManager {

    private final StickerPlugin plugin;
    private final File setupFile;
    private FileConfiguration setupConfig;

    private boolean initialSetupCompleted;
    private String lastSeenVersion = "";
    private String configuredBy = "";
    private long configuredAt = 0L;

    private static final TextColor GOLD = TextColor.color(0xFF, 0xAA, 0x00);
    private static final TextColor DARK_GREEN = TextColor.color(0x00, 0xAA, 0x00);
    private static final TextColor DARK_AQUA = TextColor.color(0x00, 0xAA, 0xAA);
    private static final TextColor GRAY = TextColor.color(0x55, 0x55, 0x55);
    private static final TextColor RED = TextColor.color(0xAA, 0x00, 0x00);

    public SetupManager(StickerPlugin plugin) {
        this.plugin = plugin;
        this.setupFile = new File(plugin.getDataFolder(), "setup_state.yml");
        loadState();
    }

    public synchronized void loadState() {
        if (!setupFile.exists()) {
            this.initialSetupCompleted = false;
            this.lastSeenVersion = "";
            saveState();
            return;
        }

        this.setupConfig = YamlConfiguration.loadConfiguration(setupFile);
        this.initialSetupCompleted = setupConfig.getBoolean("initial-setup-completed", false);
        this.lastSeenVersion = setupConfig.getString("last-seen-version", "");
        this.configuredBy = setupConfig.getString("configured-by", "");
        this.configuredAt = setupConfig.getLong("configured-at", 0L);
    }

    public synchronized void saveState() {
        if (setupConfig == null) {
            setupConfig = new YamlConfiguration();
        }
        setupConfig.set("initial-setup-completed", initialSetupCompleted);
        setupConfig.set("last-seen-version", lastSeenVersion);
        setupConfig.set("configured-by", configuredBy);
        setupConfig.set("configured-at", configuredAt);

        try {
            setupConfig.save(setupFile);
        } catch (Exception e) {
            plugin.getLogger().warning("Could not save setup_state.yml: " + e.getMessage());
        }
    }

    public boolean isSetupCompleted() {
        return initialSetupCompleted;
    }

    /**
     * Checks if this player is an OP or has sticker.admin, and whether the server
     * needs to prompt for first-time configuration or a newly upgraded version.
     */
    public boolean shouldPromptAdmin(Player player) {
        if (!player.isOp() && !player.hasPermission("sticker.admin")) {
            return false;
        }

        String currentVersion = plugin.getDescription().getVersion();
        if (!initialSetupCompleted) {
            return true;
        }

        // Trigger once per new plugin release/update for the highest rank admin
        return !currentVersion.equalsIgnoreCase(lastSeenVersion);
    }

    public synchronized void markVersionAcknowledged(Player player) {
        this.lastSeenVersion = plugin.getDescription().getVersion();
        if (configuredBy.isEmpty()) {
            this.configuredBy = player.getName();
        }
        saveState();
    }

    public synchronized void markSetupCompleted(Player player) {
        this.initialSetupCompleted = true;
        this.lastSeenVersion = plugin.getDescription().getVersion();
        this.configuredBy = player.getName();
        this.configuredAt = System.currentTimeMillis();
        saveState();
    }

    /**
     * Builds and opens the authentic interactive Welcome Book & Quill.
     */
    public void openWelcomeBook(Player player) {
        String ver = plugin.getDescription().getVersion();
        List<Component> pages = new ArrayList<>();

        // ── Page 1: Welcome & Overview ──
        TextComponent.Builder p1 = Component.text();
        p1.append(Component.text("✦ VebaStickers ✦\n").color(GOLD).decorate(TextDecoration.BOLD));
        p1.append(Component.text("Release v" + ver + "\n").color(NamedTextColor.DARK_GRAY));
        p1.append(Component.text("-------------------\n").color(GRAY));
        p1.append(Component.text("Welcome to VebaStickers!\n\n").color(NamedTextColor.BLACK));
        p1.append(Component.text("Universal HD Stickers, Emojis & Discord Mirror Suite for Paper & Spigot.\n\n").color(NamedTextColor.DARK_GRAY));
        p1.append(Component.text("Click below to run the visual Setup Wizard:\n\n").color(NamedTextColor.BLACK));

        p1.append(Component.text("[⚙ Run Setup GUI]\n")
                .color(DARK_GREEN).decorate(TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/vsa setup"))
                .hoverEvent(HoverEvent.showText(Component.text("Click to open the interactive Setup Dashboard GUI"))));

        p1.append(Component.text("\n[📖 Read Setup Guide ➔]")
                .color(DARK_AQUA)
                .clickEvent(ClickEvent.changePage(2))
                .hoverEvent(HoverEvent.showText(Component.text("Next Page"))));
        pages.add(p1.build());

        // ── Page 2: Core Components ──
        TextComponent.Builder p2 = Component.text();
        p2.append(Component.text("✦ Core Settings ✦\n").color(GOLD).decorate(TextDecoration.BOLD));
        p2.append(Component.text("-------------------\n").color(GRAY));

        p2.append(Component.text("• Resource Pack:\n").color(NamedTextColor.BLACK));
        p2.append(Component.text("  [📦 Pack Delivery]\n")
                .color(DARK_AQUA)
                .clickEvent(ClickEvent.runCommand("/vsa pack"))
                .hoverEvent(HoverEvent.showText(Component.text("Configure HTTP or external pack delivery"))));

        p2.append(Component.text("• Discord Webhook Suite:\n").color(NamedTextColor.BLACK));
        p2.append(Component.text("  [⚙ Settings] ").color(DARK_GREEN)
                .clickEvent(ClickEvent.runCommand("/vsa discord"))
                .hoverEvent(HoverEvent.showText(Component.text("Open Discord Webhook control panel"))));
        p2.append(Component.text("[🔗 Test]\n").color(DARK_AQUA)
                .clickEvent(ClickEvent.runCommand("/vsa discord test"))
                .hoverEvent(HoverEvent.showText(Component.text("Test Discord Webhook latency & 3D heads"))));

        p2.append(Component.text("• Multi-Language (i18n):\n").color(NamedTextColor.BLACK));
        p2.append(Component.text("  [🌐 Change Language]\n")
                .color(DARK_AQUA)
                .clickEvent(ClickEvent.runCommand("/vsa lang gui"))
                .hoverEvent(HoverEvent.showText(Component.text("Select server default language"))));

        p2.append(Component.text("\n[Page 3: Default Content ➔]")
                .color(GOLD)
                .clickEvent(ClickEvent.changePage(3))
                .hoverEvent(HoverEvent.showText(Component.text("Manage sample stickers and emojis"))));
        pages.add(p2.build());

        // ── Page 3: 1-Click Default Content & Complete ──
        TextComponent.Builder p3 = Component.text();
        p3.append(Component.text("✦ Default Content ✦\n").color(GOLD).decorate(TextDecoration.BOLD));
        p3.append(Component.text("-------------------\n").color(GRAY));
        p3.append(Component.text("Out of the box, sample stickers & 60+ emojis are included.\n\n").color(NamedTextColor.DARK_GRAY));

        p3.append(Component.text("[🗑 Purge Defaults]\n")
                .color(RED).decorate(TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/vsa purge defaults"))
                .hoverEvent(HoverEvent.showText(Component.text("1-Click wipe default sample content for a clean server"))));

        p3.append(Component.text("Wipe sample content.\n\n").color(NamedTextColor.GRAY));

        p3.append(Component.text("[✨ Restore Defaults]\n")
                .color(DARK_AQUA).decorate(TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/vsa restore defaults"))
                .hoverEvent(HoverEvent.showText(Component.text("Restore default stickers & 60+ emojis"))));

        p3.append(Component.text("Re-add sample pack.\n\n").color(NamedTextColor.GRAY));

        p3.append(Component.text("[✔ Complete & Dismiss]\n")
                .color(DARK_GREEN).decorate(TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/vsa complete"))
                .hoverEvent(HoverEvent.showText(Component.text("Finish setup and close wizard"))));
        pages.add(p3.build());

        Book book = Book.book(
                Component.text("VebaStickers Setup"),
                Component.text("Veba"),
                pages
        );

        player.openBook(book);
        SoundUtil.playPageTurn(player);
    }

    /**
     * Purges default stickers and emojis with 1 click, leaving custom content intact.
     */
    public boolean purgeAllDefaults(CommandSender sender) {
        try {
            File stickersFile = new File(plugin.getDataFolder(), "stickers.yml");
            File emojisFile = new File(plugin.getDataFolder(), "emojis.yml");

            // Backup files first
            if (stickersFile.exists()) {
                File backupStickers = new File(plugin.getDataFolder(), "stickers.yml.bak");
                Files.copy(stickersFile.toPath(), backupStickers.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            if (emojisFile.exists()) {
                File backupEmojis = new File(plugin.getDataFolder(), "emojis.yml.bak");
                Files.copy(emojisFile.toPath(), backupEmojis.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }

            // Create blank minimal stickers.yml
            YamlConfiguration cleanStickers = new YamlConfiguration();
            cleanStickers.createSection("categories");
            cleanStickers.createSection("stickers");
            cleanStickers.save(stickersFile);

            // Create blank minimal emojis.yml
            YamlConfiguration cleanEmojis = new YamlConfiguration();
            cleanEmojis.createSection("categories");
            cleanEmojis.createSection("emojis");
            cleanEmojis.save(emojisFile);

            // Reload memory & recompile pack
            plugin.getStickerManager().loadStickers();
            plugin.getDynamicPackManager().generateAndSyncPack();
            plugin.getResourcePackManager().updateCachedSha1();

            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green><b>✔ Default stickers and emojis have been purged!</b> Backups saved to .bak files.</green>"));
            return true;
        } catch (Exception e) {
            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Error purging defaults: " + e.getMessage() + "</red>"));
            return false;
        }
    }

    /**
     * Restores default stickers and emojis from embedded JAR resources.
     */
    public boolean restoreAllDefaults(CommandSender sender) {
        try {
            File stickersFile = new File(plugin.getDataFolder(), "stickers.yml");
            File emojisFile = new File(plugin.getDataFolder(), "emojis.yml");

            plugin.saveResource("stickers.yml", true);
            plugin.saveResource("emojis.yml", true);

            // Reload memory & recompile pack
            plugin.getStickerManager().loadStickers();
            plugin.getDynamicPackManager().generateAndSyncPack();
            plugin.getResourcePackManager().updateCachedSha1();

            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<green><b>✔ Default stickers and 60+ emojis restored successfully!</b> Resource pack recompiled.</green>"));
            return true;
        } catch (Exception e) {
            sender.sendMessage(ColorUtil.parse(plugin.getConfigManager().getPrefix() + "<red>Error restoring defaults: " + e.getMessage() + "</red>"));
            return false;
        }
    }
}
