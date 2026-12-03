package com.vryze.fastsleeping;

import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;

public class FastSleepingCommand implements CommandExecutor, TabCompleter {

    private final FastSleepingPlugin plugin;

    public FastSleepingCommand(FastSleepingPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload" -> {
                if (!sender.hasPermission("fastsleeping.admin")) {
                    sender.sendMessage(ChatColor.RED + "Kamu tidak punya izin untuk ini.");
                    return true;
                }
                plugin.getConfigManager().reload();
                sender.sendMessage(ChatColor.GREEN + "[FastSleeping] Config berhasil di-reload.");
            }
            case "help" -> sendHelp(sender);
            case "version" -> sender.sendMessage(ChatColor.GOLD + "FastSleeping v" + plugin.getDescription().getVersion()
                    + ChatColor.GRAY + " by " + ChatColor.GOLD + "Vryze");
            case "status" -> {
                if (!sender.hasPermission("fastsleeping.admin")) {
                    sender.sendMessage(ChatColor.RED + "Kamu tidak punya izin untuk ini.");
                    return true;
                }
                sendStatus(sender);
            }
            case "toggle" -> {
                if (!sender.hasPermission("fastsleeping.admin")) {
                    sender.sendMessage(ChatColor.RED + "Kamu tidak punya izin untuk ini.");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Gunakan: /fastsleeping toggle <world>");
                    return true;
                }
                sender.sendMessage(ChatColor.YELLOW
                        + "Toggle per-world belum tersambung ke penyimpanan permanen; "
                        + "atur daftar 'worlds' di config.yml lalu /fastsleeping reload.");
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "=== FastSleeping ===");
        sender.sendMessage(ChatColor.YELLOW + "/fastsleeping reload" + ChatColor.GRAY + " - reload config");
        sender.sendMessage(ChatColor.YELLOW + "/fastsleeping help" + ChatColor.GRAY + " - tampilkan bantuan ini");
        sender.sendMessage(ChatColor.YELLOW + "/fastsleeping version" + ChatColor.GRAY + " - lihat versi plugin");
        sender.sendMessage(ChatColor.YELLOW + "/fastsleeping status" + ChatColor.GRAY + " - status percepatan aktif");
        sender.sendMessage(ChatColor.YELLOW + "/fastsleeping toggle <world>" + ChatColor.GRAY + " - info toggle per world");
    }

    private void sendStatus(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "=== FastSleeping Status ===");
        for (World world : plugin.getServer().getWorlds()) {
            if (!plugin.getConfigManager().isWorldEnabled(world.getName())) continue;
            TimeAccelerator accel = plugin.getSleepListener().getAccelerator(world);
            int sleepers = plugin.getSleepListener().getSleeperCount(world);
            boolean running = accel != null && accel.isRunning();
            sender.sendMessage(ChatColor.AQUA + world.getName() + ChatColor.GRAY + ": "
                    + (running ? ChatColor.GREEN + "aktif" : ChatColor.DARK_GRAY + "tidak aktif")
                    + ChatColor.GRAY + " | penidur: " + ChatColor.WHITE + sleepers);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("reload", "help", "version", "status", "toggle");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("toggle")) {
            List<String> names = new ArrayList<>();
            for (World w : plugin.getServer().getWorlds()) names.add(w.getName());
            return names;
        }
        return List.of();
    }
}
