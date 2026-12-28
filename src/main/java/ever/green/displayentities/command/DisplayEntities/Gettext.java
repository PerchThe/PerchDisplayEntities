package ever.green.displayentities.command.DisplayEntities;

import ever.green.displayentities.command.AbstractCommand;
import ever.green.displayentities.command.SubCmd;
import ever.green.displayentities.selection.SelectionManager;
import ever.green.displayentities.selection.TextDisplayHelper;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;

public class Gettext extends SubCmd {
    public Gettext(@NotNull AbstractCommand cmd) {
        super("gettext", cmd, true, false);
        addAliases("gt", "lines");
    }

    @Override
    public String getPermission() {
        return "evergreendisplayentities.displayentities.settext";
    }

    @Override
    public void onCommand(CommandSender sender, String alias, String[] args) {
        Player player = (Player) sender;
        Display sel = SelectionManager.getSelection(player);
        if (sel == null) {
            player.sendMessage("§cNo Display Entity selected.");
            return;
        }
        if (!(sel instanceof TextDisplay td)) {
            player.sendMessage("§cSelected Display Entity is not a Text Display.");
            return;
        }
        if (!SelectionManager.isWithinEditRange(player, sel)) {
            player.sendMessage("§cSelected display is too far away or in another world.");
            return;
        }
        TextDisplayHelper.sendInteractiveLines(player, td);
    }

    @Override
    public List<String> onComplete(CommandSender sender, String[] args) {
        return Collections.emptyList();
    }
}
