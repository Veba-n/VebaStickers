package com.veba.sticker.listener;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Universal in-game integration: Allows players to name weapons, tools, and items
 * with custom emojis (e.g., "Fire Sword :fire:", "Crown :star:") in anvils.
 */
public class AnvilEmojiListener implements Listener {

    private final StickerPlugin plugin;
    private static final Pattern CODE_PATTERN = Pattern.compile(":[a-zA-Z0-9_]+:");

    public AnvilEmojiListener(StickerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (!plugin.getConfig().getBoolean("integrations.anvils.enabled", true)) {
            return;
        }

        AnvilInventory inv = event.getInventory();
        ItemStack result = event.getResult();
        String renameText = resolveAnvilRenameText(inv, result);
        if (renameText == null) {
            return;
        }
        int firstColon = renameText.indexOf(':');
        if (firstColon == -1 || firstColon == renameText.lastIndexOf(':')) {
            return;
        }

        HumanEntity viewer = event.getViewers().isEmpty() ? null : event.getViewers().get(0);
        Player player = (viewer instanceof Player) ? (Player) viewer : null;
        if (player == null) return;

        if (!player.hasPermission("vebastickers.emoji.anvil")) {
            return;
        }

        // Security: Prevent banned players from using emojis on anvils
        if (plugin.getPlayerDataManager() != null && plugin.getPlayerDataManager().isBanned(player.getUniqueId())) {
            return;
        }

        if (result == null || com.veba.sticker.util.ItemUtil.isAir(result)) {
            return;
        }

        ItemMeta meta = result.getItemMeta();
        if (meta == null) return;

        String currentName = meta.hasDisplayName() ? meta.getDisplayName() : renameText;
        String replaced = replaceEmojiCodes(player, currentName);

        if (!currentName.equals(replaced)) {
            meta.setDisplayName(replaced);
            result.setItemMeta(meta);
            event.setResult(result);
        }
    }

    private String resolveAnvilRenameText(AnvilInventory inv, ItemStack result) {
        try {
            java.lang.reflect.Method m = inv.getClass().getMethod("getRenameText");
            Object val = m.invoke(inv);
            if (val instanceof String) {
                return (String) val;
            }
        } catch (Throwable ignored) {
            // Spigot / legacy fallback: use resulting item display name
        }
        if (result != null && result.hasItemMeta()) {
            ItemMeta meta = result.getItemMeta();
            if (meta != null && meta.hasDisplayName()) {
                return meta.getDisplayName();
            }
        }
        return null;
    }

    private String replaceEmojiCodes(Player player, String text) {
        Matcher matcher = CODE_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();

        while (matcher.find()) {
            String code = matcher.group();
            Sticker item = plugin.getStickerManager().getStickerByCode(code);
            if (item != null && item.isAllowedOnAnvils() && plugin.getPermissionManager().canUseSticker(player, item)) {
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
