package com.unstable.killcoins;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The stats list on the right side of the screen. */
public final class SidebarManager {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int LINES = 7;

    private final KillCoinsPlugin plugin;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();

    public SidebarManager(KillCoinsPlugin plugin) {
        this.plugin = plugin;
    }

    /** Shows the sidebar to a player, or hides it if they turned it off. */
    public void show(Player player) {
        if (!plugin.stats().get(player.getUniqueId()).sidebar) {
            hide(player);
            return;
        }
        Scoreboard board = boards.computeIfAbsent(player.getUniqueId(), id -> createBoard());
        player.setScoreboard(board);
        update(player);
    }

    public void hide(Player player) {
        boards.remove(player.getUniqueId());
        player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }

    public void hideAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            hide(player);
        }
    }

    /** Forget a player's board when they leave. */
    public void forget(Player player) {
        boards.remove(player.getUniqueId());
    }

    public void update(Player player) {
        Scoreboard board = boards.get(player.getUniqueId());
        if (board == null) {
            return;
        }
        StatsManager.PlayerStats s = plugin.stats().get(player.getUniqueId());
        Component footer = MM.deserialize(plugin.getConfig().getString("sidebar.footer", ""));
        Component[] lines = {
                Component.empty(),
                row("Coins", String.valueOf(s.coins), NamedTextColor.GOLD),
                row("Kills", String.valueOf(s.kills), NamedTextColor.GREEN),
                row("Deaths", String.valueOf(s.deaths), NamedTextColor.RED),
                row("K/D", s.kd(), NamedTextColor.AQUA),
                Component.empty(),
                footer
        };
        for (int i = 0; i < LINES; i++) {
            Team team = board.getTeam("line" + i);
            if (team != null) {
                team.prefix(lines[i]);
            }
        }
    }

    private Scoreboard createBoard() {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Component title = MM.deserialize(plugin.getConfig().getString("sidebar.title", "<gold>Stats"));
        Objective objective = board.registerNewObjective("killcoins", Criteria.DUMMY, title);
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        for (int i = 0; i < LINES; i++) {
            // Each line needs its own invisible entry so the lines stay separate.
            String entry = "§" + Integer.toHexString(i);
            Team team = board.registerNewTeam("line" + i);
            team.addEntry(entry);
            objective.getScore(entry).setScore(LINES - i);
        }
        return board;
    }

    private static Component row(String label, String value, NamedTextColor color) {
        return Component.text(label + ": ", NamedTextColor.GRAY)
                .append(Component.text(value, color));
    }
}
