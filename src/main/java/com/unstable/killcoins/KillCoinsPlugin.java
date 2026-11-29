package com.unstable.killcoins;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class KillCoinsPlugin extends JavaPlugin implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private StatsManager stats;
    private SidebarManager sidebar;
    private MenuManager menus;

    /** "killer:victim" -> time of the last counted kill, used for the same-victim cooldown. */
    private final Map<String, Long> recentKills = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        stats = new StatsManager(this);
        stats.load();
        sidebar = new SidebarManager(this);
        menus = new MenuManager(this);

        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(menus, this);

        // Handles /reload: show the sidebar to everyone already online.
        for (Player player : Bukkit.getOnlinePlayers()) {
            stats.get(player.getUniqueId()).name = player.getName();
            sidebar.show(player);
        }

        // Save every 5 minutes, and again when the server stops.
        long fiveMinutes = 20L * 60 * 5;
        getServer().getScheduler().runTaskTimer(this, () -> stats.save(), fiveMinutes, fiveMinutes);
    }

    @Override
    public void onDisable() {
        if (stats != null) {
            stats.save();
        }
        if (sidebar != null) {
            sidebar.hideAll();
        }
    }

    public StatsManager stats() {
        return stats;
    }

    // ---------------------------------------------------------------- events

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        stats.get(player.getUniqueId()).name = player.getName();
        sidebar.show(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sidebar.forget(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();

        stats.get(victim.getUniqueId()).deaths++;
        sidebar.update(victim);

        if (killer == null || killer.equals(victim)) {
            return;
        }

        int cooldownSeconds = getConfig().getInt("same-victim-cooldown-seconds", 30);
        String key = killer.getUniqueId() + ":" + victim.getUniqueId();
        long now = System.currentTimeMillis();
        Long last = recentKills.get(key);
        if (cooldownSeconds > 0 && last != null && now - last < cooldownSeconds * 1000L) {
            killer.sendMessage(MM.deserialize(
                    getConfig().getString("messages.cooldown", ""),
                    Placeholder.unparsed("victim", victim.getName())));
            return;
        }
        if (recentKills.size() > 1000) {
            recentKills.clear();
        }
        recentKills.put(key, now);

        int reward = getConfig().getInt("coins-per-kill", 10);
        StatsManager.PlayerStats killerStats = stats.get(killer.getUniqueId());
        killerStats.kills++;
        killerStats.coins += reward;
        sidebar.update(killer);

        killer.sendMessage(MM.deserialize(
                getConfig().getString("messages.kill", ""),
                Placeholder.unparsed("coins", String.valueOf(reward)),
                Placeholder.unparsed("victim", victim.getName())));
    }

    // -------------------------------------------------------------- commands

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase()) {
            case "stats" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Only players can use this command.");
                    return true;
                }
                UUID target = player.getUniqueId();
                if (args.length > 0) {
                    target = resolve(args[0]);
                    if (target == null) {
                        player.sendMessage(Component.text("I don't know a player called " + args[0] + ".", NamedTextColor.RED));
                        return true;
                    }
                }
                menus.openStats(player, target);
            }
            case "leaderboard" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Only players can use this command.");
                    return true;
                }
                menus.openLeaderboard(player);
            }
            case "sidebar" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Only players can use this command.");
                    return true;
                }
                StatsManager.PlayerStats s = stats.get(player.getUniqueId());
                s.sidebar = !s.sidebar;
                if (s.sidebar) {
                    sidebar.show(player);
                    player.sendMessage(MM.deserialize(getConfig().getString("messages.sidebar-on", "")));
                } else {
                    sidebar.hide(player);
                    player.sendMessage(MM.deserialize(getConfig().getString("messages.sidebar-off", "")));
                }
            }
            case "coins" -> handleCoins(sender, args);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void handleCoins(CommandSender sender, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                long coins = stats.get(player.getUniqueId()).coins;
                player.sendMessage(Component.text("You have ", NamedTextColor.GRAY)
                        .append(Component.text(coins + " coins", NamedTextColor.GOLD)));
            } else {
                sender.sendMessage("Use /coins give|take|set <player> <amount>");
            }
            return;
        }
        if (!sender.hasPermission("killcoins.admin")) {
            sender.sendMessage(Component.text("You can't do that.", NamedTextColor.RED));
            return;
        }
        if (args.length < 3) {
            sender.sendMessage(Component.text("Use /coins give|take|set <player> <amount>", NamedTextColor.RED));
            return;
        }
        UUID id = resolve(args[1]);
        if (id == null) {
            sender.sendMessage(Component.text("I don't know a player called " + args[1] + ".", NamedTextColor.RED));
            return;
        }
        long amount;
        try {
            amount = Long.parseLong(args[2]);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text(args[2] + " is not a whole number.", NamedTextColor.RED));
            return;
        }
        if (amount < 0) {
            sender.sendMessage(Component.text("The amount can't be negative.", NamedTextColor.RED));
            return;
        }
        StatsManager.PlayerStats s = stats.get(id);
        switch (args[0].toLowerCase()) {
            case "give" -> s.coins += amount;
            case "take" -> s.coins = Math.max(0, s.coins - amount);
            case "set" -> s.coins = amount;
            default -> {
                sender.sendMessage(Component.text("Use /coins give|take|set <player> <amount>", NamedTextColor.RED));
                return;
            }
        }
        Player online = Bukkit.getPlayer(id);
        if (online != null) {
            sidebar.update(online);
        }
        sender.sendMessage(Component.text(s.name + " now has " + s.coins + " coins.", NamedTextColor.GREEN));
    }

    /** Finds a player by name, online or seen before. */
    private UUID resolve(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online.getUniqueId();
        }
        return stats.findByName(name);
    }
}
