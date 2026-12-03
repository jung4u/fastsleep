package com.vryze.fastsleeping;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

public class FastSleepingPlugin extends JavaPlugin {

    private ConfigManager configManager;
    private StatsLogger statsLogger;
    private SleepListener sleepListener;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        configManager = new ConfigManager(this);
        statsLogger = new StatsLogger(this);
        sleepListener = new SleepListener(this);

        getServer().getPluginManager().registerEvents(sleepListener, this);

        FastSleepingCommand cmd = new FastSleepingCommand(this);
        getCommand("fastsleeping").setExecutor(cmd);
        getCommand("fastsleeping").setTabCompleter(cmd);

        printBanner();
    }

    @Override
    public void onDisable() {
        if (sleepListener != null) sleepListener.shutdownAll();
        if (statsLogger != null) statsLogger.shutdown();
    }

    private void printBanner() {
        var console = Bukkit.getConsoleSender();
        Component line = Component.text("==============================")
                .color(NamedTextColor.GOLD).decorate(TextDecoration.BOLD);
        console.sendMessage(line);
        console.sendMessage(Component.text("  FastSleeping v" + getDescription().getVersion())
                .color(NamedTextColor.GOLD).decorate(TextDecoration.BOLD));
        console.sendMessage(Component.text("  by Vryze")
                .color(NamedTextColor.GOLD).decorate(TextDecoration.BOLD));
        console.sendMessage(Component.text("  Running on Paper 1.21+ (MC 26.2+)")
                .color(NamedTextColor.GOLD).decorate(TextDecoration.BOLD));
        console.sendMessage(line);
    }

    /**
     * Dipakai di seluruh plugin untuk melaporkan error runtime (bukan error config):
     * selalu masuk console (SEVERE), dan juga dikirim ke admin yang online
     * (permission fastsleeping.admin) supaya tidak harus terus mantengin console.
     */
    public void reportError(String context, Throwable t) {
        getLogger().log(Level.SEVERE, "[FastSleeping] Error di " + context, t);

        Component msg = Component.text("[FastSleeping] Error: " + context + " -> "
                        + (t == null ? "unknown" : t.getClass().getSimpleName() + ": " + t.getMessage()))
                .color(NamedTextColor.RED);

        for (Player admin : Bukkit.getOnlinePlayers()) {
            if (admin.hasPermission("fastsleeping.admin")) {
                admin.sendMessage(msg);
            }
        }
    }

    public ConfigManager getConfigManager() { return configManager; }
    public StatsLogger getStatsLogger() { return statsLogger; }
    public SleepListener getSleepListener() { return sleepListener; }
}
