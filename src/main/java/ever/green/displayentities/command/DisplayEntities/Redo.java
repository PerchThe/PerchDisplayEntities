package ever.green.displayentities.command.DisplayEntities;

import ever.green.displayentities.SoundUtil;
import ever.green.displayentities.command.AbstractCommand;
import ever.green.displayentities.command.SubCmd;
import ever.green.displayentities.selection.EditHistoryManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;

public class Redo extends SubCmd {
    public Redo(@NotNull AbstractCommand cmd) {
        super("redo", cmd, true, false);
        addAliases("r");
    }

    @Override
    public String getPermission() {
        return "evergreendisplayentities.displayentities.editor";
    }

    @Override
    public void onCommand(CommandSender sender, String alias, String[] args) {
        Player player = (Player) sender;
        if (EditHistoryManager.getRedoCount(player) == 0) {
            player.sendMessage("§cNothing to redo.");
            SoundUtil.playSoundNo(player);
            return;
        }
        EditHistoryManager.redo(player);
    }

    @Override
    public List<String> onComplete(CommandSender sender, String[] args) {
        return Collections.emptyList();
    }
}
