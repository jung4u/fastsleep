package com.vryze.fastsleeping;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class ConfigManager {

    private final FastSleepingPlugin plugin;

    private List<String> worlds;
    private int baseSeconds;
    private double scaleFactor;
    private int minSeconds;
    private int maxStepPerTick;

    private boolean bossbarEnabled;
    private String bossbarText;
    private BossBar.Color bossbarColor;
    private BossBar.Overlay bossbarStyle;
    private double smoothingFactor;

    private boolean clearOnMorning;
    private boolean loggingEnabled;

    public ConfigManager(FastSleepingPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        plugin.reloadConfig();
        FileConfiguration cfg = plugin.getConfig();

        worlds = cfg.getStringList("worlds");

        baseSeconds = cfg.getInt("duration.base-seconds", 120);
        scaleFactor = cfg.getDouble("duration.scale-factor", 0.5);
        minSeconds = cfg.getInt("duration.min-seconds", 10);
        maxStepPerTick = cfg.getInt("duration.max-step-per-tick", 150);

        bossbarEnabled = cfg.getBoolean("bossbar.enabled", true);
        bossbarText = cfg.getString("bossbar.text", "Ada yang sedang tidur, melakukan percepatan waktu");
        bossbarColor = parseColor(cfg.getString("bossbar.color", "BLUE"));
        bossbarStyle = parseStyle(cfg.getString("bossbar.style", "SOLID"));
        smoothingFactor = clamp01(cfg.getDouble("bossbar.smoothing-factor", 0.15));

        clearOnMorning = cfg.getBoolean("weather.clear-on-morning", true);
        loggingEnabled = cfg.getBoolean("logging.enabled", true);

        validateAndReport();
    }

    /**
     * Validasi nilai config yang baru dimuat. Kalau ada yang tidak masuk akal,
     * nilainya di-fallback otomatis ke default aman, dan errornya dilaporkan
     * ke console + semua admin (fastsleeping.admin) yang sedang online.
     */
    private void validateAndReport() {
        List<String> problems = new ArrayList<>();

        if (baseSeconds <= 0) {
            problems.add("duration.base-seconds harus > 0 (ditemukan: " + baseSeconds + "), fallback ke 120");
            baseSeconds = 120;
        }
        if (scaleFactor < 0) {
            problems.add("duration.scale-factor tidak boleh negatif (ditemukan: " + scaleFactor + "), fallback ke 0.5");
            scaleFactor = 0.5;
        }
        if (minSeconds <= 0) {
            problems.add("duration.min-seconds harus > 0 (ditemukan: " + minSeconds + "), fallback ke 10");
            minSeconds = 10;
        }
        if (minSeconds > baseSeconds) {
            problems.add("duration.min-seconds (" + minSeconds + ") lebih besar dari base-seconds (" + baseSeconds + "), ditukar otomatis");
            int tmp = minSeconds;
            minSeconds = baseSeconds;
            baseSeconds = tmp;
        }
        if (maxStepPerTick <= 0) {
            problems.add("duration.max-step-per-tick harus > 0 (ditemukan: " + maxStepPerTick + "), fallback ke 150");
            maxStepPerTick = 150;
        }
        if (smoothingFactor <= 0) {
            problems.add("bossbar.smoothing-factor harus di antara 0 (eksklusif) dan 1, fallback ke 0.15");
            smoothingFactor = 0.15;
        }
        if (worlds == null || worlds.isEmpty()) {
            problems.add("worlds kosong di config.yml -- FastSleeping tidak akan aktif di world manapun");
        }

        if (!problems.isEmpty()) {
            reportProblems(problems);
        }
    }

    private void reportProblems(List<String> problems) {
        plugin.getLogger().warning("Ditemukan " + problems.size() + " masalah di config.yml:");
        for (String p : problems) {
            plugin.getLogger().warning(" - " + p);
        }

        for (Player admin : Bukkit.getOnlinePlayers()) {
            if (!admin.hasPermission("fastsleeping.admin")) continue;
            admin.sendMessage(Component.text("[FastSleeping] Config bermasalah, cek console untuk detail.")
                    .color(NamedTextColor.RED));
        }
    }

    private BossBar.Color parseColor(String raw) {
        try {
            return BossBar.Color.valueOf(raw.trim().toUpperCase());
        } catch (Exception e) {
            return BossBar.Color.BLUE;
        }
    }

    private BossBar.Overlay parseStyle(String raw) {
        String v = raw.trim().toUpperCase();
        return switch (v) {
            case "SEGMENTED_6" -> BossBar.Overlay.NOTCHED_6;
            case "SEGMENTED_10" -> BossBar.Overlay.NOTCHED_10;
            case "SEGMENTED_12" -> BossBar.Overlay.NOTCHED_12;
            case "SEGMENTED_20" -> BossBar.Overlay.NOTCHED_20;
            default -> BossBar.Overlay.PROGRESS;
        };
    }

    private double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    public boolean isWorldEnabled(String worldName) {
        return worlds.contains(worldName);
    }

    public int getBaseSeconds() { return baseSeconds; }
    public double getScaleFactor() { return scaleFactor; }
    public int getMinSeconds() { return minSeconds; }
    public int getMaxStepPerTick() { return maxStepPerTick; }

    public boolean isBossbarEnabled() { return bossbarEnabled; }
    public String getBossbarText() { return bossbarText; }
    public BossBar.Color getBossbarColor() { return bossbarColor; }
    public BossBar.Overlay getBossbarStyle() { return bossbarStyle; }
    public double getSmoothingFactor() { return smoothingFactor; }

    public boolean isClearOnMorning() { return clearOnMorning; }
    public boolean isLoggingEnabled() { return loggingEnabled; }
}
