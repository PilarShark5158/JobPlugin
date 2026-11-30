package fr.worldfarm.jobs.gui;

import fr.worldfarm.jobs.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** /jobadmin : copie du menu /job, un clic ouvre l'édition du métier. */
public final class AdminJobsMenu extends JobsMenu {

    public AdminJobsMenu(JobsPlugin plugin, Player viewer) {
        super(plugin, viewer, "&4Admin &8- Métiers");
    }

    @Override
    protected List<Job> jobsToShow() {
        return new ArrayList<>(plugin.jobs().all());
    }

    @Override
    protected ItemStack footer() {
        return Util.item(Material.COMMAND_BLOCK, "&cAdministration",
                List.of("&7Clique sur un métier pour modifier ses rangs,", "&7récompenses et prérequis.",
                        "&8/jobadmin create <id> pour créer un métier", "&8/jobadmin source ... pour les sources d'XP"));
    }

    @Override
    protected ItemStack jobItem(Job j) {
        List<String> lore = new ArrayList<>(j.description);
        lore.add("");
        lore.add(j.enabled ? "&a✔ Activé" : "&c✘ Désactivé");
        lore.add("&7Rangs : &f" + j.tiers.size());
        Tier last = j.tiers.get(j.tiers.size() - 1);
        lore.add("&7Boost max : &a" + Util.pct(last.boostXp) + " XP &7/ &a" + Util.pct(last.boostSell) + " vente");
        lore.add("");
        lore.add("&eClique pour modifier");
        return Util.item(j.icon, j.name, lore, j.enabled);
    }

    @Override
    public void click(Player p, int slot, ClickType type) {
        if (slot == 36) {
            p.closeInventory();
            return;
        }
        Job j = slots.get(slot);
        if (j != null) new AdminJobMenu(plugin, j).open(p);
    }
}
