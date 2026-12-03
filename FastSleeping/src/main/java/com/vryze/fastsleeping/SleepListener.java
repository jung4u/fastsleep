package com.vryze.fastsleeping;

import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerBedLeaveEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class SleepListener implements Listener {

    private final FastSleepingPlugin plugin;
    private final Map<UUID, Set<UUID>> sleepersByWorld = new HashMap<>();
    private final Map<UUID, TimeAccelerator> accelerators = new HashMap<>();

    public SleepListener(FastSleepingPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onBedEnter(PlayerBedEnterEvent event) {
        // Only count a player when the server accepts the bed entry.
        if (event.isCancelled()
                || event.getBedEnterResult() != PlayerBedEnterEvent.BedEnterResult.OK) {
            return;
        }

        Player player = event.getPlayer();
        World world = player.getWorld();
        if (!plugin.getConfigManager().isWorldEnabled(world.getName())) return;

        Set<UUID> sleepers = sleepersByWorld.computeIfAbsent(world.getUID(), k -> new HashSet<>());
        sleepers.add(player.getUniqueId());
        handleSleeperChange(world, sleepers);
    }

    @EventHandler
    public void onBedLeave(PlayerBedLeaveEvent event) {
        Player player = event.getPlayer();
        World world = player.getWorld();
        if (!plugin.getConfigManager().isWorldEnabled(world.getName())) return;

        Set<UUID> sleepers = sleepersByWorld.get(world.getUID());
        if (sleepers != null && sleepers.remove(player.getUniqueId())) {
            handleSleeperChange(world, sleepers);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        TimeAccelerator accel = accelerators.get(event.getPlayer().getWorld().getUID());
        if (accel != null && accel.isRunning()) {
            accel.addPlayerToBossBar(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        World world = player.getWorld();
        Set<UUID> sleepers = sleepersByWorld.get(world.getUID());
        if (sleepers != null && sleepers.remove(player.getUniqueId())) {
            handleSleeperChange(world, sleepers);
        }
    }

    private void handleSleeperChange(World world, Set<UUID> sleepers) {
        TimeAccelerator accel = accelerators.computeIfAbsent(world.getUID(),
                k -> new TimeAccelerator(plugin, world));

        if (!sleepers.isEmpty() && !accel.isRunning()) {
            accel.start(sleepers);
        } else if (!sleepers.isEmpty() && accel.isRunning()) {
            accel.onSleeperCountChanged(sleepers.size());
        } else if (sleepers.isEmpty() && accel.isRunning()) {
            accel.stop(false);
        }
    }

    public TimeAccelerator getAccelerator(World world) {
        return accelerators.get(world.getUID());
    }

    public int getSleeperCount(World world) {
        Set<UUID> s = sleepersByWorld.get(world.getUID());
        return s == null ? 0 : s.size();
    }

    public void shutdownAll() {
        for (TimeAccelerator accel : accelerators.values()) {
            if (accel.isRunning()) accel.stop(false);
        }
    }
}
