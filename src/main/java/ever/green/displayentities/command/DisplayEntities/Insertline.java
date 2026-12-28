package ever.green.displayentities.command.DisplayEntities;

import ever.green.displayentities.SoundUtil;
import ever.green.displayentities.command.AbstractCommand;
import ever.green.displayentities.command.SubCmd;
import ever.green.displayentities.selection.SelectionManager;
import ever.green.displayentities.selection.TextDisplayHelper;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class Insertline extends SubCmd {
    public Insertline(@NotNull AbstractCommand cmd) {
        super("insertline", cmd, true, false);
        addAliases("il");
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
        if (!SelectionManager.canEditHere(player, sel.getLocation())) {
            player.sendMessage("§cYou need to be trusted to use this command here.");
            return;
        }
        if (args.length < 2) {
            player.sendMessage("§cUsage: /de insertline <line#> [text]");
            return;
        }
        int lineNum;
        try {
            lineNum = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            player.sendMessage("§cInvalid line number! Usage: /de insertline <line#> [text]");
            return;
        }

        List<String> lines = TextDisplayHelper.getLines(td);
        if (lines.size() >= 20) {
            player.sendMessage("§cMaximum 20 lines per Text Display.");
            SoundUtil.playSoundNo(player);
            return;
        }
        if (lineNum < 1 || lineNum > lines.size() + 1) {
            player.sendMessage("§cLine number out of range (1-" + (lines.size() + 1) + ").");
            return;
        }

        String newLine = args.length > 2
                ? String.join(" ", Arrays.asList(args).subList(2, args.length))
                : "";
        lines.add(lineNum - 1, newLine);

        TextDisplayHelper.setLines(player, td, lines, "Insert Line " + lineNum);
        SoundUtil.playSoundUIClick(player);
        TextDisplayHelper.sendInteractiveLines(player, td);
    }

    @Override
    public List<String> onComplete(CommandSender sender, String[] args) {
        if (args.length == 2 && sender instanceof Player p) {
            Display sel = SelectionManager.getSelection(p);
            if (sel instanceof TextDisplay td) {
                int count = TextDisplayHelper.getLines(td).size() + 1;
                List<String> nums = new ArrayList<>(count);
                for (int i = 1; i <= count; i++) {
                    String s = String.valueOf(i);
                    if (s.startsWith(args[1])) nums.add(s);
                }
                return nums;
            }
        }
        return Collections.emptyList();
    }
}
