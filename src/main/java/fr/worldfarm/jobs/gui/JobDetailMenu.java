package fr.worldfarm.jobs.gui;

import fr.worldfarm.jobs.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** Détail d'un métier : tous les rangs, avec prérequis et bouton de passage. */
public final class JobDetailMenu extends Menu {
    private static final int[] TIER_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
    private static final Map<UUID, Long> PENDING = new HashMap<>();

    private final Player viewer;
    private final Job job;

    public JobDetailMenu(JobsPlugin plugin, Player viewer, Job job) {
        super(plugin, 54, "&8" + JobManager.strip(job.name) + " - Rangs");
        this.viewer = viewer;
        this.job = job;
    }

    @Override
    protected void build() {
        fillBorder(Material.BLACK_STAINED_GLASS_PANE);
        JobManager jm = plugin.jobs();
        UUID id = viewer.getUniqueId();
        Profile pr = jm.profile(id);
        int cur = jm.rankOf(id, job);
        boolean sel = pr.jobs.contains(job.id);

        List<String> head = new ArrayList<>(job.description);
        head.add("");
        head.add("&7Rang : &e" + job.tier(cur).name);
        head.addAll(JobsMenu.progress(job, pr, cur));
        head.add("&7Boost d'XP : &a" + Util.pct(job.tier(cur).boostXp) + " &8(" + JobsMenu.scopeHint(job) + ")");
        head.add("&7Boost de vente : &a" + Util.pct(job.tier(cur).boostSell));
        inv.setItem(4, Util.item(job.icon, job.name, head, sel));

        for (int i = 0; i < job.tiers.size() && i < TIER_SLOTS.length; i++) {
            inv.setItem(TIER_SLOTS[i], tierItem(i, cur));
        }

        inv.setItem(49, sel
                ? Util.item(Material.RED_DYE, "&cQuitter ce métier", List.of("&7Ta progression est conservée."))
                : Util.item(Material.LIME_DYE, "&aRejoindre ce métier", List.of("&7Métiers : &f" + jm.selected(id).size() + "&7/&f" + jm.maxJobs(viewer))));
        inv.setItem(45, Util.item(Material.ARROW, "&eRetour", List.of()));
    }

    private ItemStack tierItem(int i, int cur) {
        Tier t = job.tiers.get(i);
        List<String> lore = new ArrayList<>();
        lore.add("&7Boost d'XP : &a" + Util.pct(t.boostXp));
        lore.add("&7Boost de vente : &a" + Util.pct(t.boostSell));
        List<String> rewards = rewardLines(t);
        if (!rewards.isEmpty()) {
            lore.add("");
            lore.add("&6Récompenses :");
            rewards.forEach(r -> lore.add(" &8- &f" + r));
        }
        Material mat;
        String name;
        if (i <= cur) {
            mat = Material.LIME_CONCRETE;
            name = "&a✔ " + t.name;
            lore.add("");
            lore.add("&aRang atteint");
        } else if (i == cur + 1) {
            List<JobManager.Req> reqs = plugin.jobs().requirements(viewer, job, i);
            boolean ok = reqs.stream().allMatch(JobManager.Req::ok);
            mat = ok ? Material.ORANGE_CONCRETE : Material.YELLOW_CONCRETE;
            name = "&e➤ " + t.name;
            lore.add("");
            lore.add("&6Prérequis :");
            if (reqs.isEmpty()) lore.add(" &8- &aAucun");
            for (JobManager.Req r : reqs) lore.add(" " + (r.ok() ? "&a✔ " : "&c✘ ") + "&7" + r.label());
            lore.add("");
            lore.add(ok ? "&aClique pour passer à ce rang !" : "&cPrérequis manquants");
        } else {
            mat = Material.GRAY_CONCRETE;
            name = "&7🔒 " + t.name;
            lore.add("");
            lore.add("&6Prérequis :");
            for (String s : staticReqs(t)) lore.add(" &8- &7" + s);
        }
        ItemStack it = Util.item(mat, name, lore, i == cur);
        it.setAmount(Math.min(64, i + 1));
        return it;
    }

    static List<String> rewardLines(Tier t) {
        List<String> r = new ArrayList<>();
        if (t.rewardMoney > 0) r.add(Util.fmt(t.rewardMoney) + " $");
        if (t.rewardGems > 0) r.add(Util.fmt(t.rewardGems) + " gemmes");
        if (!t.rewardCommands.isEmpty()) r.add(t.rewardCommands.size() + " récompense(s) spéciale(s)");
        return r;
    }

    static List<String> staticReqs(Tier t) {
        List<String> r = new ArrayList<>();
        if (t.xpRequired > 0) r.add(Util.fmt(t.xpRequired) + " XP de métier");
        if (t.costMoney > 0) r.add(Util.fmt(t.costMoney) + " $");
        if (t.costGems > 0) r.add(Util.fmt(t.costGems) + " gemmes");
        if (t.requiredLevel > 0) r.add("Niveau " + t.requiredLevel);
        if (t.permission != null && !t.permission.isBlank()) r.add("Permission requise");
        t.items.forEach((m, n) -> r.add(n + " " + m.name().toLowerCase().replace('_', ' ')));
        if (r.isEmpty()) r.add("Aucun");
        return r;
    }

    @Override
    public void click(Player p, int slot, ClickType type) {
        JobManager jm = plugin.jobs();
        if (slot == 45) {
            new JobsMenu(plugin, p).open(p);
            return;
        }
        if (slot == 49) {
            boolean sel = jm.profile(p.getUniqueId()).jobs.contains(job.id);
            String err = sel ? jm.leave(p, job) : jm.join(p, job);
            if (err != null) plugin.msg(p, err);
            open(p);
            return;
        }
        for (int i = 0; i < TIER_SLOTS.length && i < job.tiers.size(); i++) {
            if (TIER_SLOTS[i] != slot) continue;
            int cur = jm.rankOf(p.getUniqueId(), job);
            if (i != cur + 1) return;
            Tier t = job.tiers.get(i);
            boolean costly = t.costMoney > 0 || t.costGems > 0 || !t.items.isEmpty();
            long now = System.currentTimeMillis();
            Long pending = PENDING.get(p.getUniqueId());
            if (costly && (pending == null || now - pending > 10_000)) {
                PENDING.put(p.getUniqueId(), now);
                plugin.msg(p, "&eClique une seconde fois pour confirmer (ça te coûtera des ressources).");
                return;
            }
            PENDING.remove(p.getUniqueId());
            String err = jm.rankUp(p, job);
            if (err != null) plugin.msg(p, err);
            open(p);
            return;
        }
    }
}
