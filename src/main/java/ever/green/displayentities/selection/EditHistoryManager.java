package ever.green.displayentities.selection;

import ever.green.displayentities.DisplayEntities;
import ever.green.displayentities.SoundUtil;
import ever.green.displayentities.Util;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Unified per-player stackable Undo / Redo manager for EvergreenDisplayEntities.
 * Supports MODIFY, CREATE (create & paste), and DELETE batches across single and multi-selections,
 * including automatic UUID remapping when respawning deleted/created entities.
 */
public final class EditHistoryManager {

    private static final int MAX_HISTORY = 25;

    private static final Map<UUID, Deque<EditBatch>> undoStacks = new HashMap<>();
    private static final Map<UUID, Deque<EditBatch>> redoStacks = new HashMap<>();
    private static final Map<UUID, ActiveBatch> activeBatches = new HashMap<>();

    private EditHistoryManager() {}

    public enum ActionKind {
        MODIFY,
        CREATE,
        DELETE
    }

    public static final class DisplayState {
        final Location location;
        final Transformation transformation;
        final Display.Billboard billboard;
        final Display.Brightness brightness;
        final float viewRange;
        final float shadowRadius;
        final float shadowStrength;
        final String customName;
        final boolean customNameVisible;
        // Type-specific
        final BlockData blockData;
        final ItemStack itemStack;
        final ItemDisplay.ItemDisplayTransform itemTransform;
        final Component textComponent;
        final String rawTextPdc;
        final Color textBgColor;
        final byte textOpacity;
        final TextDisplay.TextAlignment textAlignment;
        final boolean textSeeThrough;
        final int textLineWidth;

        private DisplayState(Display d) {
            this.location = d.getLocation().clone();
            Transformation t = d.getTransformation();
            this.transformation = new Transformation(
                    new Vector3f(t.getTranslation()),
                    new Quaternionf(t.getLeftRotation()),
                    new Vector3f(t.getScale()),
                    new Quaternionf(t.getRightRotation())
            );
            this.billboard = d.getBillboard();
            Display.Brightness b = d.getBrightness();
            this.brightness = (b == null) ? null : new Display.Brightness(b.getBlockLight(), b.getSkyLight());
            this.viewRange = d.getViewRange();
            this.shadowRadius = d.getShadowRadius();
            this.shadowStrength = d.getShadowStrength();
            this.customName = d.getCustomName();
            this.customNameVisible = d.isCustomNameVisible();

            if (d instanceof BlockDisplay bd) {
                this.blockData = bd.getBlock() != null ? bd.getBlock().clone() : null;
                this.itemStack = null;
                this.itemTransform = null;
                this.textComponent = null;
                this.rawTextPdc = null;
                this.textBgColor = null;
                this.textOpacity = -1;
                this.textAlignment = null;
                this.textSeeThrough = false;
                this.textLineWidth = 200;
            } else if (d instanceof ItemDisplay id) {
                this.blockData = null;
                this.itemStack = id.getItemStack() != null ? id.getItemStack().clone() : null;
                this.itemTransform = id.getItemDisplayTransform();
                this.textComponent = null;
                this.rawTextPdc = null;
                this.textBgColor = null;
                this.textOpacity = -1;
                this.textAlignment = null;
                this.textSeeThrough = false;
                this.textLineWidth = 200;
            } else if (d instanceof TextDisplay td) {
                this.blockData = null;
                this.itemStack = null;
                this.itemTransform = null;
                this.textComponent = td.text();
                this.rawTextPdc = td.getPersistentDataContainer().get(TextDisplayHelper.RAW_TEXT_KEY, PersistentDataType.STRING);
                Color bg = td.getBackgroundColor();
                this.textBgColor = (bg == null) ? null : Color.fromARGB(bg.getAlpha(), bg.getRed(), bg.getGreen(), bg.getBlue());
                this.textOpacity = td.getTextOpacity();
                this.textAlignment = td.getAlignment();
                this.textSeeThrough = td.isSeeThrough();
                this.textLineWidth = td.getLineWidth();
            } else {
                this.blockData = null;
                this.itemStack = null;
                this.itemTransform = null;
                this.textComponent = null;
                this.rawTextPdc = null;
                this.textBgColor = null;
                this.textOpacity = -1;
                this.textAlignment = null;
                this.textSeeThrough = false;
                this.textLineWidth = 200;
            }
        }

        public static DisplayState capture(@NotNull Display d) {
            return new DisplayState(d);
        }

        public void applyTo(@NotNull Display d) {
            if (location != null && location.getWorld() != null) {
                d.teleport(location);
            }
            d.setTransformation(new Transformation(
                    new Vector3f(transformation.getTranslation()),
                    new Quaternionf(transformation.getLeftRotation()),
                    new Vector3f(transformation.getScale()),
                    new Quaternionf(transformation.getRightRotation())
            ));
            d.setBillboard(billboard);
            d.setBrightness(brightness);
            d.setViewRange(viewRange);
            d.setShadowRadius(shadowRadius);
            d.setShadowStrength(shadowStrength);
            d.setCustomName(customName);
            d.setCustomNameVisible(customNameVisible);

            if (d instanceof BlockDisplay bd && blockData != null) {
                bd.setBlock(blockData.clone());
            } else if (d instanceof ItemDisplay id) {
                if (itemStack != null) id.setItemStack(itemStack.clone());
                if (itemTransform != null) id.setItemDisplayTransform(itemTransform);
            } else if (d instanceof TextDisplay td) {
                if (textComponent != null) td.text(textComponent);
                if (rawTextPdc != null) {
                    td.getPersistentDataContainer().set(TextDisplayHelper.RAW_TEXT_KEY, PersistentDataType.STRING, rawTextPdc);
                } else {
                    td.getPersistentDataContainer().remove(TextDisplayHelper.RAW_TEXT_KEY);
                }
                td.setBackgroundColor(textBgColor);
                td.setTextOpacity(textOpacity);
                if (textAlignment != null) td.setAlignment(textAlignment);
                td.setSeeThrough(textSeeThrough);
                td.setLineWidth(textLineWidth);
            }
        }
    }

    public static final class Entry {
        final ActionKind kind;
        UUID entityId;
        final Location snapshotLocation;
        final EntitySnapshot snapshot;
        final DisplayState beforeState;
        DisplayState afterState;

        private Entry(ActionKind kind, UUID entityId, Location snapshotLocation, EntitySnapshot snapshot,
                      DisplayState beforeState, DisplayState afterState) {
            this.kind = kind;
            this.entityId = entityId;
            this.snapshotLocation = snapshotLocation;
            this.snapshot = snapshot;
            this.beforeState = beforeState;
            this.afterState = afterState;
        }

        static Entry modify(Display d, DisplayState before, DisplayState after) {
            return new Entry(ActionKind.MODIFY, d.getUniqueId(), null, null, before, after);
        }

        static Entry create(Display d) {
            return new Entry(ActionKind.CREATE, d.getUniqueId(), d.getLocation().clone(), d.createSnapshot(), null, null);
        }

        static Entry delete(Display d) {
            return new Entry(ActionKind.DELETE, d.getUniqueId(), d.getLocation().clone(), d.createSnapshot(), null, null);
        }
    }

    public static final class EditBatch {
        final String label;
        final List<Entry> entries;

        EditBatch(String label, List<Entry> entries) {
            this.label = label;
            this.entries = entries;
        }
    }

    private static final class ActiveBatch {
        final String label;
        final Map<UUID, DisplayState> beforeMap = new LinkedHashMap<>();
        final Map<UUID, Display> displayRefs = new LinkedHashMap<>();

        ActiveBatch(String label) {
            this.label = label;
        }
    }

    // --- Batch API for multi-entity hotbar edits ---

    public static void beginBatch(@NotNull Player player, @NotNull String label) {
        activeBatches.put(player.getUniqueId(), new ActiveBatch(label));
    }

    public static void captureBeforeIfBatching(@NotNull Player player, @NotNull Display display) {
        ActiveBatch batch = activeBatches.get(player.getUniqueId());
        if (batch == null || display == null || !display.isValid()) return;
        UUID id = display.getUniqueId();
        if (!batch.beforeMap.containsKey(id)) {
            batch.beforeMap.put(id, DisplayState.capture(display));
            batch.displayRefs.put(id, display);
        }
    }

    public static void commitBatch(@NotNull Player player) {
        ActiveBatch batch = activeBatches.remove(player.getUniqueId());
        if (batch == null || batch.beforeMap.isEmpty()) return;

        List<Entry> entries = new ArrayList<>(batch.beforeMap.size());
        for (Map.Entry<UUID, DisplayState> e : batch.beforeMap.entrySet()) {
            Display d = batch.displayRefs.get(e.getKey());
            if (d != null && d.isValid()) {
                entries.add(Entry.modify(d, e.getValue(), DisplayState.capture(d)));
            }
        }
        if (!entries.isEmpty()) {
            pushUndo(player, new EditBatch(batch.label, entries));
        }
    }

    public static void discardBatch(@NotNull Player player) {
        activeBatches.remove(player.getUniqueId());
    }

    // --- Direct recording API for commands & paste ---

    public static void recordModify(@NotNull Player player, @NotNull String label,
                                    @NotNull Collection<Display> targets, @NotNull Runnable action) {
        Map<UUID, DisplayState> before = new LinkedHashMap<>();
        Map<UUID, Display> refs = new LinkedHashMap<>();
        for (Display d : targets) {
            if (d != null && d.isValid()) {
                before.put(d.getUniqueId(), DisplayState.capture(d));
                refs.put(d.getUniqueId(), d);
            }
        }
        action.run();
        List<Entry> entries = new ArrayList<>();
        for (Map.Entry<UUID, DisplayState> e : before.entrySet()) {
            Display d = refs.get(e.getKey());
            if (d != null && d.isValid()) {
                entries.add(Entry.modify(d, e.getValue(), DisplayState.capture(d)));
            }
        }
        if (!entries.isEmpty()) {
            pushUndo(player, new EditBatch(label, entries));
        }
    }

    public static void recordCreate(@NotNull Player player, @NotNull String label, @NotNull Collection<? extends Entity> created) {
        List<Entry> entries = new ArrayList<>();
        for (Entity en : created) {
            if (en instanceof Display d && d.isValid()) {
                entries.add(Entry.create(d));
            }
        }
        if (!entries.isEmpty()) {
            pushUndo(player, new EditBatch(label, entries));
        }
    }

    public static void recordDelete(@NotNull Player player, @NotNull String label, @NotNull Collection<Display> toDelete) {
        List<Entry> entries = new ArrayList<>();
        for (Display d : toDelete) {
            if (d != null && d.isValid()) {
                entries.add(Entry.delete(d));
            }
        }
        if (!entries.isEmpty()) {
            pushUndo(player, new EditBatch(label, entries));
        }
    }

    private static void pushUndo(@NotNull Player player, @NotNull EditBatch batch) {
        UUID pid = player.getUniqueId();
        Deque<EditBatch> stack = undoStacks.computeIfAbsent(pid, k -> new ArrayDeque<>());
        stack.push(batch);
        while (stack.size() > MAX_HISTORY) {
            stack.removeLast();
        }
        // Any new edit clears the redo stack
        Deque<EditBatch> redo = redoStacks.get(pid);
        if (redo != null) {
            redo.clear();
        }
    }

    // --- Undo / Redo execution ---

    public static int getUndoCount(@NotNull Player player) {
        Deque<EditBatch> stack = undoStacks.get(player.getUniqueId());
        return stack == null ? 0 : stack.size();
    }

    public static int getRedoCount(@NotNull Player player) {
        Deque<EditBatch> stack = redoStacks.get(player.getUniqueId());
        return stack == null ? 0 : stack.size();
    }

    public static boolean undo(@NotNull Player player) {
        UUID pid = player.getUniqueId();
        Deque<EditBatch> stack = undoStacks.get(pid);
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        EditBatch batch = stack.pop();
        List<Entity> affected = new ArrayList<>();
        Map<UUID, UUID> uuidRemaps = new HashMap<>();
        boolean hadSelectionBefore = SelectionManager.hasSelection(player);
        int applied = 0;

        // Apply in reverse order
        for (int i = batch.entries.size() - 1; i >= 0; i--) {
            Entry entry = batch.entries.get(i);
            switch (entry.kind) {
                case MODIFY -> {
                    Display d = findDisplay(entry.entityId);
                    if (d != null && d.isValid()
                            && SelectionManager.canEditHere(player, d.getLocation())
                            && (entry.beforeState.location == null || SelectionManager.canEditHere(player, entry.beforeState.location))) {
                        entry.beforeState.applyTo(d);
                        affected.add(d);
                        applied++;
                    }
                }
                case CREATE -> {
                    Display d = findDisplay(entry.entityId);
                    if (d != null && d.isValid() && SelectionManager.canEditHere(player, d.getLocation())) {
                        SelectionManager.deselect(player, d);
                        d.remove();
                        applied++;
                    }
                }
                case DELETE -> {
                    if (entry.snapshot != null && entry.snapshotLocation != null && entry.snapshotLocation.getWorld() != null
                            && SelectionManager.canEditHere(player, entry.snapshotLocation)) {
                        Entity spawned = entry.snapshot.createEntity(entry.snapshotLocation);
                        if (spawned instanceof Display d) {
                            d.teleport(entry.snapshotLocation);
                            UUID oldId = entry.entityId;
                            UUID newId = d.getUniqueId();
                            entry.entityId = newId;
                            uuidRemaps.put(oldId, newId);
                            affected.add(d);
                            applied++;
                            if (!hadSelectionBefore) {
                                SelectionManager.select(player, d);
                            }
                        }
                    }
                }
            }
        }

        if (!uuidRemaps.isEmpty()) {
            remapUuids(pid, uuidRemaps);
        }

        Deque<EditBatch> redo = redoStacks.computeIfAbsent(pid, k -> new ArrayDeque<>());
        redo.push(batch);
        while (redo.size() > MAX_HISTORY) {
            redo.removeLast();
        }

        if (applied == 0) {
            player.sendMessage("§cCould not undo (entity no longer exists or is in an untrusted claim).");
            SoundUtil.playSoundNo(player);
            refreshBar(player);
            return false;
        }

        if (!affected.isEmpty()) {
            Util.flashEntities(player, affected);
        }
        SoundUtil.playSoundUIClick(player);
        refreshBar(player);
        player.sendMessage("§8» §x§4§8§a§b§7§6Undid §f" + batch.label + " §7(" + applied + (applied == 1 ? " entity" : " entities")
                + " | " + getUndoCount(player) + " back, " + getRedoCount(player) + " ahead)");
        return true;
    }

    public static boolean redo(@NotNull Player player) {
        UUID pid = player.getUniqueId();
        Deque<EditBatch> redo = redoStacks.get(pid);
        if (redo == null || redo.isEmpty()) {
            return false;
        }
        EditBatch batch = redo.pop();
        List<Entity> affected = new ArrayList<>();
        Map<UUID, UUID> uuidRemaps = new HashMap<>();
        int applied = 0;

        for (Entry entry : batch.entries) {
            switch (entry.kind) {
                case MODIFY -> {
                    Display d = findDisplay(entry.entityId);
                    if (d != null && d.isValid() && entry.afterState != null
                            && SelectionManager.canEditHere(player, d.getLocation())
                            && (entry.afterState.location == null || SelectionManager.canEditHere(player, entry.afterState.location))) {
                        entry.afterState.applyTo(d);
                        affected.add(d);
                        applied++;
                    }
                }
                case CREATE -> {
                    if (entry.snapshot != null && entry.snapshotLocation != null && entry.snapshotLocation.getWorld() != null
                            && SelectionManager.canEditHere(player, entry.snapshotLocation)) {
                        Entity spawned = entry.snapshot.createEntity(entry.snapshotLocation);
                        if (spawned instanceof Display d) {
                            d.teleport(entry.snapshotLocation);
                            UUID oldId = entry.entityId;
                            UUID newId = d.getUniqueId();
                            entry.entityId = newId;
                            uuidRemaps.put(oldId, newId);
                            affected.add(d);
                            applied++;
                        }
                    }
                }
                case DELETE -> {
                    Display d = findDisplay(entry.entityId);
                    if (d != null && d.isValid() && SelectionManager.canEditHere(player, d.getLocation())) {
                        SelectionManager.deselect(player, d);
                        d.remove();
                        applied++;
                    }
                }
            }
        }

        if (!uuidRemaps.isEmpty()) {
            remapUuids(pid, uuidRemaps);
        }

        Deque<EditBatch> stack = undoStacks.computeIfAbsent(pid, k -> new ArrayDeque<>());
        stack.push(batch);
        while (stack.size() > MAX_HISTORY) {
            stack.removeLast();
        }

        if (applied == 0) {
            player.sendMessage("§cCould not redo (entity no longer exists or is in an untrusted claim).");
            SoundUtil.playSoundNo(player);
            refreshBar(player);
            return false;
        }

        if (!affected.isEmpty()) {
            Util.flashEntities(player, affected);
        }
        SoundUtil.playSoundUIClick(player);
        refreshBar(player);
        player.sendMessage("§8» §x§4§8§a§b§7§6Redid §f" + batch.label + " §7(" + applied + (applied == 1 ? " entity" : " entities")
                + " | " + getUndoCount(player) + " back, " + getRedoCount(player) + " ahead)");
        return true;
    }

    public static void clearPlayer(@NotNull UUID playerId) {
        undoStacks.remove(playerId);
        redoStacks.remove(playerId);
        activeBatches.remove(playerId);
    }

    @Nullable
    private static Display findDisplay(@Nullable UUID uuid) {
        if (uuid == null) return null;
        Entity e = Bukkit.getEntity(uuid);
        return (e instanceof Display d) ? d : null;
    }

    private static void remapUuids(UUID pid, Map<UUID, UUID> remaps) {
        Deque<EditBatch> u = undoStacks.get(pid);
        if (u != null) {
            for (EditBatch b : u) {
                for (Entry e : b.entries) {
                    UUID mapped = remaps.get(e.entityId);
                    if (mapped != null) e.entityId = mapped;
                }
            }
        }
        Deque<EditBatch> r = redoStacks.get(pid);
        if (r != null) {
            for (EditBatch b : r) {
                for (Entry e : b.entries) {
                    UUID mapped = remaps.get(e.entityId);
                    if (mapped != null) e.entityId = mapped;
                }
            }
        }
    }

    private static void refreshBar(Player player) {
        Editor mode = SelectionManager.geteditor(player);
        if (mode != null && SelectionManager.isOneditor(player)) {
            mode.setup(player);
        }
    }
}
