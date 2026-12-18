package com.Chagui68.entities.handler;

import com.Chagui68.utils.MscEntityUtils;
import com.Chagui68.utils.MscLog;
import com.Chagui68.utils.MscText;
import com.Chagui68.utils.MscWorldPolicy;
import com.Chagui68.MultiverseCreatures;
import com.Chagui68.entities.EliteMobs;
import com.Chagui68.items.misc.IceCrown;
import com.Chagui68.items.misc.MantisClaws;
import com.Chagui68.items.components.StarCore;
import com.Chagui68.items.components.BeastAntler;
import com.Chagui68.items.components.EdelwoodOil;
import com.Chagui68.items.misc.WirtsLantern;
import io.papermc.paper.world.MoonPhase;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Evoker;
import org.bukkit.entity.Pillager;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.entity.Witch;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.logging.Level;

import static com.Chagui68.items.weapons.melee.Excalibur.EXCALIBUR_SWORD;
import static com.Chagui68.items.food.ScoobyCookie.SCOOBY_COOKIE;

import static net.kyori.adventure.text.format.NamedTextColor.*;

public class MobHandler implements Listener {

    private static final double SHAGGY_CHANCE = 0.3;

    private final Random random = new Random();
    private final MultiverseCreatures plugin;
    private final Map<EntityType, Long> lastSpawnFailureLog = new EnumMap<>(EntityType.class);

    private double spawnRateMultiplier;
    private double mahoragaChance;
    private double obsidianGuardChance;
    private double headSlimeChance;
    private double creeperJrChance;
    private double shadowRogueChance;
    private double arrowSkeletonChance;
    private double boneShieldChance;
    private double flameElementalChance;
    private double frostGolemBuildChance;
    private double voidCrawlerChance;
    private double stormCallerChance;
    private double venomWitchChance;
    private double soulReaperChance;
    private double chaosMageChance;
    private double enderKnightChance;
    private double discTraderChance;
    private double warlordChance;
    private double warlordRaidChance;
    private double garouChance;
    private double zombieHorseTrapChance;
    private double stormCallerRaidChance;
    private double venomWitchRaidChance;
    private double chaosMageRaidChance;
    private boolean debug;
    /** Whether the last roll that came up was an elite's ({@link #rolls}). */
    private boolean elite;
    /**
     * Opt-in cleanup of MSC creatures in worlds outside the allowlist.
     *
     * Off by default: it deletes live entities, and it used to run silently every five seconds.
     * An operator who narrows the allowlist on purpose can turn it on knowingly.
     */
    private boolean purgeOutsideAllowlist;

    /** Maximum living MSC creatures per world. 0 or negative disables the cap. */
    private int maxAlivePerWorld;
    /** Recount cache interval in milliseconds. */
    private static final long RECUENTO_MS = 5000L;
    /** Backoff delay following an unstable world entity iterator to avoid flooding logs. */
    private static final long REINTENTO_RECUENTO_TRAS_FALLO_MS = 60000L;
    private final Map<String, long[]> recuento = new HashMap<>();
    /** Timestamp threshold before retrying world enumeration after failure. */
    private final Map<String, Long> proximoReintentoRecuento = new HashMap<>();

    public MobHandler(MultiverseCreatures plugin) {
        this.plugin = plugin;
        reloadConfig();
    }

    public void reloadConfig() {
        var config = plugin.getConfig();
        spawnRateMultiplier = config.getDouble("general.spawn-rate-multiplier", 0.5);
        maxAlivePerWorld = config.getInt("general.max-alive-per-world", 500);
        mahoragaChance = config.getDouble("entities.mahoraga.spawn-chance", 0.002) * spawnRateMultiplier;
        garouChance = config.getDouble("entities.garou.spawn-chance", 0.0015) * spawnRateMultiplier;
        obsidianGuardChance = config.getDouble("entities.obsidian-guard.spawn-chance", 0.02) * spawnRateMultiplier;
        headSlimeChance = config.getDouble("entities.head-slime.spawn-chance", 0.1) * spawnRateMultiplier;
        creeperJrChance = config.getDouble("entities.creeper-jr.spawn-chance", 0.15) * spawnRateMultiplier;
        shadowRogueChance = config.getDouble("entities.shadow-rogue.spawn-chance", 0.05) * spawnRateMultiplier;
        arrowSkeletonChance = config.getDouble("entities.arrow-skeleton.spawn-chance", 0.04) * spawnRateMultiplier;
        boneShieldChance = config.getDouble("entities.bone-shield.spawn-chance", 0.06) * spawnRateMultiplier;
        flameElementalChance = config.getDouble("entities.flame-elemental.spawn-chance", 0.1) * spawnRateMultiplier;
        frostGolemBuildChance = config.getDouble("entities.frost-golem.build-spawn-chance", 0.2) * spawnRateMultiplier;
        voidCrawlerChance = config.getDouble("entities.void-crawler.spawn-chance", 0.07) * spawnRateMultiplier;
        stormCallerChance = config.getDouble("entities.storm-caller.spawn-chance", 0.04) * spawnRateMultiplier;
        venomWitchChance = config.getDouble("entities.venom-witch.spawn-chance", 0.05) * spawnRateMultiplier;
        soulReaperChance = config.getDouble("entities.soul-reaper.spawn-chance", 0.05) * spawnRateMultiplier;
        chaosMageChance = config.getDouble("entities.chaos-mage.spawn-chance", 0.4) * spawnRateMultiplier;
        enderKnightChance = config.getDouble("entities.ender-knight.spawn-chance", 0.04) * spawnRateMultiplier;
        discTraderChance = config.getDouble("entities.disc-trader.spawn-chance", 0.05) * spawnRateMultiplier;
        warlordChance = config.getDouble("entities.warlord.spawn-chance", 0.1) * spawnRateMultiplier;
        warlordRaidChance = config.getDouble("entities.warlord.raid-spawn-chance", 0.5) * spawnRateMultiplier;
        stormCallerRaidChance = config.getDouble("entities.storm-caller.raid-spawn-chance", 0.5) * spawnRateMultiplier;
        venomWitchRaidChance = config.getDouble("entities.venom-witch.raid-spawn-chance", 0.5) * spawnRateMultiplier;
        chaosMageRaidChance = config.getDouble("entities.chaos-mage.raid-spawn-chance", 0.5) * spawnRateMultiplier;
        zombieHorseTrapChance = config.getDouble("entities.zombie-horse-trap.spawn-chance", 0.001);
        debug = config.getBoolean("general.debug", false);
        purgeOutsideAllowlist = config.getBoolean("general.purge-disallowed-creatures", false);
        if (debug) {
            plugin.getLogger().info("[MobHandler] spawnRateMultiplier=" + spawnRateMultiplier
                    + " warlordRaidChance=" + warlordRaidChance
                    + " stormCallerRaidChance=" + stormCallerRaidChance
                    + " venomWitchRaidChance=" + venomWitchRaidChance
                    + " chaosMageRaidChance=" + chaosMageRaidChance);
        }
    }

    /**
     * Rolls for an entity that spawns with {@code chance}, and beside it for its elite, which spawns
     * with a share of that chance: true when either came up, {@link #spawn} then knowing which.
     */
    private boolean rolls(double chance) {
        int band = EliteMobs.band(random.nextDouble(), chance, plugin.getEliteMobs().share());
        elite = band == 2;
        return band > 0;
    }

    /** Spawns the entity the last roll brought, as an elite when the roll was the elite's. */
    private void spawn(Runnable spawner) {
        if (elite) plugin.getEliteMobs().spawn(spawner);
        else spawner.run();
    }

    @EventHandler
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!MscWorldPolicy.isAllowed(plugin, event.getLocation().getWorld())) return;
        if (com.Chagui68.utils.ProtectionGuard.blocksSpawn(plugin, event.getLocation())) return;

        // Bloquear terminantemente generadores de mobs (spawners y trial spawners)
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER
                || event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG
                || event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.TRIAL_SPAWNER
                || event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.BREEDING) {
            return;
        }

        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL
                && event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.REINFORCEMENTS
                && event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.VILLAGE_INVASION
                && event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.PATROL
                && event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.BUILD_IRONGOLEM) {
            return;
        }

        Location loc = event.getLocation();

        // If the world has already reached its MSC mob cap, cancel conversion
        // and allow the vanilla mob to spawn normally.
        if (alTope(loc.getWorld())) return;

        EntityType type = event.getEntityType();

        try {
            switch (type) {
                case ZOMBIE -> handleZombieSpawn(event, loc);
                case SLIME -> handleSlimeSpawn(event, loc);
                case CREEPER -> handleCreeperSpawn(event, loc);
                case WANDERING_TRADER -> handleTraderSpawn(event);
                case SKELETON -> handleSkeletonSpawn(event, loc);
                case BLAZE -> handleBlazeSpawn(event, loc);
                case IRON_GOLEM -> handleGolemSpawn(event, loc);
                case SPIDER -> handleSpiderSpawn(event, loc);
                case WITCH -> handleWitchSpawn(event, loc);
                case WITHER_SKELETON -> handleWitherSkeletonSpawn(event, loc);
                case EVOKER -> handleEvokerSpawn(event, loc);
                case PILLAGER -> handlePillagerSpawn(event, loc);
                case ENDERMAN -> handleEndermanSpawn(event, loc);
                case VILLAGER -> handleVillagerSpawn(event, loc);
            }
        } catch (RuntimeException exception) {
            logSpawnFailure(type, event, exception);
        }
    }

    /**
     * Keeps a broken optional conversion from failing Minecraft's spawn event and
     * flooding production logs. One complete diagnostic is retained per mob type
     * and minute so the actual conversion can be repaired without hiding it.
     */
    private void logSpawnFailure(EntityType type, CreatureSpawnEvent event, RuntimeException exception) {
        long now = System.currentTimeMillis();
        long lastLog = lastSpawnFailureLog.getOrDefault(type, 0L);
        if (now - lastLog < 60_000L) {
            return;
        }

        lastSpawnFailureLog.put(type, now);
        plugin.getLogger().log(
                Level.SEVERE,
                "Failed optional conversion for " + type + " (reason=" + event.getSpawnReason()
                        + ", world=" + event.getLocation().getWorld().getName()
                        + ", x=" + event.getLocation().getBlockX()
                        + ", y=" + event.getLocation().getBlockY()
                        + ", z=" + event.getLocation().getBlockZ() + ")",
                exception
        );
    }

    /**
     * Checks whether a world has reached the maximum allowed MSC creatures.
     *
     * Cached periodically to avoid expensive entity iteration on every CreatureSpawnEvent.
     */
    private boolean alTope(World world) {
        if (world == null || maxAlivePerWorld <= 0) return false;
        long[] cache = recuento.get(world.getName());
        // If cache is not yet available, allow spawn to avoid deadlocking mob generation
        if (cache == null) return false;
        if (cache[0] < maxAlivePerWorld) {
            cache[0]++; // account for the entity about to spawn
            return false;
        }
        return true;
    }

    /**
     * Recounts active MSC creatures in each world. Invoked by a periodic task.
     *
     * <p>Do not call synchronously within {@code CreatureSpawnEvent} to prevent fastutil
     * entity collection concurrent modification / null-wrapped iterator crashes.
     */
    public void refrescarRecuento() {
        long ahora = System.currentTimeMillis();
        for (World world : Bukkit.getWorlds()) {
            try {
                if (!MscWorldPolicy.isAllowed(plugin, world)) {
                    if (purgeOutsideAllowlist) {
                        purgeDisallowedCreatures(world);
                    }
                    recuento.remove(world.getName());
                    continue;
                }
                if (maxAlivePerWorld <= 0) continue;
                if (!puedeRecontar(proximoReintentoRecuento, world.getName(), ahora)) continue;
                recuento.put(world.getName(),
                        new long[]{MscEntityUtils.countAlive(world), ahora});
                proximoReintentoRecuento.remove(world.getName());
            } catch (RuntimeException e) {
                // Un iterador nativo puede ser inestable mientras otro plugin modifica
                // entidades. Conservar la cache evita abrir el tope y el enfriamiento
                // impide repetir esa iteracion riesgosa cada cinco segundos.
                proximoReintentoRecuento.put(world.getName(), ahora + REINTENTO_RECUENTO_TRAS_FALLO_MS);
                plugin.getLogger().warning("[MSC] could not count entities in "
                        + world.getName() + ": " + e.getClass().getSimpleName()
                        + "; retrying in 60 s");
            }
        }
    }

    /** Devuelve si el mundo supero el enfriamiento posterior a un fallo de iteracion. */
    static boolean puedeRecontar(Map<String, Long> proximoReintento, String worldName, long ahora) {
        Long proximoIntento = proximoReintento.get(worldName);
        return proximoIntento == null || ahora >= proximoIntento;
    }

    /** Removes only living MSC-tagged creatures from worlds outside the allowlist. */
    private void purgeDisallowedCreatures(World world) {
        if (world == null) return;
        int removed = 0;
        try {
            for (org.bukkit.entity.LivingEntity entity : world.getLivingEntities()) {
                if (entity == null || entity instanceof org.bukkit.entity.Player) continue;
                try {
                    java.util.Set<String> tags = entity.getScoreboardTags();
                    if (tags == null) continue;
                    boolean belongsToMsc = false;
                    for (String tag : tags) {
                        if (tag != null && tag.startsWith("MSC_")) {
                            belongsToMsc = true;
                            break;
                        }
                    }
                    if (belongsToMsc) {
                        entity.remove();
                        removed++;
                    }
                } catch (Exception e) {
                    MscLog.debug("skipped an entity whose scoreboard tags could not be read", e);
                }
            }
        } catch (Exception e) {
            MscLog.warn("could not finish purging MSC creatures from " + world.getName(), e);
        }
        if (removed > 0) {
            plugin.getLogger().warning("[WorldPolicy] Removed " + removed
                    + " MSC creatures from disallowed world " + world.getName());
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRaidSpawn(CreatureSpawnEvent event) {
        if (!MscWorldPolicy.isAllowed(plugin, event.getLocation().getWorld())) return;
        if (com.Chagui68.utils.ProtectionGuard.blocksSpawn(plugin, event.getLocation())) return;

        if (debug) {
            EntityType type = event.getEntityType();
            if (type == EntityType.WITCH || type == EntityType.EVOKER || type == EntityType.PILLAGER
                    || type == EntityType.RAVAGER || type == EntityType.VINDICATOR) {
                plugin.getLogger().info("[MobHandler] Raid-tracked spawn: " + type
                        + " reason=" + event.getSpawnReason() + " at " + event.getLocation());
            }
        }
        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.RAID) return;
        switch (event.getEntityType()) {
            case WITCH -> handleRaidWitchSpawn(event);
            case EVOKER -> handleRaidEvokerSpawn(event);
            case PILLAGER -> handleRaidPillagerSpawn(event);
        }
    }

    private void handleRaidWitchSpawn(CreatureSpawnEvent event) {
        if (random.nextDouble() < stormCallerRaidChance) {
            if (debug) plugin.getLogger().info("[MobHandler] Converting witch to Storm Caller at " + event.getLocation());
            if (!plugin.isEnabled("entities.storm-caller")) return;
            Witch witch = (Witch) event.getEntity();
            scheduleRaidConversion(() -> plugin.getStormCaller().convertExisting(witch));
            return;
        }
        if (random.nextDouble() < venomWitchRaidChance) {
            if (debug) plugin.getLogger().info("[MobHandler] Converting witch to Venom Witch at " + event.getLocation());
            if (!plugin.isEnabled("entities.venom-witch")) return;
            Witch witch = (Witch) event.getEntity();
            scheduleRaidConversion(() -> plugin.getVenomWitch().convertExisting(witch));
        }
    }

    private void handleRaidEvokerSpawn(CreatureSpawnEvent event) {
        if (random.nextDouble() < chaosMageRaidChance) {
            if (debug) plugin.getLogger().info("[MobHandler] Converting evoker to Chaos Mage at " + event.getLocation());
            if (!plugin.isEnabled("entities.chaos-mage")) return;
            Evoker evoker = (Evoker) event.getEntity();
            scheduleRaidConversion(() -> plugin.getChaosMage().convertExisting(evoker));
        }
    }

    private void handleRaidPillagerSpawn(CreatureSpawnEvent event) {
        if (random.nextDouble() < warlordRaidChance) {
            if (debug) plugin.getLogger().info("[MobHandler] Converting pillager to Warlord at " + event.getLocation());
            if (!plugin.isEnabled("entities.warlord")) return;
            Pillager pillager = (Pillager) event.getEntity();
            scheduleRaidConversion(() -> plugin.getWarlord().convertExisting(pillager));
        }
    }

    private void scheduleRaidConversion(Runnable conversion) {
        Bukkit.getScheduler().runTask(plugin, conversion);
    }

    private void handleZombieSpawn(CreatureSpawnEvent event, Location loc) {
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER) return;
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG) return;

        World world = loc.getWorld();
        if (world == null) return;

        if (world.getMoonPhase() == MoonPhase.FULL_MOON && random.nextDouble() < zombieHorseTrapChance) {
            if (!plugin.isEnabled("entities.zombie-horse-trap")) return;
            event.setCancelled(true);
            plugin.getZombieHorseTrap().trySpawn(loc);
            return;
        }

        if (random.nextDouble() < mahoragaChance) {
            if (!plugin.isEnabled("entities.mahoraga")) return;
            boolean hasMahoraga = !world.getNearbyEntities(loc, 64, 32, 64, e -> e.getScoreboardTags().contains("MSC_Mahoraga")).isEmpty();
            if (hasMahoraga) return;
            event.setCancelled(true);
            plugin.getMahoraga().trySpawn(loc);
            return;
        }
        if (rolls(obsidianGuardChance)) {
            if (!plugin.isEnabled("entities.obsidian-guard")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getObsidianGuard().trySpawn(loc));
        }
    }

    private void handleSlimeSpawn(CreatureSpawnEvent event, Location loc) {
        if (event.getEntity().getScoreboardTags().contains("MSC_HeadSlime")) return;

        if (rolls(headSlimeChance)) {
            if (!plugin.isEnabled("entities.head-slime")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getHeadSlime().trySpawn(loc));
        }
    }

    private void handleCreeperSpawn(CreatureSpawnEvent event, Location loc) {
        if (event.getEntity().getScoreboardTags().contains("MSC_CreeperJr")) return;

        if (rolls(creeperJrChance)) {
            if (!plugin.isEnabled("entities.creeper-jr")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getCreeperJr().trySpawn(loc));
        }
    }

    private void handleSkeletonSpawn(CreatureSpawnEvent event, Location loc) {
        if (rolls(arrowSkeletonChance)) {
            if (plugin.isEnabled("entities.arrow-skeleton") && plugin.getArrowSkeleton() != null) {
                event.setCancelled(true);
                spawn(() -> plugin.getArrowSkeleton().trySpawn(loc));
                return;
            }
        }
        if (rolls(shadowRogueChance)) {
            if (!plugin.isEnabled("entities.shadow-rogue")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getShadowRogue().trySpawn(loc));
            return;
        }
        if (rolls(boneShieldChance)) {
            if (!plugin.isEnabled("entities.bone-shield")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getBoneShield().trySpawn(loc));
        }
    }

    private void handleBlazeSpawn(CreatureSpawnEvent event, Location loc) {
        if (rolls(flameElementalChance)) {
            if (!plugin.isEnabled("entities.flame-elemental")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getFlameElemental().trySpawn(loc));
        }
    }

    private void handleGolemSpawn(CreatureSpawnEvent event, Location loc) {
        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.BUILD_IRONGOLEM) return;
        if (rolls(frostGolemBuildChance)) {
            if (!plugin.isEnabled("entities.frost-golem")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getFrostGolem().trySpawn(loc));
        }
    }

    private void handleSpiderSpawn(CreatureSpawnEvent event, Location loc) {
        if (rolls(voidCrawlerChance)) {
            if (!plugin.isEnabled("entities.void-crawler")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getVoidCrawler().trySpawn(loc));
        }
    }

    private void handleWitchSpawn(CreatureSpawnEvent event, Location loc) {
        if (rolls(stormCallerChance)) {
            if (!plugin.isEnabled("entities.storm-caller")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getStormCaller().trySpawn(loc));
            return;
        }
        if (rolls(venomWitchChance)) {
            if (!plugin.isEnabled("entities.venom-witch")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getVenomWitch().trySpawn(loc));
        }
    }

    private void handleWitherSkeletonSpawn(CreatureSpawnEvent event, Location loc) {
        if (random.nextDouble() < garouChance) {
            if (!plugin.isEnabled("entities.garou")) return;
            if (loc.getWorld() != null) {
                boolean hasGarou = !loc.getWorld().getNearbyEntities(loc, 64, 32, 64, e -> e.getScoreboardTags().contains("MSC_Garou")).isEmpty();
                if (hasGarou) return;
            }
            event.setCancelled(true);
            plugin.getGarouBoss().trySpawn(loc);
            return;
        }
        if (rolls(soulReaperChance)) {
            if (!plugin.isEnabled("entities.soul-reaper")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getSoulReaper().trySpawn(loc));
        }
    }

    private void handleEvokerSpawn(CreatureSpawnEvent event, Location loc) {
        if (rolls(chaosMageChance)) {
            if (!plugin.isEnabled("entities.chaos-mage")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getChaosMage().trySpawn(loc));
        }
    }

    private void handlePillagerSpawn(CreatureSpawnEvent event, Location loc) {
        if (rolls(warlordChance)) {
            if (!plugin.isEnabled("entities.warlord")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getWarlord().trySpawn(loc));
        }
    }

    private void handleEndermanSpawn(CreatureSpawnEvent event, Location loc) {
        if (rolls(enderKnightChance)) {
            if (!plugin.isEnabled("entities.ender-knight")) return;
            event.setCancelled(true);
            spawn(() -> plugin.getEnderKnight().trySpawn(loc));
        }
    }

    private void handleVillagerSpawn(CreatureSpawnEvent event, Location loc) {
        if (random.nextDouble() < discTraderChance) {
            if (!plugin.isEnabled("entities.disc-trader")) return;
            event.setCancelled(true);
            plugin.getDiscTrader().trySpawn(loc);
        }
    }

    private void handleTraderSpawn(CreatureSpawnEvent event) {
        if (random.nextDouble() < SHAGGY_CHANCE) {
            if (!plugin.isEnabled("entities.merchant")) return;
            equipWanderingVillager((WanderingTrader) event.getEntity());
        }
    }

    public void equipWanderingVillager(WanderingTrader trader) {
        List<MerchantRecipe> trades = new ArrayList<>();
        trader.customName(MscText.line(GOLD, "Multiverse Merchant"));
        trader.setCustomNameVisible(true);

        ItemStack cookies = SCOOBY_COOKIE.clone();
        cookies.setAmount(5);
        MerchantRecipe cookiesTrade = new MerchantRecipe(cookies, 999);
        cookiesTrade.addIngredient(new ItemStack(Material.DIAMOND, 20));
        trades.add(cookiesTrade);

        ItemStack excalibur = EXCALIBUR_SWORD.clone();
        MerchantRecipe excaliburTrade = new MerchantRecipe(excalibur, 1);
        ItemStack starCoreIngredient = StarCore.STAR_CORE.clone();
        starCoreIngredient.setAmount(16);
        excaliburTrade.addIngredient(starCoreIngredient);
        excaliburTrade.addIngredient(new ItemStack(Material.NETHERITE_INGOT, 32));
        trades.add(excaliburTrade);

        ItemStack iceCrown = IceCrown.ICE_CROWN.clone();
        MerchantRecipe iceCrownTrade = new MerchantRecipe(iceCrown, 1);
        iceCrownTrade.addIngredient(new ItemStack(Material.NETHER_STAR, 48));
        iceCrownTrade.addIngredient(new ItemStack(Material.BLUE_ICE, 64));
        trades.add(iceCrownTrade);

        ItemStack wirtsLantern = WirtsLantern.WIRTS_LANTERN.clone();
        MerchantRecipe lanternTrade = new MerchantRecipe(wirtsLantern, 1);
        // The end of the Edelwood chain: the Beast's Antler, and a flask of oil to light it.
        lanternTrade.addIngredient(BeastAntler.BEAST_ANTLER.clone());
        lanternTrade.addIngredient(EdelwoodOil.EDELWOOD_OIL.clone());
        trades.add(lanternTrade);

        ItemStack mantisClaws = MantisClaws.MANTIS_CLAWS_ITEM.clone();
        MerchantRecipe mantisTrade = new MerchantRecipe(mantisClaws, 999);
        mantisTrade.addIngredient(new ItemStack(Material.IRON_INGOT, 16));
        mantisTrade.addIngredient(new ItemStack(Material.STRING, 8));
        trades.add(mantisTrade);

        trader.setRecipes(trades);
        trader.addScoreboardTag("MSC_MultiverseMerchant");
    }

    public void spawnShaggy(Location location) {
        if (!plugin.isEnabled("entities.merchant")) return;
        WanderingTrader shaggy = (WanderingTrader) location.getWorld().spawnEntity(location, EntityType.WANDERING_TRADER);
        equipWanderingVillager(shaggy);
    }
}
