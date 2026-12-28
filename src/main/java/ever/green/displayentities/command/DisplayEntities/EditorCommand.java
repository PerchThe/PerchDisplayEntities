package ever.green.displayentities.command.DisplayEntities;

import ever.green.displayentities.Util;
import ever.green.displayentities.command.AbstractCommand;
import ever.green.displayentities.command.SubCmd;
import ever.green.displayentities.selection.SelectionManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ever.green.displayentities.selection.Editor;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class EditorCommand extends SubCmd {
    public EditorCommand(@NotNull AbstractCommand cmd) {
        super("Editor", cmd, true, false);
        addAliases("e", "ed", "edit");
    }

    @Override
    public void onCommand(CommandSender sender, String alias, String[] args) {
        Player player = (Player) sender;
        if (player.isDead()) {
            player.sendMessage("§cYou cannot use the editor while dead.");
            return;
        }
        Editor target;
        if (args.length == 1) {
            target = SelectionManager.isOneditor(player) ? null : Editor.POSITION;
        } else {
            try {
                target = Editor.valueOf(args[1].toUpperCase(Locale.ENGLISH));
            } catch (Exception e) {
                sendLanguageString("wrong-type", null, sender);
                return;
            }
        }
        if (target != null && SelectionManager.isInOtherEditor(player)) {
            player.sendMessage("§cYou must exit your current editor before opening another!");
            return;
        }
        if (!SelectionManager.seteditor(player, target)) {
            return;
        }
        if (target == null)
            sendLanguageString("success-disabled", null, sender);
        else
            sendLanguageString("success-enabled", null, sender);
    }

    @Override
    public List<String> onComplete(CommandSender sender, String[] args) {
        return (args.length == 2) ? Util.complete(args[1], Editor.class) : Collections.emptyList();
    }
}
