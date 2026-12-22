package com.veba.sticker.manager;

import com.veba.sticker.StickerPlugin;
import com.veba.sticker.model.Sticker;
import com.veba.sticker.util.SchedulerUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Universal Floating Hologram Sticker Manager (MC 1.12 - 1.21.4+ & Bedrock/Geyser).
 *
 * Supported engines:
 *   1. ARMOR_STAND (Default / Recommended):
 *      - Invisible marker ArmorStand wearing the custom sticker item (2.6x Mega CustomModelData).
 *      - Ultra-stable, zero hitbox/physics tick (Marker=true).
 *      - Works universally on 1.12 to 1.21.4+ servers.
 *      - 100% visible and correctly rendered on BOTH Java Edition and Bedrock Edition (via Geyser attachables).
 *
 *   2. TEXT_DISPLAY:
 *      - Modern 1.19.4+ Java TextDisplay entity.
 *      - Java-only (Geyser cannot scale PUA font matrices reliably on Bedrock).
 */
public class FloatingStickerManager {

    public static final boolean IS_TEXT_DISPLAY_SUPPORTED;

    static {
        boolean supported = false;
        try {
            Class.forName("org.bukkit.entity.TextDisplay");
            supported = true;
        } catch (Throwable ignored) {
            supported = false;
        }
        IS_TEXT_DISPLAY_SUPPORTED = supported;
    }

    private final StickerPlugin plugin;
    private final Map<UUID, ActiveHologram> activeHolograms = new ConcurrentHashMap<>();

    public FloatingStickerManager(@NotNull StickerPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("floating-stickers.enabled", true);
    }

    public void setEnabled(boolean enabled) {
        plugin.getConfig().set("floating-stickers.enabled", enabled);
        plugin.saveConfig();
    }

    public void spawnFloatingSticker(@NotNull Player sender, @NotNull Sticker sticker) {
        if (!isEnabled() || !sender.isOnline()) return;

        removeHologram(sender.getUniqueId());

        String engineType = plugin.getConfig().getString("floating-stickers.type", "ARMOR_STAND").toUpperCase();
        if ("TEXT_DISPLAY".equals(engineType) && IS_TEXT_DISPLAY_SUPPORTED) {
            spawnTextDisplayHologram(sender, sticker);
        } else {
            spawnArmorStandHologram(sender, sticker);
        }
    }

    /**
     * Spawns an invisible Marker ArmorStand wearing the enlarged sticker on its head.
     * Fully compatible with 1.12 to 1.21.4+ and renders seamlessly on both Java and Bedrock (Geyser).
     */
    private void spawnArmorStandHologram(Player sender, Sticker sticker) {
        try {
            double heightOffset = plugin.getConfig().getDouble("floating-stickers.height-offset", 2.15);
            int maxTicks = plugin.getConfig().getInt("floating-stickers.duration-ticks", 70);
            boolean hideFromSender = plugin.getConfig().getBoolean("floating-stickers.hide-from-sender", true);

            Location spawnLoc = sender.getLocation().add(0, heightOffset, 0);

            // Prepare sticker item with 2.6x Mega CustomModelData
            int baseCmd = sticker.getCustomModelData();
            if (baseCmd <= 0) {
                baseCmd = 1000 + Math.abs(sticker.getId().toLowerCase().hashCode() % 8000);
            }
            int megaCmd = baseCmd + 50000;

            Material mat = sticker.getIconMaterial() != null ? sticker.getIconMaterial() : Material.PAPER;
            ItemStack item = new ItemStack(mat);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                com.veba.sticker.util.ItemUtil.setDisplayName(meta, sticker.getName());
                com.veba.sticker.util.ItemUtil.setLore(meta, Collections.singletonList(sticker.getCode()));
                com.veba.sticker.util.ItemUtil.setCustomModelData(meta, megaCmd);
                item.setItemMeta(meta);
            }

            ArmorStand spawned;
            try {
                spawned = spawnLoc.getWorld().spawn(spawnLoc, ArmorStand.class, this::configureArmorStand);
            } catch (Throwable t) {
                spawned = spawnLoc.getWorld().spawn(spawnLoc, ArmorStand.class);
                configureArmorStand(spawned);
            }
            final ArmorStand stand = spawned;

            // Equip helmet
            try {
                if (stand.getEquipment() != null) {
                    stand.getEquipment().setHelmet(item);
                }
            } catch (Throwable ignored) {}

            // Show to all players (or hide from sender)
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                showToViewerIfEligible(viewer, sender, stand, hideFromSender, false);
            }

            // Follow-and-bob task (Folia entity-scheduler & Paper/Spigot compatible)
            final int[] ticks = {0};
            SchedulerUtil.TaskHandle task = SchedulerUtil.runEntityTimer(plugin, stand, 1L, 1L, handle -> {
                if (!sender.isOnline() || sender.isDead()
                        || !stand.isValid() || stand.isDead()) {
                    handle.cancel();
                    safeRemove(stand);
                    activeHolograms.remove(sender.getUniqueId());
                    return;
                }

                ticks[0]++;
                if (ticks[0] >= maxTicks) {
                    handle.cancel();
                    safeRemove(stand);
                    activeHolograms.remove(sender.getUniqueId());
                    return;
                }

                double yBob = Math.sin(ticks[0] * 0.12) * 0.06;
                Location loc = sender.getLocation().add(0, heightOffset + yBob, 0);
                loc.setYaw(sender.getLocation().getYaw());
                SchedulerUtil.teleportEntity(stand, loc);
            });

            activeHolograms.put(sender.getUniqueId(), new ActiveHologram(stand, task, false));

        } catch (Throwable t) {
            plugin.getLogger().fine("[FloatingStickers] ArmorStand spawn error: " + t.getMessage());
        }
    }

    private void configureArmorStand(ArmorStand as) {
        as.setVisible(false);
        as.setGravity(false);
        try { as.setMarker(true); } catch (Throwable ignored) {}
        try { as.setSmall(true); } catch (Throwable ignored) {}
        try { as.setBasePlate(false); } catch (Throwable ignored) {}
        try { as.setArms(false); } catch (Throwable ignored) {}
        try { as.setCustomNameVisible(false); } catch (Throwable ignored) {}
        try { as.setCanPickupItems(false); } catch (Throwable ignored) {}
        try { as.setCollidable(false); } catch (Throwable ignored) {}
        try { as.setInvulnerable(true); } catch (Throwable ignored) {}
        try { as.setPersistent(false); } catch (Throwable ignored) {}
        try { as.setVisibleByDefault(false); } catch (Throwable ignored) {}
    }

    /**
     * Spawns a modern 1.19.4+ TextDisplay entity (Java-only).
     */
    private void spawnTextDisplayHologram(Player sender, Sticker sticker) {
        try {
            double heightOffset = plugin.getConfig().getDouble("floating-stickers.height-offset", 2.15);
            float scale = (float) plugin.getConfig().getDouble("floating-stickers.scale", 2.2);
            int maxTicks = plugin.getConfig().getInt("floating-stickers.duration-ticks", 70);
            boolean hideFromSender = plugin.getConfig().getBoolean("floating-stickers.hide-from-sender", true);

            Location spawnLoc = sender.getLocation().add(0, heightOffset, 0);

            String glyph = sticker.getUnicode();
            if (glyph == null || glyph.isEmpty()) glyph = ":" + sticker.getId() + ":";
            Component glyphComponent = Component.text(glyph);

            TextDisplay display = spawnLoc.getWorld().spawn(spawnLoc, TextDisplay.class, ent -> {
                ent.setBillboard(Display.Billboard.CENTER);
                ent.text(glyphComponent);
                ent.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0));
                ent.setTransformation(new Transformation(
                        new Vector3f(0, 0, 0),
                        new AxisAngle4f(0, 0, 0, 1),
                        new Vector3f(scale, scale, scale),
                        new AxisAngle4f(0, 0, 0, 1)
                ));
                ent.setShadowed(false);
                ent.setSeeThrough(false);
                ent.setViewRange(32.0f);
                ent.setInterpolationDuration(2);
                ent.setInterpolationDelay(0);
                ent.setVisibleByDefault(false);
            });

            // Show to Java Edition viewers
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                showToViewerIfEligible(viewer, sender, display, hideFromSender, true);
            }

            // Follow-and-bob task (Folia entity-scheduler & Paper/Spigot compatible)
            final int[] ticks = {0};
            SchedulerUtil.TaskHandle task = SchedulerUtil.runEntityTimer(plugin, display, 1L, 1L, handle -> {
                if (!sender.isOnline() || sender.isDead()
                        || !display.isValid() || display.isDead()) {
                    handle.cancel();
                    safeRemove(display);
                    activeHolograms.remove(sender.getUniqueId());
                    return;
                }

                ticks[0]++;
                if (ticks[0] >= maxTicks) {
                    handle.cancel();
                    safeRemove(display);
                    activeHolograms.remove(sender.getUniqueId());
                    return;
                }

                double yBob = Math.sin(ticks[0] * 0.12) * 0.06;
                SchedulerUtil.teleportEntity(display, sender.getLocation().add(0, heightOffset + yBob, 0));
            });

            activeHolograms.put(sender.getUniqueId(), new ActiveHologram(display, task, true));

        } catch (Throwable t) {
            plugin.getLogger().fine("[FloatingStickers] TextDisplay spawn error: " + t.getMessage());
        }
    }

    private void showToViewerIfEligible(Player viewer, Player sender, Entity entity,
                                        boolean hideFromSender, boolean isTextDisplay) {
        try {
            // Skip sender if hide-from-sender is true
            if (hideFromSender && viewer.getUniqueId().equals(sender.getUniqueId())) {
                try { viewer.hideEntity(plugin, entity); } catch (Throwable ignored) {}
                return;
            }

            // If TextDisplay, skip Bedrock players (font scale matrix doesn't translate)
            if (isTextDisplay) {
                boolean isBedrock = plugin.getGeyserHook() != null
                        && plugin.getGeyserHook().isBedrockPlayer(viewer);
                if (isBedrock) return;
            }

            // Show entity
            viewer.showEntity(plugin, entity);
        } catch (Throwable ignored) {}
    }

    /** Called when a new player joins while a hologram is active. */
    public void onPlayerJoin(Player newViewer) {
        boolean hideFromSender = plugin.getConfig().getBoolean("floating-stickers.hide-from-sender", true);
        for (Map.Entry<UUID, ActiveHologram> entry : activeHolograms.entrySet()) {
            Player sender = Bukkit.getPlayer(entry.getKey());
            if (sender == null) continue;
            ActiveHologram holo = entry.getValue();
            showToViewerIfEligible(newViewer, sender, holo.entity, hideFromSender, holo.isTextDisplay);
        }
    }

    public void removeHologram(UUID uuid) {
        ActiveHologram holo = activeHolograms.remove(uuid);
        if (holo != null) holo.cleanup();
    }

    public void cleanupAll() {
        for (ActiveHologram holo : activeHolograms.values()) holo.cleanup();
        activeHolograms.clear();
    }

    private static void safeRemove(Entity e) {
        try { if (e != null && e.isValid()) e.remove(); } catch (Throwable ignored) {}
    }

    private static class ActiveHologram {
        final Entity entity;
        final SchedulerUtil.TaskHandle task;
        final boolean isTextDisplay;

        ActiveHologram(Entity entity, SchedulerUtil.TaskHandle task, boolean isTextDisplay) {
            this.entity = entity;
            this.task = task;
            this.isTextDisplay = isTextDisplay;
        }

        void cleanup() {
            try { if (task != null) task.cancel(); } catch (Throwable ignored) {}
            safeRemove(entity);
        }
    }
}
