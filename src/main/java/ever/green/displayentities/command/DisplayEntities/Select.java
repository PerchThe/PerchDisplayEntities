package ever.green.displayentities.command.DisplayEntities;

import ever.green.displayentities.C;
import ever.green.displayentities.Util;
import ever.green.displayentities.command.AbstractCommand;
import ever.green.displayentities.command.SubCmd;
import ever.green.displayentities.selection.Editor;
import ever.green.displayentities.selection.SelectionManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public class Select extends SubCmd {
    public Select(@NotNull AbstractCommand cmd) {
        super("select", cmd, true, false);
        addAliases("s", "sel");
    }

    @Override
    public void onCommand(CommandSender sender, String alias, String[] args) {
        double radius = C.DEFAULT_SELECT_RADIUS;
        Player player = ((Player) sender);
        if (player.isDead()) {
            player.sendMessage("§cYou cannot use /de while dead.");
            return;
        }
        if (SelectionManager.isInOtherEditor(player)) {
            player.sendMessage("§cYou must exit your current editor before using /de!");
            return;
        }

        if (args.length > 1) {
            String arg = args[1];
            if (arg.equalsIgnoreCase("gui") || arg.equalsIgnoreCase("list") || arg.equalsIgnoreCase("pick")) {
                double guiRadius = 10.0;
                if (args.length > 2) {
                    try {
                        guiRadius = Math.max(1.0, Math.min(20.0, Double.parseDouble(args[2])));
                    } catch (NumberFormatException ignored) {}
                }
                ListDisplays.openPicker(player, guiRadius);
                return;
            }
            // Try radius
            try {
                radius = Double.parseDouble(arg);
                if (radius <= 0) {
                    sendLanguageString("invalid-radius", null, sender);
                    return;
                }
                if (radius > 10) {
                    radius = 10;
                    sendLanguageString("radius-clamped", null, sender, "%radius%", "10");
                }
                // MULTI-SELECTION: Do NOT clear previous selections
                selectAllDisplays(player, radius, sender);
                return;
            } catch (NumberFormatException ignored) {
                // Not a number, try UUID
            }
            // SINGLE-SELECTION: Clear previous selection
            SelectionManager.deselectAll(player);
            try {
                UUID uuid = UUID.fromString(arg);
                List<Entity> entities = player.getNearbyEntities(48, 800, 48);
                Display target = null;
                for (Entity entity : entities) {
                    if (entity instanceof Display disp
                            && !entity.getScoreboardTags().contains("gp_vis")
                            && entity.getUniqueId().equals(uuid)) {
                        target = disp;
                        break;
                    }
                }
                if (target == null) {
                    sendLanguageString("entity-uuid-not-found", null, sender);
                    return;
                }
                SelectionManager.select(player, target);
                Editor mode = SelectionManager.geteditor(player);
                if (mode == null)
                    SelectionManager.seteditor(player, Editor.POSITION);
                else
                    mode.setup(player);
                sendLanguageString("success", null, sender);
                return;
            } catch (IllegalArgumentException e2) {
                sendLanguageString("invalid-radius-or-uuid", null, sender);
                return;
            }
        }

        // SINGLE-SELECTION: Clear previous selection
        SelectionManager.deselectAll(player);
        selectClosestDisplay(player, radius, sender);
    }

    // Helper to select all Displays within a radius (multi-select)
    private void selectAllDisplays(Player player, double radius, CommandSender sender) {
        List<Display> found = new ArrayList<>();
        for (Entity en : player.getNearbyEntities(radius, radius, radius)) {
            if (en instanceof Display && !en.getScoreboardTags().contains("gp_vis")) {
                found.add((Display) en);
            }
        }
        if (found.isEmpty()) {
            sendLanguageString("none-found", null, sender);
            return;
        }
        for (Display disp : found) {
            SelectionManager.select(player, disp);
        }
        Editor mode = SelectionManager.geteditor(player);
        if (mode == null)
            SelectionManager.seteditor(player, Editor.POSITION);
        else
            mode.setup(player);
        sendLanguageString("selected-multiple", null, sender, "%amount%", String.valueOf(found.size()));
    }

    // Helper to select the closest Display within a radius (single-select)
    private void selectClosestDisplay(Player player, double radius, CommandSender sender) {
        Display target = null;
        double minDistSq = Double.MAX_VALUE;
        for (Entity en : player.getNearbyEntities(Math.min(200, radius), Math.min(200, radius), Math.min(200, radius))) {
            if (en instanceof Display && !en.getScoreboardTags().contains("gp_vis")) {
                double distSq = en.getLocation().distanceSquared(player.getLocation());
                if (target == null || distSq < minDistSq) {
                    target = (Display) en;
                    minDistSq = distSq;
                }
            }
        }
        if (target == null) {
            sendLanguageString("none-found", null, sender);
            return;
        }
        SelectionManager.select(player, target);
        Editor mode = SelectionManager.geteditor(player);
        if (mode == null)
            SelectionManager.seteditor(player, Editor.POSITION);
        else
            mode.setup(player);
        sendLanguageString("success", null, sender);
    }

    @Override
    public List<String> onComplete(CommandSender sender, String[] args) {
        if (args.length == 2 && sender instanceof Player p) {
            Collection<Entity> entities = p.getWorld().getNearbyEntities(p.getLocation(), 5, 8, 5,
                    (entity -> entity instanceof Display && !entity.getScoreboardTags().contains("gp_vis")));
            List<String> completions = Util.complete(args[1], entities, entity -> entity.getUniqueId().toString(), entity -> true);
            completions.addAll(Util.complete(args[1], "gui", "5", "10"));
            return completions;
        }
        return Collections.emptyList();
    }
}