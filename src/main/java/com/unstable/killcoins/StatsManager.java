package com.unstable.killcoins;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Keeps every player's kills, deaths and coins, and saves them to data.yml. */
public final class StatsManager {

    public static final class PlayerStats {
        public String name = "Unknown";
        public int kills;
        public int deaths;
        public long coins;
        public boolean sidebar = true;

        public String kd() {
            double value = deaths == 0 ? kills : (double) kills / deaths;
            return String.format(Locale.ROOT, "%.2f", value);
        }
    }

    private final KillCoinsPlugin plugin;
    private final File file;
    private final Map<UUID, PlayerStats> stats = new HashMap<>();

    public StatsManager(KillCoinsPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    public PlayerStats get(UUID id) {
        return stats.computeIfAbsent(id, key -> new PlayerStats());
    }

    /** Finds a player we have seen before by name, ignoring upper and lower case. */
    public UUID findByName(String name) {
        for (Map.Entry<UUID, PlayerStats> entry : stats.entrySet()) {
            if (entry.getValue().name.equalsIgnoreCase(name)) {
                return entry.getKey();
            }
        }
        return null;
    }

    /** Top players by kills. Ties are broken by fewer deaths. */
    public List<Map.Entry<UUID, PlayerStats>> topKills(int limit) {
        return stats.entrySet().stream()
                .filter(entry -> entry.getValue().kills > 0)
                .sorted((a, b) -> {
                    int byKills = Integer.compare(b.getValue().kills, a.getValue().kills);
                    if (byKills != 0) {
                        return byKills;
                    }
                    return Integer.compare(a.getValue().deaths, b.getValue().deaths);
                })
                .limit(limit)
                .collect(Collectors.toList());
    }

    public void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = yaml.getConfigurationSection("players");
        if (players == null) {
            return;
        }
        for (String key : players.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                ConfigurationSection section = players.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                PlayerStats p = new PlayerStats();
                p.name = section.getString("name", "Unknown");
                p.kills = section.getInt("kills");
                p.deaths = section.getInt("deaths");
                p.coins = section.getLong("coins");
                p.sidebar = section.getBoolean("sidebar", true);
                stats.put(id, p);
            } catch (IllegalArgumentException ignored) {
                // Skip entries that are not a valid UUID.
            }
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerStats> entry : stats.entrySet()) {
            String path = "players." + entry.getKey();
            PlayerStats p = entry.getValue();
            yaml.set(path + ".name", p.name);
            yaml.set(path + ".kills", p.kills);
            yaml.set(path + ".deaths", p.deaths);
            yaml.set(path + ".coins", p.coins);
            yaml.set(path + ".sidebar", p.sidebar);
        }
        try {
            plugin.getDataFolder().mkdirs();
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save data.yml: " + e.getMessage());
        }
    }
}
