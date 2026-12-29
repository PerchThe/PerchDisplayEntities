package ever.green.displayentities.selection;

import ever.green.displayentities.C;
import ever.green.displayentities.DisplayEntities;
import ever.green.displayentities.Util;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.ComponentBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class SelectionManager {

    public static final NamespacedKey EDITOR_ACTIVE_KEY = new NamespacedKey("evergreen", "editor_active");
    public static final String EDITOR_TAG = "de";

    // Multi-selection support: each player can have a set of selected Displays
    private static final HashMap<Player, Set<Display>> selections = new HashMap<>();
    private static final HashMap<UUID, CopyPasteOption> pasteOptions = new HashMap<>();
    private static final HashMap<Player, Editor> editor = new HashMap<>();
    private static final HashMap<Player, ItemStack[]> inventoryBackup = new HashMap<>();
    private static final HashMap<Player, ItemStack[]> offhandBackup = new HashMap<>();
    private static final HashMap<Player, ItemStack[]> equipmentBackup = new HashMap<>();
    private static BukkitTask cornerFlash;

    private static final int MAX_SELECTION = 100;

    public static boolean hasActiveEditors() {
        return !editor.isEmpty();
    }

    public static boolean isInOtherEditor(@Nullable Player player) {
        if (player == null) return false;
        String activeTag = player.getPersistentDataContainer().get(EDITOR_ACTIVE_KEY, PersistentDataType.STRING);
        if (activeTag != null && !EDITOR_TAG.equals(activeTag)) {
            return true;
        }
        return !isOneditor(player) && player.hasMetadata("evergreen_editor_active");
    }

    public static void clearStaleEditorLock(@Nullable Player player) {
        if (player == null || isOneditor(player)) return;
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        if (EDITOR_TAG.equals(pdc.get(EDITOR_ACTIVE_KEY, PersistentDataType.STRING))) {
            pdc.remove(EDITOR_ACTIVE_KEY);
        }
        player.removeMetadata("evergreen_editor_active", DisplayEntities.get());
    }

    public static boolean canEditHere(@NotNull Player player, @NotNull Location location) {
        if (Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return true;
        Claim claim = GriefPrevention.instance.dataStore.getClaimAt(location, false, null);
        if (claim == null) return true;
        return claim.allowBuild(player, location.getBlock().getType()) == null;
    }

    public static boolean isWithinEditRange(@NotNull Player player, @Nullable Display display) {
        if (display == null || !display.isValid()) return false;
        if (!display.getWorld().equals(player.getWorld())) return false;
        return display.getLocation().distanceSquared(player.getLocation()) <= C.MAX_EDIT_RADIUS_SQUARED;
    }

    @Nullable
    public static ItemStack[] getInventoryBackup(@NotNull Player player) {
        return inventoryBackup.get(player);
    }

    /**
     * Add a Display to the player's selection set.
     * Use this for multi-selection (e.g., radius command).
     */
    public static void select(@NotNull Player player, @NotNull Display display) {
        Set<Display> set = selections.computeIfAbsent(player, k -> new HashSet<>());
        if (set.size() >= MAX_SELECTION) {
            player.sendMessage("§cYou cannot select more than " + MAX_SELECTION + " entities at once.");
            return;
        }
        set.add(display);
        Editor mode = SelectionManager.geteditor(player);
        if (mode != null)
            mode.setup(player);
        player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.9F);
        Util.flashEntities(player, display);
    }

    /**
     * Remove a specific Display from the player's selection set.
     * Removes by UUID to avoid instance issues.
     */
    public static boolean deselect(@NotNull Player player, @NotNull Display display) {
        Set<Display> set = selections.get(player);
        if (set != null) {
            boolean removed = set.removeIf(e -> e.getUniqueId().equals(display.getUniqueId()));
            if (removed) {
                player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.1F);
                if (set.isEmpty()) {
                    selections.remove(player);
                    Editor mode = SelectionManager.geteditor(player);
                    if (mode != null)
                        mode.setup(player);
                }
                return true;
            }
        }
        return false;
    }

    /**
     * Remove all selections for the player.
     * Use this before single-selection commands to preserve legacy behavior.
     */
    public static boolean deselectAll(@NotNull Player player) {
        boolean hadSelection = selections.containsKey(player);
        if (hadSelection)
            player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.1F);
        if (selections.remove(player) != null) {
            Editor mode = SelectionManager.geteditor(player);
            if (mode != null)
                mode.setup(player);
            return true;
        }
        return false;
    }

    /**
     * Legacy compatibility: Remove all selections for the player.
     * This allows old code calling deselect(player) to still work.
     */
    public static boolean deselect(@NotNull Player player) {
        return deselectAll(player);
    }

    /**
     * Get the first selected Display for legacy compatibility.
     * Old code using getSelection() will still work.
     */
    @Nullable
    public static Display getSelection(@NotNull Player player) {
        Set<Display> set = selections.get(player);
        if (set != null && !set.isEmpty())
            return set.iterator().next();
        return null;
    }

    /**
     * Get all selected Displays for a player.
     * Use this for multi-selection features.
     */
    @NotNull
    public static Set<Display> getSelections(@NotNull Player player) {
        return selections.getOrDefault(player, Collections.emptySet());
    }

    /**
     * Legacy: true if at least one selection.
     */
    public static boolean hasSelection(@NotNull Player player) {
        return getSelection(player) != null;
    }

    public static boolean isOneditor(@NotNull Player player) {
        return geteditor(player) != null;
    }

    public static boolean seteditor(@NotNull Player player, @Nullable Editor mode) {
        Editor now = geteditor(player);
        if (now == mode) {
            if (mode == null) clearStaleEditorLock(player);
            return false;
        }

        // Entry Logic
        if (!editor.containsKey(player)) {
            if (mode == null) {
                clearStaleEditorLock(player);
                return false;
            }
            if (player.isDead() || !player.isOnline()) {
                player.sendMessage("§cYou cannot enter editor mode while dead.");
                return false;
            }
            // Stop them if EntityEditor or ArtMap is active!
            if (isInOtherEditor(player)) {
                player.sendMessage("§cYou must exit your current editor before opening another!");
                return false;
            }

            // Close any open inventory so cursor items return safely before snapshotting
            player.closeInventory();

            // Set the shared PDC + metadata lock so EntityEditor/ArtMap/Graves/Shulkers see it
            player.getPersistentDataContainer().set(EDITOR_ACTIVE_KEY, PersistentDataType.STRING, EDITOR_TAG);
            player.setMetadata("evergreen_editor_active", new FixedMetadataValue(DisplayEntities.get(), EDITOR_TAG));

            inventoryBackup.put(player, player.getInventory().getStorageContents());
            offhandBackup.put(player, player.getInventory().getExtraContents());
            equipmentBackup.put(player, player.getInventory().getArmorContents());
            player.getInventory().clear();
            if (!selections.containsKey(player))
                player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.9F);
        }

        // Exit Logic
        if (mode == null) {
            editor.remove(player);
            selections.remove(player);
            player.getInventory().clear();
            ItemStack[] storage = inventoryBackup.remove(player);
            ItemStack[] extra = offhandBackup.remove(player);
            ItemStack[] armor = equipmentBackup.remove(player);
            if (storage != null) player.getInventory().setStorageContents(storage);
            if (extra != null) player.getInventory().setExtraContents(extra);
            if (armor != null) player.getInventory().setArmorContents(armor);
            player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.1F);

            // Remove the shared lock so other editors/graves/shulkers can open again
            PersistentDataContainer pdc = player.getPersistentDataContainer();
            if (EDITOR_TAG.equals(pdc.get(EDITOR_ACTIVE_KEY, PersistentDataType.STRING))) {
                pdc.remove(EDITOR_ACTIVE_KEY);
            }
            player.removeMetadata("evergreen_editor_active", DisplayEntities.get());

            if (DisplayEntities.get().getConfig().loadBoolean("editor.actionbar_reminder", true))
                player.spigot().sendMessage(ChatMessageType.ACTION_BAR, new ComponentBuilder().create());
        } else {
            editor.put(player, mode);
            mode.setup(player);
        }

        if (editor.isEmpty() && cornerFlash != null) {
            cornerFlash.cancel();
            cornerFlash = null;
        }
        if (!editor.isEmpty() && cornerFlash == null) {
            cornerFlash = new BukkitRunnable() {
                long counter = 0;

                @Override
                public void run() {
                    counter++;
                    editor.keySet().forEach(p -> {
                        if (!(p.isValid() && p.isOnline()))
                            return;
                        if (DisplayEntities.get().getConfig().loadBoolean("editor.actionbar_reminder", true) && counter % 5 == 0)
                            p.spigot().sendMessage(ChatMessageType.ACTION_BAR, new ComponentBuilder(
                                    DisplayEntities.get().getLanguageConfig(p).getMessage("editor.reminder",
                                            "&6You are on (Display) Editor Mode")).create());
                    });
                    // Show particles for all selected displays
                    selections.forEach((p, dispSet) -> {
                        if (!(p.isValid() && p.isOnline()))
                            return;
                        for (Display disp : dispSet) {
                            if (disp.isValid() && p.getWorld().equals(disp.getWorld()))
                                p.spawnParticle(Util.isVersionAfter(1,20,5)?
                                                Particle.DUST:Particle.valueOf("REDSTONE"), disp.getLocation(),
                                        1, 0, 0, 0, 0,
                                        new Particle.DustOptions(Color.RED, 0.5F));
                        }
                    });
                }
            }.runTaskTimer(DisplayEntities.get(), 2L, 2L);
        }
        return true;
    }

    @Nullable
    public static Editor geteditor(@NotNull Player player) {
        return editor.get(player);
    }

    public static void swapeditor(@NotNull Player player) {
        swapeditor(player, 1);
    }

    public static void swapeditor(@NotNull Player player, int amount) {
        Editor mode = geteditor(player);
        if (mode == null)
            seteditor(player, Editor.POSITION);
        else
            seteditor(player, Editor.values()[(Editor.values().length + mode.ordinal() + amount) % Editor.values().length]);
    }

    public static CopyPasteOption getCopyPasteOption(@NotNull Player player) {
        return pasteOptions.computeIfAbsent(player.getUniqueId(), k -> new CopyPasteOption());
    }

    public static void clearCopyPasteOption(@NotNull UUID uuid) {
        pasteOptions.remove(uuid);
    }
}