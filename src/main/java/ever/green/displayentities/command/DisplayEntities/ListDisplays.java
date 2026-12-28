package ever.green.displayentities.command.DisplayEntities;

import ever.green.displayentities.SoundUtil;
import ever.green.displayentities.Util;
import ever.green.displayentities.command.AbstractCommand;
import ever.green.displayentities.command.SubCmd;
import ever.green.displayentities.gui.SelectMobGui;
import ever.green.displayentities.selection.SelectionManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

public class ListDisplays extends SubCmd {
    public ListDisplays(@NotNull AbstractCommand cmd) {
        super("list", cmd, true, false);
        addAliases("ls", "pick", "gui");
    }

    @Override
    public String getPermission() {
        return "evergreendisplayentities.displayentities.select";
    }

    @Override
    public void onCommand(CommandSender sender, String alias, String[] args) {
        Player player = (Player) sender;
        if (player.isDead()) {
            player.sendMessage("§cYou cannot use /de while dead.");
            return;
        }
        if (SelectionManager.isInOtherEditor(player)) {
            player.sendMessage("§cYou must exit your current editor before using /de!");
            return;
        }

        double radius = 10.0;
        if (args.length > 1) {
            try {
                radius = Double.parseDouble(args[1]);
                if (radius <= 0) {
                    player.sendMessage("§cRadius must be greater than 0.");
                    return;
                }
                if (radius > 20) {
                    radius = 20;
                }
            } catch (NumberFormatException e) {
                player.sendMessage("§cInvalid radius! Usage: /de list [radius 1-20]");
                return;
            }
        }

        openPicker(player, radius);
    }

    public static void openPicker(Player player, double radius) {
        BoundingBox box = new BoundingBox().shift(player.getLocation()).expand(radius);
        Collection<Entity> list = player.getWorld().getNearbyEntities(box,
                en -> en instanceof Display && !en.getScoreboardTags().contains("gp_vis"));
        if (list.isEmpty()) {
            player.sendMessage("§cNo Display Entities found within " + (int) Math.round(radius) + " blocks.");
            SoundUtil.playSoundNo(player);
            return;
        }
        player.openInventory(new SelectMobGui(player, list, false).getInventory());
    }

    @Override
    public List<String> onComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            return Util.complete(args[1], "5", "10", "15", "20");
        }
        return Collections.emptyList();
    }
}
