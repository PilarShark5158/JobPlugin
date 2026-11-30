package fr.worldfarm.jobs.gui;

import fr.worldfarm.jobs.*;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Édition d'un rang : prérequis, boosts et récompenses. Chaque clic ouvre une saisie dans le chat. */
public final class AdminTierMenu extends Menu {
    private final Job job;
    private final int index;
    private final Tier tier;

    public AdminTierMenu(JobsPlugin plugin, Job job, int index) {
        super(plugin, 45, "&4Admin &8- " + JobManager.strip(job.tiers.get(index).name));
        this.job = job;
        this.index = index;
        this.tier = job.tiers.get(index);
    }

    @Override
    protected void build() {
        fillBorder(Material.BLACK_STAINED_GLASS_PANE);
        inv.setItem(4, Util.item(Material.NAME_TAG, "&b" + tier.name, List.of("&7Rang &f" + (index + 1) + "&7/&f" + job.tiers.size(), "&eClique pour renommer")));

        inv.setItem(10, field(Material.EXPERIENCE_BOTTLE, "XP de métier requise", Util.fmt(tier.xpRequired), index == 0 ? "&8(rang I : toujours 0)" : null));
        inv.setItem(11, field(Material.GOLD_INGOT, "Coût en argent", Util.fmt(tier.costMoney) + " $", null));
        inv.setItem(12, field(Material.DIAMOND, "Coût en gemmes", Util.fmt(tier.costGems), null));
        inv.setItem(13, field(Material.ENCHANTING_TABLE, "Niveau joueur requis", String.valueOf(tier.requiredLevel), "&8(nécessite le level provider, voir README)"));
        inv.setItem(14, field(Material.PAPER, "Permission requise", tier.permission == null || tier.permission.isBlank() ? "aucune" : tier.permission, "&8(tape 'aucune' pour retirer)"));

        List<String> il = new ArrayList<>();
        if (tier.items.isEmpty()) il.add("&7Actuel : &faucun");
        tier.items.forEach((m, n) -> il.add(" &8- &f" + n + " " + m.name().toLowerCase().replace('_', ' ')));
        il.add("");
        il.add("&eClic gauche : &7ajouter l'objet tenu en main (quantité tenue)");
        il.add("&eClic droit : &7tout retirer");
        inv.setItem(15, Util.item(Material.CHEST, "&6Objets requis", il));

        inv.setItem(19, field(Material.BEACON, "Boost d'XP de niveau", Util.pct(tier.boostXp), "&8(total à ce rang)"));
        inv.setItem(20, field(Material.EMERALD, "Boost de vente", Util.pct(tier.boostSell), "&8(total à ce rang)"));

        inv.setItem(22, field(Material.GOLD_BLOCK, "Récompense : argent", Util.fmt(tier.rewardMoney) + " $", null));
        inv.setItem(23, field(Material.DIAMOND_BLOCK, "Récompense : gemmes", Util.fmt(tier.rewardGems), null));
        List<String> cl = new ArrayList<>();
        if (tier.rewardCommands.isEmpty()) cl.add("&7Actuel : &faucune");
        for (String c : tier.rewardCommands) cl.add(" &8- &f/" + c);
        cl.add("");
        cl.add("&8{player} = nom du joueur");
        cl.add("&eClic gauche : &7ajouter une commande");
        cl.add("&eClic droit : &7tout retirer");
        inv.setItem(24, Util.item(Material.COMMAND_BLOCK, "&6Récompense : commandes", cl));

        inv.setItem(39, index > 0 ? Util.item(Material.SPECTRAL_ARROW, "&eRang précédent", List.of()) : Util.item(Material.BLACK_STAINED_GLASS_PANE, " ", List.of()));
        inv.setItem(40, Util.item(Material.ARROW, "&eRetour", List.of()));
        inv.setItem(41, index + 1 < job.tiers.size() ? Util.item(Material.SPECTRAL_ARROW, "&eRang suivant", List.of()) : Util.item(Material.BLACK_STAINED_GLASS_PANE, " ", List.of()));
    }

    private ItemStack field(Material m, String label, String value, String extra) {
        List<String> lore = new ArrayList<>();
        lore.add("&7Actuel : &f" + value);
        if (extra != null) lore.add(extra);
        lore.add("");
        lore.add("&eClique pour modifier");
        return Util.item(m, "&6" + label, lore);
    }

    private void reopen(Player p) {
        new AdminTierMenu(plugin, job, index).open(p);
    }

    private void askNumber(Player p, String question, Consumer<Double> apply) {
        plugin.prompt(p, question, s -> {
            if (!s.equalsIgnoreCase("annuler") && !s.equalsIgnoreCase("cancel")) {
                Double d = Util.parseDouble(s);
                if (d == null || d < 0) {
                    plugin.msg(p, "&cValeur invalide (nombre positif attendu).");
                } else {
                    apply.accept(d);
                    plugin.jobs().saveJobs();
                    plugin.msg(p, "&aModifié.");
                }
            }
            reopen(p);
        });
    }

    @Override
    public void click(Player p, int slot, ClickType type) {
        switch (slot) {
            case 4 -> plugin.prompt(p, "Nouveau nom du rang (codes couleur & acceptés) :", s -> {
                if (!s.equalsIgnoreCase("annuler") && !s.equalsIgnoreCase("cancel") && !s.isBlank()) {
                    tier.name = s;
                    plugin.jobs().saveJobs();
                }
                reopen(p);
            });
            case 10 -> {
                if (index == 0) {
                    plugin.msg(p, "&cLe rang I n'a pas de prérequis d'XP.");
                    reopen(p);
                } else askNumber(p, "XP de métier requise :", d -> tier.xpRequired = d);
            }
            case 11 -> askNumber(p, "Coût en argent :", d -> tier.costMoney = Math.round(d));
            case 12 -> askNumber(p, "Coût en gemmes :", d -> tier.costGems = Math.round(d));
            case 13 -> askNumber(p, "Niveau joueur requis (0 = aucun) :", d -> tier.requiredLevel = (int) Math.round(d));
            case 14 -> plugin.prompt(p, "Permission requise (ou 'aucune') :", s -> {
                if (!s.equalsIgnoreCase("annuler") && !s.equalsIgnoreCase("cancel")) {
                    tier.permission = s.equalsIgnoreCase("aucune") ? "" : s;
                    plugin.jobs().saveJobs();
                }
                reopen(p);
            });
            case 15 -> {
                if (type.isRightClick()) {
                    tier.items.clear();
                } else {
                    ItemStack held = p.getInventory().getItemInMainHand();
                    if (held.getType().isAir()) plugin.msg(p, "&cTiens l'objet requis en main.");
                    else tier.items.put(held.getType(), held.getAmount());
                }
                plugin.jobs().saveJobs();
                reopen(p);
            }
            case 19 -> askNumber(p, "Boost d'XP de niveau en % (ex : 15) :", d -> tier.boostXp = d);
            case 20 -> askNumber(p, "Boost de vente en % (ex : 15) :", d -> tier.boostSell = d);
            case 22 -> askNumber(p, "Récompense en argent :", d -> tier.rewardMoney = Math.round(d));
            case 23 -> askNumber(p, "Récompense en gemmes :", d -> tier.rewardGems = Math.round(d));
            case 24 -> {
                if (type.isRightClick()) {
                    tier.rewardCommands.clear();
                    plugin.jobs().saveJobs();
                    reopen(p);
                } else {
                    plugin.prompt(p, "Commande console à exécuter (sans /, {player} = joueur) :", s -> {
                        if (!s.equalsIgnoreCase("annuler") && !s.equalsIgnoreCase("cancel") && !s.isBlank()) {
                            tier.rewardCommands.add(s.startsWith("/") ? s.substring(1) : s);
                            plugin.jobs().saveJobs();
                        }
                        reopen(p);
                    });
                }
            }
            case 39 -> {
                if (index > 0) new AdminTierMenu(plugin, job, index - 1).open(p);
            }
            case 40 -> new AdminJobMenu(plugin, job).open(p);
            case 41 -> {
                if (index + 1 < job.tiers.size()) new AdminTierMenu(plugin, job, index + 1).open(p);
            }
            default -> {
            }
        }
    }
}
