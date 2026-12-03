package com.vryze.fastsleeping;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Satu instance mengurus satu world: menjalankan percepatan waktu selama ada
 * pemain yang tidur, dengan bossbar progress yang di-smooth dan proteksi
 * anti-TPS-spike lewat batas lompatan tick per tick server.
 */
public class TimeAccelerator {

    // Easter egg: dicek berdasarkan apakah pemain ini sedang online di server
    // saat FastSleeping aktif -- hardcoded, sengaja tidak dimasukkan ke config.yml.
    private static final String EASTER_EGG_NAME = "Vryze";
    private static final double EASTER_EGG_CHANCE = 0.30;
    private static final List<String> EASTER_EGG_TEXTS = List.of(
            "Mimpi yang dalam membawa malam berlalu lebih cepat...",
            "Keheningan menyelimuti, waktu pun melesat..."
    );
    private static final List<BossBar.Color> EASTER_EGG_COLORS = List.of(
            BossBar.Color.PURPLE, BossBar.Color.WHITE
    );
    private static final List<BossBar.Overlay> EASTER_EGG_STYLES = List.of(
            BossBar.Overlay.NOTCHED_10, BossBar.Overlay.NOTCHED_6
    );

    private static final long DAY_LENGTH = 24000L;

    private final FastSleepingPlugin plugin;
    private final World world;
    private final Random random = new Random();

    private BukkitTask task;
    private BossBar bossBar;

    private long targetFullTime;       // full time saat pagi tiba (kelipatan 24000)
    private long initialRemaining;     // remaining ticks saat pertama kali start
    private double tickAccumulator;
    private double tickPerStep;
    private double displayedProgress;

    private long startedAtMillis;
    private boolean easterEggActive;

    public TimeAccelerator(FastSleepingPlugin plugin, World world) {
        this.plugin = plugin;
        this.world = world;
    }

    public boolean isRunning() {
        return task != null;
    }

    public void start(Set<UUID> currentSleepers) {
        if (isRunning()) return;

        try {
            startInternal(currentSleepers);
        } catch (Exception e) {
            plugin.reportError("TimeAccelerator start (world=" + world.getName() + ")", e);
        }
    }

    private void startInternal(Set<UUID> currentSleepers) {
        ConfigManager cfg = plugin.getConfigManager();
        org.bukkit.Location particleOrigin = resolveSleeperLocation(currentSleepers);

        long currentTime = world.getFullTime();
        this.targetFullTime = ((currentTime / DAY_LENGTH) + 1) * DAY_LENGTH;
        this.initialRemaining = targetFullTime - currentTime;
        this.tickAccumulator = 0.0;
        this.displayedProgress = 0.0;
        this.startedAtMillis = System.currentTimeMillis();

        this.easterEggActive = checkEasterEgg();

        recomputeStep(currentSleepers.size());

        if (cfg.isBossbarEnabled()) {
            bossBar = BossBar.bossBar(
                    Component.text(resolveText(cfg)),
                    0f,
                    resolveColor(cfg),
                    resolveStyle(cfg)
            );
            for (Player p : world.getPlayers()) {
                p.showBossBar(bossBar);
            }
        }

        if (easterEggActive) {
            world.spawnParticle(Particle.END_ROD, particleOrigin, 8, 0.4, 0.4, 0.4, 0.01);
        }

        plugin.getStatsLogger().logEvent(world.getName(), currentSleepers.size(),
                effectiveDurationSeconds(currentSleepers.size()), "START");

        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    /** Dipanggil tiap kali jumlah penidur berubah (masuk/keluar kasur) sementara task masih berjalan. */
    public void onSleeperCountChanged(int sleeperCount) {
        if (!isRunning()) return;
        recomputeStep(sleeperCount);
    }

    public void stop(boolean morningReached) {
        if (!isRunning()) return;
        task.cancel();
        task = null;

        if (morningReached && plugin.getConfigManager().isClearOnMorning()) {
            world.setStorm(false);
            world.setThundering(false);
        }

        if (bossBar != null) {
            for (Player p : world.getPlayers()) {
                p.hideBossBar(bossBar);
            }
            bossBar = null;
        }

        plugin.getStatsLogger().logEvent(world.getName(), 0, 0, "STOP");
    }

    private void tick() {
        try {
            tickInternal();
        } catch (Exception e) {
            plugin.reportError("TimeAccelerator tick (world=" + world.getName() + ")", e);
            stop(false); // hentikan task supaya tidak spam error tiap tick kalau rusak terus
        }
    }

    private void tickInternal() {
        ConfigManager cfg = plugin.getConfigManager();

        tickAccumulator += tickPerStep;
        long step = (long) Math.floor(tickAccumulator);
        step = Math.min(step, cfg.getMaxStepPerTick());
        tickAccumulator -= step;

        long newTime = world.getFullTime() + step;

        if (newTime >= targetFullTime) {
            world.setFullTime(targetFullTime);
            stop(true);
            return;
        }

        if (step > 0) {
            world.setFullTime(newTime);
        }

        long remaining = targetFullTime - newTime;
        double targetProgress = initialRemaining <= 0 ? 1.0 :
                1.0 - ((double) remaining / (double) initialRemaining);
        targetProgress = Math.max(0.0, Math.min(1.0, targetProgress));

        displayedProgress += (targetProgress - displayedProgress) * cfg.getSmoothingFactor();
        displayedProgress = Math.max(0.0, Math.min(1.0, displayedProgress));

        if (bossBar != null) {
            bossBar.progress((float) displayedProgress);
        }
    }

    private void recomputeStep(int sleeperCount) {
        double effectiveSeconds = effectiveDurationSeconds(sleeperCount);
        long remaining = targetFullTime - world.getFullTime();
        double totalServerTicks = effectiveSeconds * 20.0;
        this.tickPerStep = totalServerTicks <= 0 ? remaining : (remaining / totalServerTicks);
    }

    private double effectiveDurationSeconds(int sleeperCount) {
        ConfigManager cfg = plugin.getConfigManager();
        int sleepers = Math.max(1, sleeperCount);
        double effective = cfg.getBaseSeconds() / (1 + (sleepers - 1) * cfg.getScaleFactor());
        return Math.max(cfg.getMinSeconds(), effective);
    }

    private boolean checkEasterEgg() {
        Player p = Bukkit.getPlayerExact(EASTER_EGG_NAME);
        return p != null && p.isOnline() && random.nextDouble() < EASTER_EGG_CHANCE;
    }

    private String resolveText(ConfigManager cfg) {
        if (easterEggActive) {
            return EASTER_EGG_TEXTS.get(random.nextInt(EASTER_EGG_TEXTS.size()));
        }
        return cfg.getBossbarText();
    }

    private BossBar.Color resolveColor(ConfigManager cfg) {
        if (easterEggActive) {
            return EASTER_EGG_COLORS.get(random.nextInt(EASTER_EGG_COLORS.size()));
        }
        return cfg.getBossbarColor();
    }

    private BossBar.Overlay resolveStyle(ConfigManager cfg) {
        if (easterEggActive) {
            return EASTER_EGG_STYLES.get(random.nextInt(EASTER_EGG_STYLES.size()));
        }
        return cfg.getBossbarStyle();
    }

    /** Ambil lokasi kasur salah satu penidur (acak kalau lebih dari satu); fallback ke spawn kalau tidak ada yang online. */
    private org.bukkit.Location resolveSleeperLocation(Set<UUID> sleeperIds) {
        List<UUID> ids = new java.util.ArrayList<>(sleeperIds);
        java.util.Collections.shuffle(ids, random);
        for (UUID id : ids) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline() && p.isSleeping()) {
                return p.getLocation();
            }
        }
        return world.getSpawnLocation();
    }

    public void addPlayerToBossBar(Player p) {
        if (bossBar != null) p.showBossBar(bossBar);
    }

    public void removePlayerFromBossBar(Player p) {
        if (bossBar != null) p.hideBossBar(bossBar);
    }
}
