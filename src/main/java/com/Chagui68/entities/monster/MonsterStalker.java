package com.Chagui68.entities.monster;

import com.Chagui68.MultiverseCreatures;
import com.Chagui68.entities.monster.MonsterRig.Place;
import com.Chagui68.utils.MscWorldPolicy;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Sends the Monster after players: every so often, a player in the dark may find it waiting
 * somewhere they are not looking. At most one visit per player, a cooldown after each, and a cap on
 * how many run at once. Everything is read from {@code entities.monster} when it is used, so a
 * config reload applies to the next visit.
 */
public final class MonsterStalker {

    /** Chance it picks a ceiling or a block over the floor, when the place offers both. */
    private static final double PLACE_OVER_FLOOR = 0.6;
    /** How close a player has to be to a spawn command's point to be the one it visits. */
    private static final double COMMAND_RANGE = 24;
    /** How far round the player {@code /msc troll} looks for a place for the position asked. */
    public static final int TROLL_RADIUS = 10;

    /** What {@code /msc troll} did: whether it came, and what to tell whoever sent it. */
    public record TrollResult(boolean spawned, String message) {
    }

    private final MultiverseCreatures plugin;
    private final MonsterRig rig;
    private final MonsterSpots spots;
    private final Random random = new Random();
    private final Map<UUID, MonsterHaunt> haunts = new HashMap<>();
    /** Players it is about to visit, and what they hear and see before it comes. */
    private final Map<UUID, MonsterOmen> omens = new HashMap<>();
    private final Map<UUID, Long> lastVisit = new HashMap<>();

    /**
     * The loop that moves every visit and, every few seconds, may start one. Held so
     * {@link #stopAll()} can end it.
     */
    private BukkitTask ticker;
    private long tick;

    public MonsterStalker(MultiverseCreatures plugin) {
        this.plugin = plugin;
        this.rig = MonsterRig.get();
        this.spots = new MonsterSpots(rig);
        if (!plugin.isEnabled("entities.monster")) return;
        startTicker();
    }

    private void startTicker() {
        if (ticker != null) ticker.cancel();
        ticker = new BukkitRunnable() {
            @Override
            public void run() {
                tickAll();
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void tickAll() {
        tick++;
        Iterator<Map.Entry<UUID, MonsterHaunt>> it = haunts.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, MonsterHaunt> entry = it.next();
            if (!entry.getValue().tick(Bukkit.getPlayer(entry.getKey()))) {
                lastVisit.put(entry.getKey(), System.currentTimeMillis());
                it.remove();
            }
        }
        Iterator<Map.Entry<UUID, MonsterOmen>> omen = omens.entrySet().iterator();
        while (omen.hasNext()) {
            Map.Entry<UUID, MonsterOmen> entry = omen.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            if (entry.getValue().tick(player)) continue;
            omen.remove();
            // Its time is up: now it comes. Where there is nowhere for it, the lights come back on.
            if (player == null || !player.isOnline() || !visit(player)) {
                entry.getValue().end();
                lastVisit.put(entry.getKey(), System.currentTimeMillis());
            } else {
                haunts.get(entry.getKey()).omen = entry.getValue();
            }
        }
        FileConfiguration config = plugin.getConfig();
        long every = Math.max(1, config.getLong("entities.monster.check-interval-seconds", 20)) * 20L;
        if (tick % every == 0) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (due(player, config)) forewarn(player, config);
            }
        }
    }

    /** Starts what comes before a visit, or the visit itself when {@code omen-seconds} is 0. */
    private void forewarn(Player player, FileConfiguration config) {
        int ticks = Math.max(0, config.getInt("entities.monster.omen-seconds", 30)) * 20;
        if (ticks == 0) {
            visit(player);
            return;
        }
        omens.put(player.getUniqueId(), new MonsterOmen(rig, player, ticks, random));
    }

    /** True when a player meets everything a visit asks for, the roll of the dice included. */
    private boolean due(Player player, FileConfiguration config) {
        if (!plugin.isEnabled("entities.monster")) return false;
        if (haunts.size() + omens.size() >= config.getInt("entities.monster.max-active", 5)) return false;
        if (haunts.containsKey(player.getUniqueId()) || omens.containsKey(player.getUniqueId())
                || player.getGameMode() == GameMode.SPECTATOR) return false;
        World world = player.getWorld();
        if (!MscWorldPolicy.isAllowed(plugin, world)) return false;
        if (com.Chagui68.utils.ProtectionGuard.blocksSpawn(plugin, player.getLocation())) return false;
        Long last = lastVisit.get(player.getUniqueId());
        long cooldown = config.getLong("entities.monster.cooldown-seconds", 900) * 1000L;
        if (last != null && System.currentTimeMillis() - last < cooldown) return false;
        if (player.getEyeLocation().getBlock().getLightLevel() > config.getInt("entities.monster.max-light-level", 7)) {
            return false;
        }
        if (config.getBoolean("entities.monster.night-only", false)
                && world.getEnvironment() == World.Environment.NORMAL) {
            long time = world.getTime();
            if (time < 13000 || time > 23000) return false;
        }
        return random.nextDouble() < config.getDouble("entities.monster.chance", 0.04);
    }

    /**
     * Starts a visit to the player now, wherever it fits and they are not looking.
     *
     * @return false when there is no such place round them
     */
    public boolean visit(Player player) {
        if (haunts.containsKey(player.getUniqueId())) return false;
        MonsterSpots.Spot spot = choose(spots.find(player, random));
        if (spot == null) return false;
        start(player, spot, null);
        return true;
    }

    /** Starts a visit from {@code spot}; {@code forced} is the behaviour to play once seen, or {@code null}. */
    private void start(Player player, MonsterSpots.Spot spot, MonsterScript.Behavior forced) {
        // A command does not wait for an omen still running: that one ends, its lights back on.
        MonsterOmen pending = omens.remove(player.getUniqueId());
        if (pending != null) pending.end();
        FileConfiguration config = plugin.getConfig();
        MonsterScript.Settings settings = new MonsterScript.Settings(
                config.getDouble("entities.monster.approach-speed", 0.35),
                config.getInt("entities.monster.scream-ticks", 20),
                config.getInt("entities.monster.lurk-seconds", 45) * 20,
                config.getDouble("entities.monster.view-angle", 30));
        MonsterHaunt.Feel feel = new MonsterHaunt.Feel(
                config.getBoolean("entities.monster.darkness-while-coming", true),
                Math.max(0, config.getInt("entities.monster.trace-seconds", 12)) * 20,
                config.getString("entities.monster.sounds.scream", "").trim(),
                config.getString("entities.monster.sounds.breath", "").trim());
        haunts.put(player.getUniqueId(), new MonsterHaunt(rig, spots, player, spot, settings, feel, random, forced));
        if (ticker == null) startTicker();
    }

    /**
     * {@code /msc troll}: sends it to {@code target} in the position named (a pose's id, or
     * {@code random}), somewhere within {@link #TROLL_RADIUS} blocks, to play {@code animation} once
     * seen (a behaviour's id), or what suits the place when it is {@code null}. A place out of their
     * view that it can get to them from is taken first; one in plain sight only when there is no other,
     * and the answer says so. When there is no place at all, the answer says why.
     */
    public TrollResult troll(Player target, String position, String animation) {
        if (!plugin.isEnabled("entities.monster")) {
            return new TrollResult(false, "the Monster is turned off (entities.monster.enabled in config.yml)");
        }
        if (!MscWorldPolicy.isAllowed(plugin, target.getWorld())) {
            return new TrollResult(false, "MultiverseCreatures does not run in " + target.getWorld().getName());
        }
        if (haunts.containsKey(target.getUniqueId())) {
            return new TrollResult(false, target.getName() + " already has it after them");
        }
        MonsterScript.Behavior behavior = null;
        if (animation != null && !animation.equalsIgnoreCase("random")) {
            for (MonsterScript.Behavior b : MonsterScript.Behavior.values()) {
                if (b.id().equalsIgnoreCase(animation)) behavior = b;
            }
            if (behavior == null) {
                return new TrollResult(false, "there is no animation called \"" + animation + "\" (it can be "
                        + String.join(", ", animations()) + ")");
            }
        }
        MonsterSpots.Search search;
        if (position.equalsIgnoreCase("random")) {
            search = anywhere(target, behavior);
        } else {
            MonsterRig.Pose pose = rig.byId(position);
            if (pose == null) {
                return new TrollResult(false, "there is no position called \"" + position + "\"");
            }
            search = spots.search(target, pose, TROLL_RADIUS, false, false, behavior);
        }
        MonsterSpots.Spot spot = search.spot();
        if (spot == null) return new TrollResult(false, search.reason());
        start(target, spot, behavior);
        double away = spot.anchor().distance(target.getLocation().toVector());
        String note = spot.reachable() ? ""
                : behavior != null && behavior != MonsterScript.Behavior.BLINK
                ? " (the " + behavior.id() + " animation cannot be played from there, so it will blink instead)"
                : " (it has no way to get to them from there, so it will blink)";
        return new TrollResult(true, String.format(java.util.Locale.ROOT, "it waits for %s %s, %.1f blocks away, %s%s",
                target.getName(), spot.pose().id(), away, spot.hidden()
                        ? "out of their sight"
                        : "in plain sight (there was nowhere hidden), so they will see it at once", note));
    }

    /** The animations {@code /msc troll} takes, for its help and tab completion. */
    public List<String> animations() {
        List<String> ids = new ArrayList<>();
        ids.add("random");
        for (MonsterScript.Behavior b : MonsterScript.Behavior.values()) ids.add(b.id());
        return ids;
    }

    /**
     * Any position that fits round the player: hidden and able to reach them first, then hidden, then
     * in plain sight. A dozen poses at most are tried, so the command answers at once.
     */
    private MonsterSpots.Search anywhere(Player target, MonsterScript.Behavior behavior) {
        List<MonsterRig.Pose> poses = new ArrayList<>();
        for (MonsterRig.Pose pose : rig.poses().values()) {
            if (pose.place() != Place.ACTION) poses.add(pose);
        }
        java.util.Collections.shuffle(poses, random);
        MonsterSpots.Spot hidden = null, inSight = null;
        for (MonsterRig.Pose pose : poses.subList(0, Math.min(12, poses.size()))) {
            MonsterSpots.Search search = spots.search(target, pose, TROLL_RADIUS, false, false, behavior);
            MonsterSpots.Spot spot = search.spot();
            if (spot == null) continue;
            if (spot.hidden() && spot.reachable()) return search;
            if (spot.hidden() && hidden == null) hidden = spot;
            if (!spot.hidden() && inSight == null) inSight = spot;
        }
        MonsterSpots.Spot best = hidden != null ? hidden : inSight;
        return best != null ? new MonsterSpots.Search(best, null)
                : new MonsterSpots.Search(null, "no position fits anywhere within " + TROLL_RADIUS + " blocks of the player");
    }

    /** The positions {@code /msc troll} takes, for its help and tab completion. */
    public List<String> positions() {
        List<String> ids = new ArrayList<>();
        ids.add("random");
        for (MonsterRig.Pose pose : rig.poses().values()) {
            if (pose.place() != Place.ACTION) ids.add(pose.id());
        }
        return ids;
    }

    /**
     * {@code /msc spawn monster}: a visit to the player nearest the point, now, whatever the chance,
     * the light or the cooldown say.
     */
    public boolean trySpawn(Location location) {
        if (!plugin.isEnabled("entities.monster") || location.getWorld() == null) return false;
        Player nearest = null;
        double best = COMMAND_RANGE * COMMAND_RANGE;
        for (Player player : location.getWorld().getPlayers()) {
            double d = player.getLocation().distanceSquared(location);
            if (d <= best) {
                best = d;
                nearest = player;
            }
        }
        return nearest != null && visit(nearest);
    }

    /**
     * One of the spots: a flying player gets one in the air; otherwise a ceiling or a chest is
     * preferred where there is one, since those are the places a player least expects.
     */
    private MonsterSpots.Spot choose(List<MonsterSpots.Spot> found) {
        List<MonsterSpots.Spot> air = new ArrayList<>(), floor = new ArrayList<>(), places = new ArrayList<>();
        for (MonsterSpots.Spot spot : found) {
            Place place = spot.pose().place();
            (place == Place.AIR ? air : place == Place.GROUND ? floor : places).add(spot);
        }
        if (!air.isEmpty()) return pick(air);
        if (!places.isEmpty() && (floor.isEmpty() || random.nextDouble() < PLACE_OVER_FLOOR)) return pick(places);
        return floor.isEmpty() ? null : pick(floor);
    }

    private MonsterSpots.Spot pick(List<MonsterSpots.Spot> spots) {
        return spots.get(random.nextInt(spots.size()));
    }

    /** Ends every visit and the loop; the bodies go with them. */
    public void stopAll() {
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }
        for (MonsterHaunt haunt : haunts.values()) {
            haunt.end();
        }
        haunts.clear();
        for (MonsterOmen omen : omens.values()) {
            omen.end();
        }
        omens.clear();
    }
}
