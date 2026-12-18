package com.Chagui68.utils;

import com.Chagui68.MultiverseCreatures;
import org.bukkit.Bukkit;
import org.bukkit.Location;

import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/**
 * Keeps autonomous MSC spawns out of player claims.
 *
 * <p>A location counts as protected when ProtectionStones has a region there, Towny has a claimed town block there, or WorldGuard reports at
 * least one applicable region (the implicit global region is not counted). Both plugins are optional
 * and reached by reflection, so MSC still loads without them; if neither is present nothing is
 * protected. Controlled by {@code general.no-spawn-in-protections} (default true).</p>
 */
public final class ProtectionGuard {

    private static boolean psLookupDone;
    private static Method psFromLocation;

    private ProtectionGuard() {
    }

    /** True when an autonomous spawn at this location must be skipped. */
    public static boolean blocksSpawn(MultiverseCreatures plugin, Location location) {
        return blocks(plugin.getConfig().getBoolean("general.no-spawn-in-protections", true),
                () -> isProtected(location));
    }

    /** Pure decision, the lookup only runs when the rule is on. */
    static boolean blocks(boolean ruleEnabled, BooleanSupplier protectedAtLocation) {
        return ruleEnabled && protectedAtLocation.getAsBoolean();
    }

    /** True when Towny has a claimed town block at the location (Towny claims are not WorldGuard regions). */
    static boolean isTownyClaim(Location location) {
        try {
            if (Bukkit.getPluginManager().getPlugin("Towny") == null) return false;
            Object api = Class.forName("com.palmergames.bukkit.towny.TownyAPI").getMethod("getInstance").invoke(null);
            return api.getClass().getMethod("getTownBlock", Location.class).invoke(api, location) != null;
        } catch (Throwable error) {
                MscLog.debug("Towny claim lookup unavailable", error);
            return false;
        }
    }

    public static boolean isProtected(Location location) {
        if (location == null || location.getWorld() == null) return false;
        if (!psLookupDone) {
            psLookupDone = true;
            try {
                Class<?> psRegion = Class.forName("dev.espi.protectionstones.PSRegion");
                psFromLocation = psRegion.getMethod("fromLocation", Location.class);
            } catch (Throwable error) {
                MscLog.debug("ProtectionStones is not installed", error);
                psFromLocation = null;
            }
        }
        if (psFromLocation != null) {
            try {
                if (psFromLocation.invoke(null, location) != null) return true;
            } catch (Throwable error) {
                MscLog.debug("ProtectionStones region lookup failed", error);
                // fall through to WorldGuard
            }
        }
        if (isTownyClaim(location)) return true;
        try {
            if (Bukkit.getPluginManager().getPlugin("WorldGuard") == null) return false;
            Object worldGuard = Class.forName("com.sk89q.worldguard.WorldGuard").getMethod("getInstance").invoke(null);
            Object platform = worldGuard.getClass().getMethod("getPlatform").invoke(worldGuard);
            Object container = platform.getClass().getMethod("getRegionContainer").invoke(platform);
            Object query = container.getClass().getMethod("createQuery").invoke(container);
            Object adapted = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter")
                    .getMethod("adapt", Location.class).invoke(null, location);
            Class<?> weLocation = Class.forName("com.sk89q.worldedit.util.Location");
            Object regions = query.getClass().getMethod("getApplicableRegions", weLocation).invoke(query, adapted);
            return ((Number) regions.getClass().getMethod("size").invoke(regions)).intValue() > 0;
        } catch (Throwable error) {
                MscLog.debug("WorldGuard region lookup failed", error);
            return false;
        }
    }
}
