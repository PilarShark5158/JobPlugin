package fr.worldfarm.jobs.gui;

import fr.worldfarm.jobs.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Édition d'un métier : activation, nom, icône, liste des rangs. */
public final class AdminJobMenu extends Menu {
    private static final int[] TIER_SLOTS = {19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
    private final Job job;

    public AdminJobMenu(JobsPlugin plugin, Job job) {
        super(plugin, 54, "&4Admin &8- " + JobManager.strip(job.name));
        this.job = job;
    }

    @Override
    protected void build() {
        fillBorder(Material.BLACK_STAINED_GLASS_PANE);
        inv.setItem(4, Util.item(job.icon, job.name, List.of("&8id : " + job.id), job.enabled));
        inv.setItem(10, job.enabled
                ? Util.item(Material.LIME_DYE, "&aMétier activé", List.of("&7Clique pour désactiver"))
                : Util.item(Material.RED_DYE, "&cMétier désactivé", List.of("&7Clique pour activer")));
        inv.setItem(11, Util.item(Material.NAME_TAG, "&eRenommer", List.of("&7Actuel : &r" + job.name, "&8Codes couleur : &&")));
        inv.setItem(12, Util.item(Material.ITEM_FRAME, "&eChanger l'icône", List.of("&7Tiens un objet en main puis clique.", "&7Actuelle : &f" + job.icon.name())));
        inv.setItem(14, Util.item(Material.WRITABLE_BOOK, "&eSources d'XP & boosts",
                List.of("&7XP blocs : &f" + job.blockXp.size() + " règle(s)", "&7XP mobs : &f" + job.entityXp.size() + " règle(s)",
                        "&7XP pêche : &f" + job.fishXp.size() + " règle(s)", "",
                        "&8Modifiable via /jobadmin source", "&8ou dans jobs.yml (puis /jobadmin reload)")));
        for (int i = 0; i < job.tiers.size() && i < TIER_SLOTS.length; i++) {
            Tier t = job.tiers.get(i);
            List<String> lore = new ArrayList<>();
            lore.add("&7XP requise : &f" + Util.fmt(t.xpRequired));
            lore.add("&7Coût : &f" + Util.fmt(t.costMoney) + " $ &7/ &f" + Util.fmt(t.costGems) + " gemmes");
            lore.add("&7Niveau requis : &f" + t.requiredLevel);
            lore.add("&7Boost XP : &a" + Util.pct(t.boostXp) + " &7- Vente : &a" + Util.pct(t.boostSell));
            lore.add("&7Récompenses : &f" + Util.fmt(t.rewardMoney) + " $ &7/ &f" + Util.fmt(t.rewardGems) + " gemmes &7/ &f" + t.rewardCommands.size() + " cmd");
            lore.add("");
            lore.add("&eClique pour modifier");
            ItemStack it = Util.item(Material.CYAN_CONCRETE, "&b" + t.name, lore);
            it.setAmount(i + 1);
            inv.setItem(TIER_SLOTS[i], it);
        }
        inv.setItem(48, Util.item(Material.EMERALD, "&aAjouter un rang", List.of("&7Copie le dernier rang (XP et coût x2).")));
        inv.setItem(50, Util.item(Material.REDSTONE, "&cSupprimer le dernier rang", List.of("&7Minimum 1 rang.")));
        inv.setItem(45, Util.item(Material.ARROW, "&eRetour", List.of()));
    }

    @Override
    public void click(Player p, int slot, ClickType type) {
        switch (slot) {
            case 45 -> {
                new AdminJobsMenu(plugin, p).open(p);
                return;
            }
            case 10 -> {
                job.enabled = !job.enabled;
                plugin.jobs().saveJobs();
                open(p);
                return;
            }
            case 11 -> {
                plugin.prompt(p, "Nouveau nom (codes couleur & acceptés) :", s -> {
                    if (!s.equalsIgnoreCase("annuler") && !s.equalsIgnoreCase("cancel") && !s.isBlank()) {
                        job.name = s;
                        plugin.jobs().saveJobs();
                    }
                    new AdminJobMenu(plugin, job).open(p);
                });
                return;
            }
            case 12 -> {
                Material held = p.getInventory().getItemInMainHand().getType();
                if (held.isAir()) {
                    plugin.msg(p, "&cTiens un objet en main.");
                } else {
                    job.icon = held;
                    plugin.jobs().saveJobs();
                }
                open(p);
                return;
            }
            case 48 -> {
                if (job.tiers.size() >= TIER_SLOTS.length) {
                    plugin.msg(p, "&cMaximum " + TIER_SLOTS.length + " rangs.");
                } else {
                    Tier last = job.tiers.get(job.tiers.size() - 1);
                    Tier n = last.copy(JobManager.strip(job.name) + " " + Util.roman(job.tiers.size() + 1));
                    n.xpRequired = Math.max(1000, last.xpRequired * 2);
                    n.costMoney = Math.max(1000, last.costMoney * 2);
                    n.requiredLevel = last.requiredLevel + 5;
                    n.boostXp = last.boostXp + 5;
                    n.boostSell = last.boostSell + 5;
                    job.tiers.add(n);
                    plugin.jobs().saveJobs();
                }
                open(p);
                return;
            }
            case 50 -> {
                if (job.tiers.size() <= 1) {
                    plugin.msg(p, "&cIl faut au moins un rang.");
                } else {
                    job.tiers.remove(job.tiers.size() - 1);
                    plugin.jobs().saveJobs();
                }
                open(p);
                return;
            }
            default -> {
            }
        }
        for (int i = 0; i < TIER_SLOTS.length && i < job.tiers.size(); i++) {
            if (TIER_SLOTS[i] == slot) {
                new AdminTierMenu(plugin, job, i).open(p);
                return;
            }
        }
    }
}
