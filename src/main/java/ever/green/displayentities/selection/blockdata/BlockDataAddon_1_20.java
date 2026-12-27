package ever.green.displayentities.selection.blockdata;

import org.bukkit.Material;
import org.bukkit.block.Orientation;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Brushable;
import org.bukkit.block.data.Hatchable;
import org.bukkit.block.data.Segmentable;
import org.bukkit.block.data.SideChaining;
import org.bukkit.block.data.type.Campfire;
import org.bukkit.block.data.type.CopperGolemStatue;
import org.bukkit.block.data.type.Crafter;
import org.bukkit.block.data.type.CreakingHeart;
import org.bukkit.block.data.type.DecoratedPot;
import org.bukkit.block.data.type.HangingMoss;
import org.bukkit.block.data.type.Lectern;
import org.bukkit.block.data.type.TrialSpawner;
import org.bukkit.block.data.type.TurtleEgg;
import org.bukkit.block.data.type.Vault;

import java.util.List;

class BlockDataAddon_1_20 {

    public static void add(List<BlockDataInteractor> values, BlockData data) {

        if (data instanceof Hatchable && !(data instanceof TurtleEgg)) {
            values.add(new NumericInteractor("hatch", Material.TURTLE_EGG,
                    (d) -> ((Hatchable) d).getHatch(),
                    (d, v) -> ((Hatchable) d).setHatch(v),
                    (d) -> ((Hatchable) d).getMaximumHatch()));
        }
        if (data instanceof Brushable) {
            values.add(new NumericInteractor("dusted", Material.BRUSH,
                    (d) -> ((Brushable) d).getDusted(),
                    (d, v) -> ((Brushable) d).setDusted(v),
                    (d) -> ((Brushable) d).getMaximumDusted()));
        }
        if (data instanceof Segmentable) {
            values.add(new NumericInteractor("floweramount", Material.PINK_PETALS,
                    (d) -> ((Segmentable) d).getSegmentAmount(),
                    (d, v) -> ((Segmentable) d).setSegmentAmount(v),
                    (d) -> ((Segmentable) d).getMinimumSegmentAmount(),
                    (d) -> ((Segmentable) d).getMaximumSegmentAmount()));
        }
        if (data instanceof CopperGolemStatue) {
            values.add(new EnumInteractor<>("coppergolempose", Material.COPPER_INGOT, CopperGolemStatue.Pose.class,
                    (d) -> ((CopperGolemStatue) d).getCopperGolemPose(),
                    (d, v) -> ((CopperGolemStatue) d).setCopperGolemPose(v)));
        }
        if (data instanceof SideChaining) {
            values.add(new EnumInteractor<>("sidechain", Material.OAK_PLANKS, SideChaining.ChainPart.class,
                    (d) -> ((SideChaining) d).getSideChain(),
                    (d, v) -> ((SideChaining) d).setSideChain(v)));
        }
        if (data instanceof CreakingHeart) {
            values.add(new EnumInteractor<>("creakingheartstate", Material.PALE_OAK_LOG, CreakingHeart.State.class,
                    (d) -> ((CreakingHeart) d).getCreakingHeartState(),
                    (d, v) -> ((CreakingHeart) d).setCreakingHeartState(v)));
        }
        if (data instanceof HangingMoss) {
            values.add(new BooleanInteractor("hangingmosstip", Material.PALE_HANGING_MOSS,
                    (d) -> ((HangingMoss) d).isTip(),
                    (d, v) -> ((HangingMoss) d).setTip(v)));
        }
        if (data instanceof TrialSpawner) {
            values.add(new EnumInteractor<>("trialspawnerstate", Material.TRIAL_SPAWNER, TrialSpawner.State.class,
                    (d) -> ((TrialSpawner) d).getTrialSpawnerState(),
                    (d, v) -> ((TrialSpawner) d).setTrialSpawnerState(v)));
            values.add(new BooleanInteractor("ominous", Material.OMINOUS_TRIAL_KEY,
                    (d) -> ((TrialSpawner) d).isOminous(),
                    (d, v) -> ((TrialSpawner) d).setOminous(v)));
        }
        if (data instanceof Vault) {
            values.add(new EnumInteractor<>("vaultstate", Material.VAULT, Vault.State.class,
                    (d) -> ((Vault) d).getVaultState(),
                    (d, v) -> ((Vault) d).setVaultState(v)));
            values.add(new BooleanInteractor("ominous", Material.OMINOUS_TRIAL_KEY,
                    (d) -> ((Vault) d).isOminous(),
                    (d, v) -> ((Vault) d).setOminous(v)));
        }
        if (data instanceof Crafter) {
            values.add(new EnumInteractor<>("crafterorientation", Material.CRAFTER, Orientation.class,
                    (d) -> ((Crafter) d).getOrientation(),
                    (d, v) -> ((Crafter) d).setOrientation(v)));
            values.add(new BooleanInteractor("crafting", Material.CRAFTER,
                    (d) -> ((Crafter) d).isCrafting(),
                    (d, v) -> ((Crafter) d).setCrafting(v)));
            values.add(new BooleanInteractor("triggered", Material.REDSTONE_TORCH,
                    (d) -> ((Crafter) d).isTriggered(),
                    (d, v) -> ((Crafter) d).setTriggered(v)));
        }
        if (data instanceof DecoratedPot) {
            values.add(new BooleanInteractor("cracked", Material.DECORATED_POT,
                    (d) -> ((DecoratedPot) d).isCracked(),
                    (d, v) -> ((DecoratedPot) d).setCracked(v)));
        }
        if (data instanceof Lectern) {
            values.add(new BooleanInteractor("hasbook", Material.BOOK,
                    (d) -> ((Lectern) d).hasBook(),
                    (d, v) -> ((Lectern) d).setHasBook(v)));
        }
        if (data instanceof Campfire) {
            values.add(new BooleanInteractor("signalfire", Material.HAY_BLOCK,
                    (d) -> ((Campfire) d).isSignalFire(),
                    (d, v) -> ((Campfire) d).setSignalFire(v)));
        }
    }
}
