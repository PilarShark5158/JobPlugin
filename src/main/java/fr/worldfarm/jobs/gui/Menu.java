package fr.worldfarm.jobs.gui;

import fr.worldfarm.jobs.JobsPlugin;
import fr.worldfarm.jobs.Util;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Base de tous les menus. */
public abstract class Menu implements InventoryHolder {
    protected final JobsPlugin plugin;
    protected final Inventory inv;

    protected Menu(JobsPlugin plugin, int size, String title) {
        this.plugin = plugin;
        this.inv = Bukkit.createInventory(this, size, Util.c(title));
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }

    protected abstract void build();

    public abstract void click(Player p, int slot, ClickType type);

    public void open(Player p) {
        build();
        p.openInventory(inv);
    }

    protected void fill(Material m) {
        ItemStack pane = Util.item(m, " ", List.of());
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, pane);
    }

    protected void fillBorder(Material m) {
        ItemStack pane = Util.item(m, " ", List.of());
        int size = inv.getSize();
        for (int i = 0; i < size; i++) {
            int row = i / 9;
            int col = i % 9;
            if (row == 0 || row == size / 9 - 1 || col == 0 || col == 8) inv.setItem(i, pane);
        }
    }
}
