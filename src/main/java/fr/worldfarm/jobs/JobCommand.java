package fr.worldfarm.jobs;

import fr.worldfarm.jobs.gui.JobsMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class JobCommand implements CommandExecutor, TabCompleter {
    private final JobsPlugin plugin;

    public JobCommand(JobsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Commande réservée aux joueurs.");
            return true;
        }
        JobManager jm = plugin.jobs();
        if (args.length == 0) {
            new JobsMenu(plugin, p).open(p);
            return true;
        }
        String sub = args[0].toLowerCase();
        if (sub.equals("list")) {
            plugin.msg(p, "&7Métiers disponibles :");
            for (Job j : jm.enabledJobs()) {
                boolean sel = jm.profile(p.getUniqueId()).jobs.contains(j.id);
                p.sendMessage(Util.c(" " + (sel ? "&a✔ " : "&8- ") + j.name + " &8(" + j.id + ") &7rang &e" + jm.currentTier(p.getUniqueId(), j).name));
            }
            return true;
        }
        if ((sub.equals("join") || sub.equals("leave")) && args.length >= 2) {
            Job j = jm.get(args[1]);
            if (j == null || !j.enabled) {
                plugin.msg(p, "&cMétier introuvable.");
                return true;
            }
            String err = sub.equals("join") ? jm.join(p, j) : jm.leave(p, j);
            if (err != null) plugin.msg(p, err);
            else plugin.msg(p, sub.equals("join") ? "&aTu as rejoint &r" + j.name + "&a !" : "&7Tu as quitté &r" + j.name + "&7.");
            return true;
        }
        plugin.msg(p, "&7Usage : &f/job &7| &f/job list &7| &f/job join <métier> &7| &f/job leave <métier>");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("list", "join", "leave")) if (s.startsWith(args[0].toLowerCase())) out.add(s);
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("join") || args[0].equalsIgnoreCase("leave"))) {
            for (Job j : plugin.jobs().enabledJobs()) if (j.id.startsWith(args[1].toLowerCase())) out.add(j.id);
        }
        return out;
    }
}
