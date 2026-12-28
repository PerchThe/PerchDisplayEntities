package ever.green.displayentities.command.DisplayEntities;

import ever.green.displayentities.UtilsString;
import ever.green.displayentities.command.AbstractCommand;
import ever.green.displayentities.command.SubCmd;
import ever.green.displayentities.selection.EditHistoryManager;
import ever.green.displayentities.selection.Editor;
import ever.green.displayentities.selection.SelectionManager;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public class Rename extends SubCmd {
    public Rename(@NotNull AbstractCommand cmd) {
        super("rename", cmd, true, false);
        addAliases("rn");
    }

    @Override
    public void onCommand(CommandSender sender, String alias, String[] args) {
        Player player = (Player) sender;
        Set<Display> selections = SelectionManager.getSelections(player);
        Display primary = SelectionManager.getSelection(player);
        if (selections.isEmpty() || primary == null || !primary.isValid()) {
            sendLanguageString("none-selected", null, sender);
            return;
        }

        String formatted = null;
        if (args.length > 1) {
            String raw = String.join(" ", Arrays.asList(args).subList(1, args.length)).trim();
            if (!raw.isEmpty() && !raw.equalsIgnoreCase("clear")) {
                formatted = UtilsString.fix(raw, null, true);
            }
        }

        List<Display> editable = new java.util.ArrayList<>();
        for (Display d : selections) {
            if (d != null && d.isValid() && canEditHere(player, d.getLocation())) {
                editable.add(d);
            }
        }

        if (editable.isEmpty()) {
            player.sendMessage("§cYou are not trusted in this claim.");
            return;
        }

        final String finalFormatted = formatted;
        EditHistoryManager.recordModify(player, finalFormatted == null ? "Clear Name" : "Rename", editable, () -> {
            for (Display d : editable) {
                d.setCustomName(finalFormatted);
                d.setCustomNameVisible(false);
            }
        });

        Editor mode = SelectionManager.geteditor(player);
        if (mode != null) {
            mode.setup(player);
        }
        sendLanguageString(formatted == null ? "cleared" : "success", null, sender);
    }

    private boolean canEditHere(Player player, Location location) {
        if (Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return true;
        Claim claim = GriefPrevention.instance.dataStore.getClaimAt(location, false, null);
        if (claim == null) return true;
        return claim.allowBuild(player, location.getBlock().getType()) == null;
    }

    @Override
    public List<String> onComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            return List.of("clear");
        }
        return Collections.emptyList();
    }
}
