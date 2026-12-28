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

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class Settext extends SubCmd {
    public Settext(@NotNull AbstractCommand cmd) {
        super("settext", cmd, true, false);
        addAliases("text", "st");
    }

    @Override
    public void onCommand(CommandSender sender, String alias, String[] args) {
        Player player = (Player) sender;
        Display sel = SelectionManager.getSelection(player);
        if (sel == null) {
            sendLanguageString("none-selected", null, sender);
            return;
        }
        if (!(sel instanceof TextDisplay)) {
            sendLanguageString("wrong-type", null, sender);
            return;
        }
        if (!SelectionManager.isWithinEditRange(player, sel)) {
            player.sendMessage("§cSelected display is too far away or in another world.");
            return;
        }
        if (!SelectionManager.canEditHere(player, sel.getLocation())) {
            player.sendMessage("§cYou need to be trusted to use this command here.");
            return;
        }
        String text = "";
        if (args.length > 1) {
            text = String.join(" ", Arrays.asList(args).subList(1, args.length));
        }
        TextDisplayHelper.setText(player, (TextDisplay) sel, text, true);
        sendLanguageString("success", null, sender);
    }

    @Override
    public List<String> onComplete(CommandSender sender, String[] args) {
        return Collections.emptyList();
    }
}
