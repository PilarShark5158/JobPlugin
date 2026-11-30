package fr.worldfarm.jobs;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** Pont vers MoneyEconomy : argent via Vault, gemmes via MoneyManager (réflexion) + commandes console. */
public final class EcoBridge {
    private final JobsPlugin plugin;
    private boolean warned = false;

    public EcoBridge(JobsPlugin plugin) {
        this.plugin = plugin;
    }

    public Economy eco() {
        RegisteredServiceProvider<Economy> r = Bukkit.getServicesManager().getRegistration(Economy.class);
        return r == null ? null : r.getProvider();
    }

    public double money(Player p) {
        Economy e = eco();
        return e == null ? 0 : e.getBalance(p);
    }

    public boolean withdraw(Player p, long amount) {
        if (amount <= 0) return true;
        Economy e = eco();
        return e != null && e.withdrawPlayer(p, amount).transactionSuccess();
    }

    public void deposit(Player p, long amount) {
        if (amount <= 0) return;
        Economy e = eco();
        if (e != null) e.depositPlayer(p, amount);
    }

    /** Solde de gemmes, -1 si indisponible. */
    public long gems(Player p) {
        try {
            var mp = Bukkit.getPluginManager().getPlugin("MoneyEconomy");
            if (mp == null) return -1;
            Class<?> cls = mp.getClass().getClassLoader().loadClass("fr.worldfarm.moneymanager.MoneyManager");
            Method m = cls.getMethod("getGem", Player.class);
            Object target = null;
            if (!Modifier.isStatic(m.getModifiers())) target = cls.getDeclaredConstructor().newInstance();
            Object r = m.invoke(target, p);
            return ((Number) r).longValue();
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                plugin.getLogger().warning("Impossible de lire le solde de gemmes de MoneyEconomy (" + t + "). "
                        + "Les prérequis en gemmes seront considérés comme non remplis.");
            }
            return -1;
        }
    }

    public void addGems(Player p, long amount) {
        run("commands.gem-add", p, amount);
    }

    public void removeGems(Player p, long amount) {
        run("commands.gem-remove", p, amount);
    }

    private void run(String path, Player p, long amount) {
        if (amount <= 0) return;
        String cmd = plugin.getConfig().getString(path, "");
        if (cmd.isBlank()) return;
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("{player}", p.getName()).replace("{amount}", String.valueOf(amount)));
    }

    public static int count(Player p, org.bukkit.Material m) {
        int n = 0;
        for (ItemStack it : p.getInventory().getContents()) if (it != null && it.getType() == m) n += it.getAmount();
        return n;
    }

    public static void take(Player p, org.bukkit.Material m, int amount) {
        ItemStack[] c = p.getInventory().getContents();
        for (int i = 0; i < c.length && amount > 0; i++) {
            ItemStack it = c[i];
            if (it == null || it.getType() != m) continue;
            int t = Math.min(amount, it.getAmount());
            it.setAmount(it.getAmount() - t);
            if (it.getAmount() <= 0) p.getInventory().setItem(i, null);
            amount -= t;
        }
    }
}
