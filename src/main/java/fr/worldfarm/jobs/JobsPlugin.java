package fr.worldfarm.jobs;

import fr.worldfarm.jobs.api.JobsAPI;
import fr.worldfarm.jobs.gui.MenuListener;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class JobsPlugin extends JavaPlugin implements Listener {
    private JobManager manager;
    private EcoBridge eco;
    private final Map<UUID, Consumer<String>> prompts = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), "jobs.yml").exists()) saveResource("jobs.yml", false);

        eco = new EcoBridge(this);
        manager = new JobManager(this, eco);
        manager.load();

        getServer().getPluginManager().registerEvents(new ActionListener(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        getServer().getPluginManager().registerEvents(this, this);

        JobCommand jc = new JobCommand(this);
        getCommand("job").setExecutor(jc);
        getCommand("job").setTabCompleter(jc);
        JobAdminCommand ac = new JobAdminCommand(this);
        getCommand("jobadmin").setExecutor(ac);
        getCommand("jobadmin").setTabCompleter(ac);

        getServer().getServicesManager().register(JobsAPI.class, manager, this, ServicePriority.Normal);

        long period = Math.max(1, getConfig().getInt("autosave-minutes", 5)) * 60L * 20L;
        Bukkit.getScheduler().runTaskTimer(this, () -> manager.saveData(true), period, period);
        getLogger().info("WorldFarmJobs activé.");
    }

    @Override
    public void onDisable() {
        if (manager != null) manager.saveData(false);
    }

    public JobManager jobs() {
        return manager;
    }

    public EcoBridge eco() {
        return eco;
    }

    public void msg(CommandSender to, String text) {
        to.sendMessage(Util.c(getConfig().getString("prefix", "&8[&bMétiers&8] &7") + text));
    }

    public void later(Runnable r) {
        Bukkit.getScheduler().runTask(this, r);
    }

    /** Demande une saisie dans le chat. Le joueur tape "annuler" pour abandonner. */
    public void prompt(Player p, String question, Consumer<String> callback) {
        p.closeInventory();
        prompts.put(p.getUniqueId(), callback);
        msg(p, "&e" + question + " &8(tape &cannuler &8pour abandonner)");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Consumer<String> cb = prompts.remove(e.getPlayer().getUniqueId());
        if (cb == null) return;
        e.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(this, () -> {
            if (text.equalsIgnoreCase("annuler") || text.equalsIgnoreCase("cancel")) {
                msg(p, "&7Saisie annulée.");
            }
            cb.accept(text);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        prompts.remove(e.getPlayer().getUniqueId());
    }
}
