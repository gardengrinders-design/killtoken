package com.unstable.killcoins;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The stats menu and the top killers leaderboard. */
public final class MenuManager implements Listener {

    private enum Type { STATS, LEADERBOARD }

    /** Marks our menus so we can tell them apart from normal inventories. */
    private record MenuHolder(Type type) implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private static final int OPEN_LEADERBOARD_SLOT = 22;
    private static final int BACK_SLOT = 40;
    private static final int[] RANK_SLOTS = {11, 12, 13, 14, 15, 20, 21, 22, 23, 24};

    private final KillCoinsPlugin plugin;

    public MenuManager(KillCoinsPlugin plugin) {
        this.plugin = plugin;
    }

    public void openStats(Player viewer, UUID targetId) {
        StatsManager.PlayerStats s = plugin.stats().get(targetId);
        Inventory inv = Bukkit.createInventory(new MenuHolder(Type.STATS), 27, Component.text("Stats: " + s.name));
        fill(inv);
        inv.setItem(4, head(targetId, text(s.name, NamedTextColor.YELLOW)));
        inv.setItem(10, item(Material.GOLD_INGOT, text("Coins", NamedTextColor.GOLD),
                text(String.valueOf(s.coins), NamedTextColor.WHITE)));
        inv.setItem(12, item(Material.DIAMOND_SWORD, text("Kills", NamedTextColor.GREEN),
                text(String.valueOf(s.kills), NamedTextColor.WHITE)));
        inv.setItem(14, item(Material.SKELETON_SKULL, text("Deaths", NamedTextColor.RED),
                text(String.valueOf(s.deaths), NamedTextColor.WHITE)));
        inv.setItem(16, item(Material.COMPASS, text("K/D ratio", NamedTextColor.AQUA),
                text(s.kd(), NamedTextColor.WHITE)));
        inv.setItem(OPEN_LEADERBOARD_SLOT, item(Material.NETHER_STAR, text("Top killers", NamedTextColor.YELLOW),
                text("Click to see the leaderboard", NamedTextColor.GRAY)));
        viewer.openInventory(inv);
    }

    public void openLeaderboard(Player viewer) {
        Inventory inv = Bukkit.createInventory(new MenuHolder(Type.LEADERBOARD), 45, Component.text("Top killers"));
        fill(inv);
        List<Map.Entry<UUID, StatsManager.PlayerStats>> top = plugin.stats().topKills(RANK_SLOTS.length);
        if (top.isEmpty()) {
            inv.setItem(22, item(Material.BARRIER, text("No kills yet", NamedTextColor.RED),
                    text("Get the first kill!", NamedTextColor.GRAY)));
        }
        for (int i = 0; i < top.size(); i++) {
            UUID id = top.get(i).getKey();
            StatsManager.PlayerStats s = top.get(i).getValue();
            NamedTextColor nameColor = i == 0 ? NamedTextColor.GOLD : NamedTextColor.YELLOW;
            inv.setItem(RANK_SLOTS[i], head(id, text("#" + (i + 1) + " " + s.name, nameColor),
                    text("Kills: " + s.kills, NamedTextColor.GREEN),
                    text("Deaths: " + s.deaths, NamedTextColor.RED),
                    text("K/D: " + s.kd(), NamedTextColor.AQUA),
                    text("Coins: " + s.coins, NamedTextColor.GOLD)));
        }
        inv.setItem(BACK_SLOT, item(Material.ARROW, text("Back to my stats", NamedTextColor.WHITE)));
        viewer.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof MenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() != top) {
            return;
        }
        if (holder.type() == Type.STATS && event.getSlot() == OPEN_LEADERBOARD_SLOT) {
            openLeaderboard(player);
        } else if (holder.type() == Type.LEADERBOARD && event.getSlot() == BACK_SLOT) {
            openStats(player, player.getUniqueId());
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuHolder) {
            event.setCancelled(true);
        }
    }

    private void fill(Inventory inv) {
        ItemStack filler = item(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "));
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, filler);
        }
    }

    private ItemStack head(UUID id, Component name, Component... lore) {
        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(id));
        applyText(meta, name, lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack item(Material material, Component name, Component... lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        applyText(meta, name, lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private void applyText(ItemMeta meta, Component name, Component... lore) {
        meta.displayName(plain(name));
        if (lore.length > 0) {
            meta.lore(Arrays.stream(lore).map(MenuManager::plain).toList());
        }
    }

    /** Item text is italic by default in Minecraft. This turns that off. */
    private static Component plain(Component component) {
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    private static Component text(String value, NamedTextColor color) {
        return Component.text(value, color);
    }
}
