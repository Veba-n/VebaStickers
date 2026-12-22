package com.veba.sticker.hook;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DiscordSRV translation bridge helper.
 * Provides Minecraft <-> Discord emoji code conversion for DiscordSRV integrations.
 */
public class DiscordSRVHook {

    private final StickerPlugin plugin;
    private final boolean available;
    private final Map<String, String> customDiscordEmojiMap = new HashMap<>();
    private static final Pattern CODE_PATTERN = Pattern.compile(":[a-zA-Z0-9_]+:");

    public DiscordSRVHook(StickerPlugin plugin) {
        this.plugin = plugin;
        this.available = Bukkit.getPluginManager().isPluginEnabled("DiscordSRV");
        loadCustomMappings();

        if (this.available) {
            plugin.getLogger().info("[DiscordSRVHook] DiscordSRV detected; translation helpers ready (native webhooks recommended for full embed mirroring).");
        }
    }

    private void loadCustomMappings() {
        customDiscordEmojiMap.clear();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("integrations.discordsrv.custom-emoji-mapping");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                customDiscordEmojiMap.put(key.toLowerCase(), sec.getString(key));
            }
        }
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * Converts Minecraft text with font glyphs or sticker codes into clean Discord text.
     */
    public String convertMinecraftToDiscord(String text) {
        if (text == null || text.isEmpty()) return text;

        String result = text;

        // Replace unicodes with codes or discord custom emojis
        for (Sticker item : plugin.getStickerManager().getAllStickers()) {
            String u = item.getUnicode();
            if (!u.isEmpty() && result.contains(u)) {
                String discordEmoji = customDiscordEmojiMap.get(item.getId().toLowerCase());
                if (discordEmoji == null) {
                    discordEmoji = item.getCode();
                }
                result = result.replace(u, discordEmoji);
            }

            String lu = item.getLargeUnicode();
            if (!lu.isEmpty() && !lu.equals(u) && result.contains(lu)) {
                String discordEmoji = customDiscordEmojiMap.get(item.getId().toLowerCase());
                if (discordEmoji == null) {
                    discordEmoji = item.getCode();
                }
                result = result.replace(lu, discordEmoji);
            }
        }

        return result;
    }

    /**
     * Converts Discord incoming text containing emoji codes into Minecraft font glyphs.
     */
    public String convertDiscordToMinecraft(String text) {
        if (text == null || text.isEmpty() || !text.contains(":")) return text;

        Matcher matcher = CODE_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();

        while (matcher.find()) {
            String code = matcher.group();
            Sticker item = plugin.getStickerManager().getStickerByCode(code);
            if (item != null && !item.getUnicode().isEmpty()) {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(item.getUnicode()));
            } else {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(code));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
