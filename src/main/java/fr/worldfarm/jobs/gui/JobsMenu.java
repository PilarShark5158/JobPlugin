package fr.worldfarm.jobs.gui;

import fr.worldfarm.jobs.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** /job : liste de tous les métiers. */
public class JobsMenu extends Menu {
    protected final Player viewer;
    protected final Map<Integer, Job> slots = new HashMap<>();

    public JobsMenu(JobsPlugin plugin, Player viewer) {
        this(plugin, viewer, "&8Métiers");
    }

    protected JobsMenu(JobsPlugin plugin, Player viewer, String title) {
        super(plugin, 45, title);
        this.viewer = viewer;
    }

    protected static int[] layout(int n) {
        if (n <= 7) {
            int[] s = new int[n];
            int start = 10 + (7 - n) / 2;
            for (int i = 0; i < n; i++) s[i] = start + i;
            return s;
        }
        int[] row = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
        int[] s = new int[Math.min(n, row.length)];
        System.arraycopy(row, 0, s, 0, s.length);
        return s;
    }

    @Override
    protected void build() {
        fillBorder(Material.BLACK_STAINED_GLASS_PANE);
        slots.clear();
        List<Job> list = jobsToShow();
        int[] pos = layout(list.size());
        for (int i = 0; i < pos.length; i++) {
            slots.put(pos[i], list.get(i));
            inv.setItem(pos[i], jobItem(list.get(i)));
        }
        inv.setItem(40, footer());
        inv.setItem(36, Util.item(Material.BARRIER, "&cFermer", List.of()));
    }

    protected List<Job> jobsToShow() {
        return plugin.jobs().enabledJobs();
    }

    protected org.bukkit.inventory.ItemStack footer() {
        int max = plugin.jobs().maxJobs(viewer);
        int cur = plugin.jobs().selected(viewer.getUniqueId()).size();
        return Util.item(Material.BOOK, "&eTes métiers : &f" + cur + "&7/&f" + max,
                List.of("&7Les boosts de tes métiers sélectionnés", "&7se cumulent entre eux et avec ton niveau."));
    }

    protected org.bukkit.inventory.ItemStack jobItem(Job j) {
        JobManager jm = plugin.jobs();
        Profile pr = jm.profile(viewer.getUniqueId());
        boolean sel = pr.jobs.contains(j.id);
        int r = jm.rankOf(viewer.getUniqueId(), j);
        Tier t = j.tier(r);
        List<String> lore = new ArrayList<>();
        for (String d : j.description) lore.add(d);
        lore.add("");
        lore.add(sel ? "&a✔ Sélectionné" : "&7✘ Non sélectionné");
        lore.add("&7Rang : &e" + t.name);
        lore.addAll(progress(j, pr, r));
        lore.add("&7Boost d'XP : &a" + Util.pct(t.boostXp) + " &8(" + scopeHint(j) + ")");
        lore.add("&7Boost de vente : &a" + Util.pct(t.boostSell));
        lore.add("");
        lore.addAll(clickHelp(sel));
        return Util.item(j.icon, j.name, lore, sel);
    }

    protected List<String> clickHelp(boolean selected) {
        return List.of(selected ? "&eClic gauche : &7quitter le métier" : "&eClic gauche : &7rejoindre le métier",
                "&eClic droit : &7voir les rangs");
    }

    static List<String> progress(Job j, Profile pr, int r) {
        double xp = pr.xp(j.id);
        if (r + 1 >= j.tiers.size()) return List.of("&7XP : &f" + Util.fmt(xp) + " &6(rang maximum)");
        Tier next = j.tiers.get(r + 1);
        double base = j.tiers.get(r).xpRequired;
        double ratio = next.xpRequired - base <= 0 ? 1 : (xp - base) / (next.xpRequired - base);
        return List.of("&7XP : &f" + Util.fmt(xp) + "&7/&f" + Util.fmt(next.xpRequired),
                Util.bar(ratio, 20));
    }

    static String scopeHint(Job j) {
        List<String> parts = new ArrayList<>();
        if (!j.scopeXpBlocks.isEmpty()) parts.add("blocs");
        if (!j.scopeXpEntities.isEmpty()) parts.add("mobs");
        if (j.scopeXpFishing) parts.add("pêche");
        return parts.isEmpty() ? "aucune source" : String.join(", ", parts);
    }

    @Override
    public void click(Player p, int slot, ClickType type) {
        if (slot == 36) {
            p.closeInventory();
            return;
        }
        Job j = slots.get(slot);
        if (j == null) return;
        if (type.isRightClick()) {
            new JobDetailMenu(plugin, p, j).open(p);
            return;
        }
        JobManager jm = plugin.jobs();
        boolean sel = jm.profile(p.getUniqueId()).jobs.contains(j.id);
        String err = sel ? jm.leave(p, j) : jm.join(p, j);
        if (err != null) {
            plugin.msg(p, err);
        } else {
            plugin.msg(p, sel ? "&7Tu as quitté &r" + j.name + "&7 (ta progression est conservée)." : "&aTu as rejoint &r" + j.name + "&a !");
        }
        open(p);
    }
}
