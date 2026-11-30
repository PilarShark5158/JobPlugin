package fr.worldfarm.jobs;

import fr.worldfarm.jobs.gui.AdminJobsMenu;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class JobAdminCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBS = List.of("reload", "create", "delete", "xp", "rank", "reset", "source", "maxjobs", "help");
    private final JobsPlugin plugin;

    public JobAdminCommand(JobsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!s.hasPermission("worldfarm.jobs.admin")) {
            plugin.msg(s, "&cPermission manquante.");
            return true;
        }
        JobManager jm = plugin.jobs();
        if (a.length == 0) {
            if (s instanceof Player p) new AdminJobsMenu(plugin, p).open(p);
            else help(s);
            return true;
        }
        switch (a[0].toLowerCase()) {
            case "reload" -> {
                jm.saveData(false);
                jm.load();
                plugin.msg(s, "&aConfiguration et métiers rechargés.");
            }
            case "create" -> {
                if (a.length < 2) {
                    plugin.msg(s, "&cUsage : /jobadmin create <id>");
                } else if (jm.get(a[1]) != null) {
                    plugin.msg(s, "&cCe métier existe déjà.");
                } else {
                    jm.create(a[1]);
                    plugin.msg(s, "&aMétier &f" + a[1].toLowerCase() + " &acréé. Configure-le dans &e/jobadmin&a.");
                }
            }
            case "delete" -> {
                Job j = a.length >= 2 ? jm.get(a[1]) : null;
                if (j == null) {
                    plugin.msg(s, "&cUsage : /jobadmin delete <id>");
                } else {
                    jm.delete(j.id);
                    plugin.msg(s, "&aMétier supprimé.");
                }
            }
            case "maxjobs" -> {
                Double n = a.length >= 2 ? Util.parseDouble(a[1]) : null;
                if (n == null || n < 1) {
                    plugin.msg(s, "&cUsage : /jobadmin maxjobs <nombre>");
                } else {
                    plugin.getConfig().set("max-jobs", (int) Math.round(n));
                    plugin.saveConfig();
                    plugin.msg(s, "&aNombre de métiers par défaut : &f" + (int) Math.round(n));
                }
            }
            case "xp" -> xp(s, a);
            case "rank" -> rank(s, a);
            case "reset" -> reset(s, a);
            case "source" -> source(s, a);
            default -> help(s);
        }
        return true;
    }

    private OfflinePlayer target(CommandSender s, String name) {
        OfflinePlayer op = Bukkit.getOfflinePlayerIfCached(name);
        if (op == null) {
            Player online = Bukkit.getPlayerExact(name);
            if (online != null) return online;
            plugin.msg(s, "&cJoueur inconnu : " + name);
        }
        return op;
    }

    // /jobadmin xp <joueur> <job> <add|set|remove> <n>
    private void xp(CommandSender s, String[] a) {
        if (a.length < 5) {
            plugin.msg(s, "&cUsage : /jobadmin xp <joueur> <métier> <add|set|remove> <nombre>");
            return;
        }
        OfflinePlayer t = target(s, a[1]);
        Job j = plugin.jobs().get(a[2]);
        Double n = Util.parseDouble(a[4]);
        if (t == null) return;
        if (j == null || n == null) {
            plugin.msg(s, "&cMétier ou nombre invalide.");
            return;
        }
        double cur = plugin.jobs().profile(t.getUniqueId()).xp(j.id);
        double v = switch (a[3].toLowerCase()) {
            case "add" -> cur + n;
            case "remove" -> cur - n;
            case "set" -> n;
            default -> Double.NaN;
        };
        if (Double.isNaN(v)) {
            plugin.msg(s, "&cAction : add, set ou remove.");
            return;
        }
        plugin.jobs().setXp(t.getUniqueId(), j, v);
        plugin.msg(s, "&aXP de &f" + t.getName() + " &adans &r" + j.name + " &a: &f" + Util.fmt(Math.max(0, v)));
    }

    // /jobadmin rank <joueur> <job> <numéro (1 = rang I)>
    private void rank(CommandSender s, String[] a) {
        if (a.length < 4) {
            plugin.msg(s, "&cUsage : /jobadmin rank <joueur> <métier> <rang>");
            return;
        }
        OfflinePlayer t = target(s, a[1]);
        Job j = plugin.jobs().get(a[2]);
        Double n = Util.parseDouble(a[3]);
        if (t == null) return;
        if (j == null || n == null || n < 1) {
            plugin.msg(s, "&cMétier ou rang invalide.");
            return;
        }
        plugin.jobs().setRank(t.getUniqueId(), j, (int) Math.round(n) - 1);
        plugin.msg(s, "&aRang de &f" + t.getName() + " &adans &r" + j.name + " &a: &e" + plugin.jobs().currentTier(t.getUniqueId(), j).name);
    }

    private void reset(CommandSender s, String[] a) {
        if (a.length < 2) {
            plugin.msg(s, "&cUsage : /jobadmin reset <joueur> [métier]");
            return;
        }
        OfflinePlayer t = target(s, a[1]);
        if (t == null) return;
        Job j = a.length >= 3 ? plugin.jobs().get(a[2]) : null;
        if (a.length >= 3 && j == null) {
            plugin.msg(s, "&cMétier introuvable.");
            return;
        }
        plugin.jobs().reset(t.getUniqueId(), j);
        plugin.msg(s, "&aProgression réinitialisée pour &f" + t.getName() + "&a.");
    }

    // /jobadmin source <job> <blocks|entities|fishing> <clé|default> <xp|remove>
    private void source(CommandSender s, String[] a) {
        if (a.length < 5) {
            plugin.msg(s, "&cUsage : /jobadmin source <métier> <blocks|entities|fishing> <MATERIAL|ENTITY|*_JOKER|default> <xp|remove>");
            return;
        }
        Job j = plugin.jobs().get(a[1]);
        if (j == null) {
            plugin.msg(s, "&cMétier introuvable.");
            return;
        }
        Map<String, Double> map = switch (a[2].toLowerCase()) {
            case "blocks" -> j.blockXp;
            case "entities" -> j.entityXp;
            case "fishing" -> j.fishXp;
            default -> null;
        };
        if (map == null) {
            plugin.msg(s, "&cType : blocks, entities ou fishing.");
            return;
        }
        String key = a[3].equalsIgnoreCase("default") ? "default" : a[3].toUpperCase();
        if (a[4].equalsIgnoreCase("remove")) {
            map.remove(key);
        } else {
            Double v = Util.parseDouble(a[4]);
            if (v == null || v < 0) {
                plugin.msg(s, "&cValeur invalide.");
                return;
            }
            map.put(key, v);
        }
        plugin.jobs().saveJobs();
        plugin.msg(s, "&aSource d'XP mise à jour.");
    }

    private void help(CommandSender s) {
        plugin.msg(s, "&7Commandes /jobadmin :");
        String[] lines = {
                "&f/jobadmin &7- menu d'administration (joueur)",
                "&f/jobadmin reload &7- recharge config + jobs.yml",
                "&f/jobadmin create|delete <id> &7- crée / supprime un métier",
                "&f/jobadmin xp <joueur> <métier> <add|set|remove> <n>",
                "&f/jobadmin rank <joueur> <métier> <rang>",
                "&f/jobadmin reset <joueur> [métier]",
                "&f/jobadmin source <métier> <blocks|entities|fishing> <clé> <xp|remove>",
                "&f/jobadmin maxjobs <n> &7- métiers sélectionnables par défaut"
        };
        for (String l : lines) s.sendMessage(Util.c(" " + l));
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] a) {
        List<String> out = new ArrayList<>();
        if (!s.hasPermission("worldfarm.jobs.admin")) return out;
        if (a.length == 1) {
            for (String x : SUBS) if (x.startsWith(a[0].toLowerCase())) out.add(x);
            return out;
        }
        String sub = a[0].toLowerCase();
        boolean player = a.length == 2 && (sub.equals("xp") || sub.equals("rank") || sub.equals("reset"));
        if (player) {
            for (Player p : Bukkit.getOnlinePlayers()) if (p.getName().toLowerCase().startsWith(a[1].toLowerCase())) out.add(p.getName());
            return out;
        }
        boolean jobArg = (a.length == 3 && (sub.equals("xp") || sub.equals("rank") || sub.equals("reset")))
                || (a.length == 2 && (sub.equals("delete") || sub.equals("source")));
        if (jobArg) {
            for (Job j : plugin.jobs().all()) if (j.id.startsWith(a[a.length - 1].toLowerCase())) out.add(j.id);
        } else if (sub.equals("xp") && a.length == 4) {
            out.addAll(List.of("add", "set", "remove"));
        } else if (sub.equals("source") && a.length == 3) {
            out.addAll(List.of("blocks", "entities", "fishing"));
        }
        return out;
    }
}
