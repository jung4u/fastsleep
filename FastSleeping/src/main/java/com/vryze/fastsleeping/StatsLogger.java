package com.vryze.fastsleeping;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class StatsLogger {

    private final FastSleepingPlugin plugin;
    private final Path logFile;
    private final ExecutorService executor;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public StatsLogger(FastSleepingPlugin plugin) {
        this.plugin = plugin;
        this.logFile = plugin.getDataFolder().toPath().resolve("stats.log");
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "FastSleeping-Logger");
            t.setDaemon(true);
            return t;
        });
    }

    public void logEvent(String worldName, int sleeperCount, double effectiveDurationSeconds, String type) {
        if (!plugin.getConfigManager().isLoggingEnabled()) return;

        String line = String.format("[%s] %s world=%s sleepers=%d durationSec=%.1f%n",
                LocalDateTime.now().format(FMT), type, worldName, sleeperCount, effectiveDurationSeconds);

        executor.submit(() -> {
            try {
                Files.createDirectories(logFile.getParent());
                try (Writer w = Files.newBufferedWriter(logFile, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
                    w.write(line);
                }
            } catch (IOException ignored) {
                // jangan ganggu main thread kalau logging gagal
            }
        });
    }

    public void shutdown() {
        executor.shutdown();
    }
}
