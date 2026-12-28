package ever.green.displayentities.command.DisplayEntities;

import ever.green.displayentities.DisplayEntities;
import ever.green.displayentities.SoundUtil;
import ever.green.displayentities.command.AbstractCommand;
import ever.green.displayentities.command.SubCmd;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class Highlight extends SubCmd {

    private static final int DEFAULT_RADIUS = 15;
    private static final int MAX_RADIUS = 25;
    private static final long COOLDOWN_MS = 5_000L;
    private static final Map<UUID, Display> activeHighlighted = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> highlightRefCounts = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> lastHighlightTime = new ConcurrentHashMap<>();
    private static final Map<UUID, BukkitRunnable> activePlayerTasks = new ConcurrentHashMap<>();

    public Highlight(@NotNull AbstractCommand cmd) {
        super("highlight", cmd, true, false);
        addAliases("hl");
    }

    public static void cleanupAll() {
        for (BukkitRunnable task : activePlayerTasks.values()) {
            try {
                task.cancel();
            } catch (Throwable ignored) {}
        }
        activePlayerTasks.clear();
        for (Display d : activeHighlighted.values()) {
            if (d != null && d.isValid()) {
                d.setGlowing(false);
            }
        }
        activeHighlighted.clear();
        highlightRefCounts.clear();
        lastHighlightTime.clear();
    }

    @Override
    public void onCommand(CommandSender sender, String alias, String[] args) {
        Player player = (Player) sender;
        long now = System.currentTimeMillis();
        Long last = lastHighlightTime.get(player.getUniqueId());
        if (last != null && (now - last) < COOLDOWN_MS) {
            long waitSec = Math.max(1L, (COOLDOWN_MS - (now - last) + 999L) / 1000L);
            player.sendMessage("§cPlease wait " + waitSec + "s before highlighting again.");
            SoundUtil.playSoundNo(player);
            return;
        }

        int radius = DEFAULT_RADIUS;
        if (args.length > 1) {
            try {
                radius = Integer.parseInt(args[1]);
                if (radius < 1 || radius > MAX_RADIUS) {
                    player.sendMessage("§cRadius must be between 1 and " + MAX_RADIUS + " blocks.");
                    return;
                }
            } catch (NumberFormatException e) {
                player.sendMessage("§cInvalid radius! Enter a number between 1 and " + MAX_RADIUS + ".");
                return;
            }
        }

        List<Display> editable = new ArrayList<>();
        List<Display> toggledOn = new ArrayList<>();

        for (Entity en : player.getNearbyEntities(radius, radius, radius)) {
            if (!(en instanceof Display d)) continue;
            if (d.getScoreboardTags().contains("gp_vis")) continue;
            if (!canEditHere(player, d.getLocation())) continue;
            editable.add(d);
            UUID did = d.getUniqueId();
            if (!d.isGlowing() || activeHighlighted.containsKey(did)) {
                d.setGlowing(true);
                toggledOn.add(d);
                activeHighlighted.put(did, d);
                highlightRefCounts.merge(did, 1, Integer::sum);
            }
        }

        if (editable.isEmpty()) {
            player.sendMessage("§cNo editable display entities found within " + radius + " blocks.");
            SoundUtil.playSoundNo(player);
            return;
        }

        lastHighlightTime.put(player.getUniqueId(), now);

        BukkitRunnable prev = activePlayerTasks.remove(player.getUniqueId());
        if (prev != null) {
            try {
                prev.cancel();
            } catch (Throwable ignored) {}
        }

        SoundUtil.playSoundUIClick(player);
        player.sendMessage("§8» §x§4§8§a§b§7§6Highlighting §f" + editable.size() + " §x§4§8§a§b§7§6display "
                + (editable.size() == 1 ? "entity" : "entities") + " within §f" + radius + "§x§4§8§a§b§7§6 blocks for 5 seconds.");

        BukkitRunnable task = new BukkitRunnable() {
            int pulses = 0;

            @Override
            public void run() {
                if (pulses >= 10 || !player.isOnline()) {
                    activePlayerTasks.remove(player.getUniqueId(), this);
                    for (Display d : toggledOn) {
                        UUID did = d.getUniqueId();
                        Integer remaining = highlightRefCounts.compute(did, (k, v) -> (v == null || v <= 1) ? null : v - 1);
                        if (remaining == null) {
                            activeHighlighted.remove(did);
                            if (d.isValid()) {
                                d.setGlowing(false);
                            }
                        }
                    }
                    cancel();
                    return;
                }
                for (Display d : editable) {
                    if (d.isValid() && d.getWorld().equals(player.getWorld())) {
                        player.spawnParticle(Particle.END_ROD, d.getLocation(), 1, 0, 0, 0, 0);
                    }
                }
                pulses++;
            }
        };
        activePlayerTasks.put(player.getUniqueId(), task);
        task.runTaskTimer(DisplayEntities.get(), 0L, 10L);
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
            return List.of("10", "15", "20", "25");
        }
        return Collections.emptyList();
    }
}
