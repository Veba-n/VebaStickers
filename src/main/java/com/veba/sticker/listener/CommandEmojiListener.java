package com.veba.sticker.listener;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Universal in-game integration: Intercepts private messaging and broadcast commands
 * (/msg, /tell, /w, /r, /broadcast, /shout) to convert emoji codes into font glyphs.
 */
public class CommandEmojiListener implements Listener {

    private final StickerPlugin plugin;
    private static final Pattern CODE_PATTERN = Pattern.compile(":[a-zA-Z0-9_]+:");
    private final Set<String> defaultMonitored = new HashSet<>(Arrays.asList(
            "msg", "tell", "whisper", "w", "r", "reply", "broadcast", "bc", "shout", "me"
    ));

    public CommandEmojiListener(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        if (!plugin.getConfig().getBoolean("integrations.commands.enabled", true)) {
            return;
        }

        String rawCommand = event.getMessage();
        if (rawCommand == null || !rawCommand.startsWith("/")) {
            return;
        }
        int firstColon = rawCommand.indexOf(':');
        if (firstColon == -1 || firstColon == rawCommand.lastIndexOf(':')) {
            return;
        }

        Player player = event.getPlayer();
        if (!player.hasPermission("vebastickers.emoji.command") && !player.hasPermission("vebastickers.use")) {
            return;
        }

        // Security: Prevent banned players from using emojis in commands
        if (plugin.getPlayerDataManager() != null && plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
            return;
        }

        String withoutSlash = rawCommand.substring(1).trim();
        int firstSpace = withoutSlash.indexOf(' ');
        if (firstSpace == -1) return;

        String cmdLabel = withoutSlash.substring(0, firstSpace).toLowerCase();
        int colonIdx = cmdLabel.indexOf(':'); // Handle plugin:cmd namespace (e.g. essentials:msg)
        if (colonIdx != -1) {
            cmdLabel = cmdLabel.substring(colonIdx + 1);
        }

        List<String> monitored = plugin.getConfig().getStringList("integrations.commands.monitored-commands");
        Set<String> monitoredSet = (monitored != null && !monitored.isEmpty()) ? new HashSet<>(monitored) : defaultMonitored;

        if (!monitoredSet.contains(cmdLabel)) {
            return;
        }

        String args = withoutSlash.substring(firstSpace + 1);
        String replacedArgs = replaceEmojiCodes(player, args);

        if (!args.equals(replacedArgs)) {
            event.setMessage("/" + withoutSlash.substring(0, firstSpace) + " " + replacedArgs);
        }
    }

    private String replaceEmojiCodes(Player player, String text) {
        Matcher matcher = CODE_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();

        while (matcher.find()) {
            String code = matcher.group();
            Sticker item = plugin.getStickerManager().getStickerByCode(code);
            if (item != null && item.isAllowedInCommands() && plugin.getPermissionManager().canUseSticker(player, item)) {
                String replacement = !item.getUnicode().isEmpty() ? item.getUnicode() :
                        (!item.getFallbackChar().isEmpty() ? item.getFallbackChar() : code);
                matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
            } else {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(code));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
