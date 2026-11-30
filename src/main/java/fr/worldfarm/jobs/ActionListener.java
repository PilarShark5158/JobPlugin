package fr.worldfarm.jobs;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Détecte les actions qui donnent de l'XP de métier. */
public final class ActionListener implements Listener {
    private static final Set<Material> MATURE_CROPS = EnumSet.of(
            Material.WHEAT, Material.CARROTS, Material.POTATOES, Material.BEETROOTS, Material.NETHER_WART,
            Material.COCOA, Material.SWEET_BERRY_BUSH, Material.TORCHFLOWER_CROP, Material.PITCHER_CROP);

    private final JobsPlugin plugin;
    private final NamespacedKey spawnerKey;
    /** Blocs posés par des joueurs (en mémoire, borné). */
    private final Set<String> placed = Collections.newSetFromMap(new LinkedHashMap<String, Boolean>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
            return size() > 200_000;
        }
    });

    public ActionListener(JobsPlugin plugin) {
        this.plugin = plugin;
        this.spawnerKey = new NamespacedKey(plugin, "spawner");
    }

    private static String key(Block b) {
        return b.getWorld().getUID() + ":" + b.getX() + "," + b.getY() + "," + b.getZ();
    }

    private boolean skip(Player p) {
        return plugin.getConfig().getBoolean("anti-abuse.ignore-creative", true) && p.getGameMode() == GameMode.CREATIVE;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (plugin.getConfig().getBoolean("anti-abuse.placed-blocks", true)) placed.add(key(e.getBlockPlaced()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        Block b = e.getBlock();
        Material m = b.getType();
        boolean wasPlaced = placed.remove(key(b));
        if (skip(p)) return;

        if (MATURE_CROPS.contains(m)) {
            if (!(b.getBlockData() instanceof Ageable a) || a.getAge() < a.getMaximumAge()) return;
        } else if (wasPlaced) {
            return;
        }
        for (Job j : plugin.jobs().selected(p.getUniqueId())) {
            double xp = Job.lookup(j.blockXp, m.name());
            if (xp > 0) plugin.jobs().addXp(p, j, xp);
        }
    }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent e) {
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER
                && plugin.getConfig().getBoolean("anti-abuse.ignore-spawner-mobs", true)) {
            e.getEntity().getPersistentDataContainer().set(spawnerKey, PersistentDataType.BYTE, (byte) 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead instanceof Player || dead instanceof ArmorStand) return;
        Player killer = dead.getKiller();
        if (killer == null || skip(killer)) return;
        if (dead.getPersistentDataContainer().has(spawnerKey, PersistentDataType.BYTE)) return;
        for (Job j : plugin.jobs().selected(killer.getUniqueId())) {
            double xp = Job.lookup(j.entityXp, dead.getType().name());
            if (xp > 0) plugin.jobs().addXp(killer, j, xp);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        Player p = e.getPlayer();
        if (skip(p)) return;
        Entity caught = e.getCaught();
        if (!(caught instanceof Item item)) return;
        String name = item.getItemStack().getType().name();
        for (Job j : plugin.jobs().selected(p.getUniqueId())) {
            double xp = Job.lookup(j.fishXp, name);
            if (xp > 0) plugin.jobs().addXp(p, j, xp);
        }
    }
}
