package ever.green.displayentities.command.DisplayEntities;

import ever.green.displayentities.SoundUtil;
import ever.green.displayentities.Util;
import ever.green.displayentities.command.AbstractCommand;
import ever.green.displayentities.command.SubCmd;
import ever.green.displayentities.selection.CopyPasteOption;
import ever.green.displayentities.selection.EditHistoryManager;
import ever.green.displayentities.selection.Editor;
import ever.green.displayentities.selection.SelectionManager;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.Mirror;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class Flip extends SubCmd {

    public Flip(@NotNull AbstractCommand cmd) {
        super("flip", cmd, true, false);
        addAliases("mirror");
    }

    @Override
    public void onCommand(CommandSender sender, String alias, String[] args) {
        Player player = (Player) sender;
        if (args.length < 2) {
            player.sendMessage("§cUsage: /de flip <x|z> [selected|copied]");
            return;
        }

        String axisArg = args[1].toLowerCase(Locale.ENGLISH);
        boolean mirrorX;
        if (axisArg.equals("x")) {
            mirrorX = true;
        } else if (axisArg.equals("z")) {
            mirrorX = false;
        } else {
            player.sendMessage("§cAxis must be x or z! Usage: /de flip <x|z> [selected|copied]");
            return;
        }

        boolean flipCopied = args.length >= 3 && args[2].equalsIgnoreCase("copied");
        if (flipCopied) {
            CopyPasteOption opt = SelectionManager.getCopyPasteOption(player);
            if (!opt.hasCopiedEntities()) {
                player.sendMessage("§cYou have no copied display entities to mirror.");
                SoundUtil.playSoundNo(player);
                return;
            }
            if (mirrorX) opt.toggleFlipX();
            else opt.toggleFlipZ();
            SoundUtil.playSoundUIClick(player);
            Editor mode = SelectionManager.geteditor(player);
            if (mode != null) mode.setup(player);
            player.sendMessage("§8» §x§4§8§a§b§7§6Copied clipboard mirror: §f" + opt.getFlipLabel());
            return;
        }

        Set<Display> selections = SelectionManager.getSelections(player);
        if (selections == null || selections.isEmpty()) {
            sendLanguageString("none-selected", null, sender);
            return;
        }

        int count = mirrorDisplays(player, selections, mirrorX);
        if (count == 0) {
            player.sendMessage("§cYou cannot mirror display entities in an untrusted claim.");
            SoundUtil.playSoundNo(player);
            return;
        }

        SoundUtil.playSoundUIClick(player);
        Editor mode = SelectionManager.geteditor(player);
        if (mode != null) mode.setup(player);
        player.sendMessage("§8» §x§4§8§a§b§7§6Mirrored §f" + count + " §x§4§8§a§b§7§6selected "
                + (count == 1 ? "display" : "displays") + " across the §f" + (mirrorX ? "X" : "Z") + " §x§4§8§a§b§7§6axis.");
    }

    public static int mirrorDisplays(Player player, Collection<Display> selections, boolean mirrorX) {
        List<Display> valid = new ArrayList<>();
        for (Display d : selections) {
            if (d != null && SelectionManager.isWithinEditRange(player, d) && canEditHere(player, d.getLocation())) {
                valid.add(d);
            }
        }
        if (valid.isEmpty()) return 0;

        double sumX = 0, sumZ = 0;
        for (Display d : valid) {
            sumX += d.getLocation().getX();
            sumZ += d.getLocation().getZ();
        }
        double cx = sumX / valid.size();
        double cz = sumZ / valid.size();

        List<Display> allowed = new ArrayList<>();
        List<Location> targets = new ArrayList<>();
        for (Display d : valid) {
            Location loc = d.getLocation().clone();
            if (mirrorX) {
                loc.setX(2.0 * cx - loc.getX());
                loc.setYaw(-loc.getYaw());
            } else {
                loc.setZ(2.0 * cz - loc.getZ());
                loc.setYaw(180f - loc.getYaw());
            }
            if (!canEditHere(player, loc)) continue;
            allowed.add(d);
            targets.add(loc);
        }
        if (allowed.isEmpty()) return 0;

        EditHistoryManager.recordModify(player, "Mirror (" + (mirrorX ? "X" : "Z") + ")", allowed, () -> {
            for (int i = 0; i < allowed.size(); i++) {
                Display d = allowed.get(i);
                applyMirrorTransform(d, mirrorX);
                d.teleport(targets.get(i));
            }
        });
        return allowed.size();
    }

    public static void applyMirrorTransform(Display d, boolean mirrorX) {
        Transformation t = d.getTransformation();
        Vector3f trans = new Vector3f(t.getTranslation());
        Quaternionf lRot = new Quaternionf(t.getLeftRotation());
        Quaternionf rRot = new Quaternionf(t.getRightRotation());
        Vector3f scale = new Vector3f(t.getScale());

        if (mirrorX) {
            trans.x = -trans.x;
            lRot.set(lRot.x, -lRot.y, -lRot.z, lRot.w);
            rRot.set(rRot.x, -rRot.y, -rRot.z, rRot.w);
        } else {
            trans.z = -trans.z;
            lRot.set(-lRot.x, -lRot.y, lRot.z, lRot.w);
            rRot.set(-rRot.x, -rRot.y, rRot.z, rRot.w);
        }

        d.setTransformation(new Transformation(trans, lRot, scale, rRot));

        if (d instanceof BlockDisplay bd) {
            BlockData data = bd.getBlock();
            if (data != null) {
                data.mirror(mirrorX ? Mirror.FRONT_BACK : Mirror.LEFT_RIGHT);
                bd.setBlock(data);
            }
        }
    }

    private static boolean canEditHere(Player player, Location location) {
        if (Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return true;
        Claim claim = GriefPrevention.instance.dataStore.getClaimAt(location, false, null);
        if (claim == null) return true;
        return claim.allowBuild(player, location.getBlock().getType()) == null;
    }

    @Override
    public List<String> onComplete(CommandSender sender, String[] args) {
        if (args.length == 2) return Util.complete(args[1], "x", "z");
        if (args.length == 3) return Util.complete(args[2], "selected", "copied");
        return Collections.emptyList();
    }
}
