package fr.worldfarm.jobs;

import fr.worldfarm.jobs.api.JobsAPI;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

public final class JobManager implements JobsAPI {
    public record Req(String label, boolean ok) {
    }

    private final JobsPlugin plugin;
    private final EcoBridge eco;
    private final Map<String, Job> jobs = new LinkedHashMap<>();
    private final Map<UUID, Profile> profiles = new HashMap<>();
    private File jobsFile;
    private File dataFile;
    private boolean dirty = false;
    private ToIntFunction<UUID> levelProvider;
    private boolean levelWarned = false;

    public JobManager(JobsPlugin plugin, EcoBridge eco) {
        this.plugin = plugin;
        this.eco = eco;
    }

    // ------------------------------------------------------------------ chargement / sauvegarde

    public void load() {
        plugin.reloadConfig();
        jobsFile = new File(plugin.getDataFolder(), "jobs.yml");
        dataFile = new File(plugin.getDataFolder(), "data.yml");
        jobs.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(jobsFile);
        ConfigurationSection root = y.getConfigurationSection("jobs");
        if (root != null) {
            for (String id : root.getKeys(false)) {
                ConfigurationSection s = root.getConfigurationSection(id);
                if (s != null) jobs.put(id.toLowerCase(), readJob(id.toLowerCase(), s));
            }
        }
        loadData();
        plugin.getLogger().info(jobs.size() + " métier(s) chargé(s).");
    }

    private Job readJob(String id, ConfigurationSection s) {
        Job j = new Job(id);
        j.name = s.getString("name", "&f" + id);
        Material icon = Util.material(s.getString("icon", "STONE"));
        j.icon = icon == null ? Material.STONE : icon;
        j.enabled = s.getBoolean("enabled", true);
        j.description = new ArrayList<>(s.getStringList("description"));
        j.blockXp = readXp(s.getConfigurationSection("xp-sources.blocks"));
        j.entityXp = readXp(s.getConfigurationSection("xp-sources.entities"));
        j.fishXp = readXp(s.getConfigurationSection("xp-sources.fishing"));
        j.scopeXpBlocks = new ArrayList<>(s.getStringList("boost-scope.xp-blocks"));
        j.scopeXpEntities = new ArrayList<>(s.getStringList("boost-scope.xp-entities"));
        j.scopeXpFishing = s.getBoolean("boost-scope.xp-fishing", false);
        j.scopeSell = new ArrayList<>(s.getStringList("boost-scope.sell-items"));

        ConfigurationSection ts = s.getConfigurationSection("tiers");
        if (ts != null) {
            List<String> keys = new ArrayList<>(ts.getKeys(false));
            keys.sort(Comparator.comparingInt((String k) -> {
                try {
                    return Integer.parseInt(k);
                } catch (NumberFormatException e) {
                    return 999;
                }
            }));
            for (String k : keys) {
                ConfigurationSection t = ts.getConfigurationSection(k);
                if (t != null) j.tiers.add(readTier(t, j.name, j.tiers.size() + 1));
            }
        }
        if (j.tiers.isEmpty()) j.tiers.add(new Tier(stripColor(j.name) + " I"));
        j.tiers.get(0).xpRequired = 0;
        return j;
    }

    private Tier readTier(ConfigurationSection t, String jobName, int number) {
        Tier r = new Tier(t.getString("name", stripColor(jobName) + " " + Util.roman(number)));
        r.xpRequired = t.getDouble("xp-required", 0);
        r.costMoney = t.getLong("cost-money", 0);
        r.costGems = t.getLong("cost-gems", 0);
        r.requiredLevel = t.getInt("required-level", 0);
        r.permission = t.getString("permission", "");
        ConfigurationSection it = t.getConfigurationSection("items");
        if (it != null) {
            for (String k : it.getKeys(false)) {
                Material m = Util.material(k);
                if (m != null && it.getInt(k) > 0) r.items.put(m, it.getInt(k));
            }
        }
        r.boostXp = t.getDouble("boost-xp", 0);
        r.boostSell = t.getDouble("boost-sell", 0);
        r.rewardMoney = t.getLong("reward-money", 0);
        r.rewardGems = t.getLong("reward-gems", 0);
        r.rewardCommands = new ArrayList<>(t.getStringList("reward-commands"));
        return r;
    }

    private Map<String, Double> readXp(ConfigurationSection s) {
        Map<String, Double> m = new LinkedHashMap<>();
        if (s != null) for (String k : s.getKeys(false)) m.put(k, s.getDouble(k));
        return m;
    }

    public void saveJobs() {
        YamlConfiguration y = new YamlConfiguration();
        for (Job j : jobs.values()) {
            String b = "jobs." + j.id + ".";
            y.set(b + "name", j.name);
            y.set(b + "icon", j.icon.name());
            y.set(b + "enabled", j.enabled);
            y.set(b + "description", j.description);
            y.createSection(b + "xp-sources.blocks", j.blockXp);
            y.createSection(b + "xp-sources.entities", j.entityXp);
            y.createSection(b + "xp-sources.fishing", j.fishXp);
            y.set(b + "boost-scope.xp-blocks", j.scopeXpBlocks);
            y.set(b + "boost-scope.xp-entities", j.scopeXpEntities);
            y.set(b + "boost-scope.xp-fishing", j.scopeXpFishing);
            y.set(b + "boost-scope.sell-items", j.scopeSell);
            for (int i = 0; i < j.tiers.size(); i++) {
                Tier t = j.tiers.get(i);
                String tb = b + "tiers." + (i + 1) + ".";
                y.set(tb + "name", t.name);
                y.set(tb + "xp-required", t.xpRequired);
                y.set(tb + "cost-money", t.costMoney);
                y.set(tb + "cost-gems", t.costGems);
                y.set(tb + "required-level", t.requiredLevel);
                y.set(tb + "permission", t.permission);
                Map<String, Object> items = new LinkedHashMap<>();
                t.items.forEach((m, n) -> items.put(m.name(), n));
                y.createSection(tb + "items", items);
                y.set(tb + "boost-xp", t.boostXp);
                y.set(tb + "boost-sell", t.boostSell);
                y.set(tb + "reward-money", t.rewardMoney);
                y.set(tb + "reward-gems", t.rewardGems);
                y.set(tb + "reward-commands", t.rewardCommands);
            }
        }
        try {
            y.save(jobsFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Sauvegarde de jobs.yml impossible : " + e.getMessage());
        }
    }

    private void loadData() {
        profiles.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection root = y.getConfigurationSection("players");
        if (root == null) return;
        for (String key : root.getKeys(false)) {
            UUID id;
            try {
                id = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                continue;
            }
            ConfigurationSection s = root.getConfigurationSection(key);
            if (s == null) continue;
            Profile p = new Profile();
            p.jobs.addAll(s.getStringList("jobs"));
            ConfigurationSection xp = s.getConfigurationSection("xp");
            if (xp != null) for (String k : xp.getKeys(false)) p.xp.put(k, xp.getDouble(k));
            ConfigurationSection rk = s.getConfigurationSection("rank");
            if (rk != null) for (String k : rk.getKeys(false)) p.rank.put(k, rk.getInt(k));
            profiles.put(id, p);
        }
    }

    /** Sauvegarde les données joueurs. async=true : écriture disque hors du thread principal. */
    public void saveData(boolean async) {
        if (!dirty && async) return;
        dirty = false;
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Profile> e : profiles.entrySet()) {
            String b = "players." + e.getKey() + ".";
            Profile p = e.getValue();
            y.set(b + "jobs", new ArrayList<>(p.jobs));
            p.xp.forEach((k, v) -> y.set(b + "xp." + k, v));
            p.rank.forEach((k, v) -> y.set(b + "rank." + k, v));
        }
        String out = y.saveToString();
        Runnable write = () -> {
            try {
                Files.writeString(dataFile.toPath(), out, StandardCharsets.UTF_8);
            } catch (IOException ex) {
                plugin.getLogger().severe("Sauvegarde de data.yml impossible : " + ex.getMessage());
            }
        };
        if (async) Bukkit.getScheduler().runTaskAsynchronously(plugin, write);
        else write.run();
    }

    // ------------------------------------------------------------------ accès

    public Collection<Job> all() {
        return jobs.values();
    }

    public List<Job> enabledJobs() {
        return jobs.values().stream().filter(j -> j.enabled).toList();
    }

    public Job get(String id) {
        return id == null ? null : jobs.get(id.toLowerCase());
    }

    public Job create(String id) {
        Job j = new Job(id.toLowerCase());
        j.name = "&f" + id;
        j.tiers.add(new Tier(id + " I"));
        jobs.put(j.id, j);
        saveJobs();
        return j;
    }

    public void delete(String id) {
        jobs.remove(id.toLowerCase());
        saveJobs();
    }

    public Profile profile(UUID id) {
        return profiles.computeIfAbsent(id, k -> new Profile());
    }

    public List<Job> selected(UUID id) {
        Profile p = profiles.get(id);
        if (p == null) return List.of();
        List<Job> out = new ArrayList<>();
        for (String s : p.jobs) {
            Job j = jobs.get(s);
            if (j != null && j.enabled) out.add(j);
        }
        return out;
    }

    public int maxJobs(Player p) {
        int def = plugin.getConfig().getInt("max-jobs", 2);
        for (int i = 20; i > def; i--) if (p.hasPermission("worldfarm.jobs.max." + i)) return i;
        return def;
    }

    public int rankOf(UUID id, Job j) {
        Profile p = profiles.get(id);
        int r = p == null ? 0 : p.rank(j.id);
        return Math.max(0, Math.min(r, j.tiers.size() - 1));
    }

    public Tier currentTier(UUID id, Job j) {
        return j.tier(rankOf(id, j));
    }

    public void markDirty() {
        dirty = true;
    }

    // ------------------------------------------------------------------ rejoindre / quitter

    /** @return null si OK, sinon message d'erreur. */
    public String join(Player p, Job j) {
        if (!j.enabled) return "&cCe métier est désactivé.";
        Profile pr = profile(p.getUniqueId());
        if (pr.jobs.contains(j.id)) return "&cTu as déjà ce métier.";
        int max = maxJobs(p);
        long active = pr.jobs.stream().filter(id -> jobs.containsKey(id)).count();
        if (active >= max) return "&cTu as déjà " + max + " métier(s) (maximum). Quitte-en un d'abord.";
        pr.jobs.add(j.id);
        markDirty();
        return null;
    }

    public String leave(Player p, Job j) {
        Profile pr = profile(p.getUniqueId());
        if (!pr.jobs.remove(j.id)) return "&cTu n'as pas ce métier.";
        markDirty();
        return null;
    }

    // ------------------------------------------------------------------ XP de métier

    public void addXp(Player p, Job j, double amount) {
        if (amount <= 0) return;
        Profile pr = profile(p.getUniqueId());
        double before = pr.xp(j.id);
        double after = before + amount;
        pr.xp.put(j.id, after);
        markDirty();
        int r = rankOf(p.getUniqueId(), j);
        String next = "MAX";
        if (r + 1 < j.tiers.size()) {
            double need = j.tiers.get(r + 1).xpRequired;
            next = Util.fmt(need);
            if (before < need && after >= need) {
                plugin.msg(p, "&aTu as assez d'XP pour passer &e" + j.tiers.get(r + 1).name + " &a! Ouvre &e/job&a.");
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.4f);
            }
        }
        if (plugin.getConfig().getBoolean("actionbar", true)) {
            p.sendActionBar(Util.c("&a+" + Util.fmt(amount) + " XP &7" + j.name + " &8» &f" + Util.fmt(after) + "&7/&f" + next));
        }
    }

    public void setXp(UUID id, Job j, double xp) {
        profile(id).xp.put(j.id, Math.max(0, xp));
        markDirty();
    }

    public void setRank(UUID id, Job j, int rankIndex) {
        profile(id).rank.put(j.id, Math.max(0, Math.min(rankIndex, j.tiers.size() - 1)));
        markDirty();
    }

    public void reset(UUID id, Job j) {
        Profile p = profile(id);
        if (j == null) {
            p.jobs.clear();
            p.xp.clear();
            p.rank.clear();
        } else {
            p.jobs.remove(j.id);
            p.xp.remove(j.id);
            p.rank.remove(j.id);
        }
        markDirty();
    }

    // ------------------------------------------------------------------ passage de rang

    /** Prérequis pour atteindre le rang d'index tierIndex (>= 1). */
    public List<Req> requirements(Player p, Job j, int tierIndex) {
        List<Req> out = new ArrayList<>();
        Tier t = j.tiers.get(tierIndex);
        Profile pr = profile(p.getUniqueId());
        if (t.xpRequired > 0) {
            double xp = pr.xp(j.id);
            out.add(new Req(Util.fmt(Math.min(xp, t.xpRequired)) + "/" + Util.fmt(t.xpRequired) + " XP de métier", xp >= t.xpRequired));
        }
        if (t.costMoney > 0) out.add(new Req(Util.fmt(t.costMoney) + " $", eco.money(p) >= t.costMoney));
        if (t.costGems > 0) out.add(new Req(Util.fmt(t.costGems) + " gemmes", eco.gems(p) >= t.costGems));
        if (t.requiredLevel > 0) {
            if (levelProvider == null) {
                boolean ignore = plugin.getConfig().getBoolean("ignore-level-requirement-if-no-provider", true);
                if (!levelWarned) {
                    levelWarned = true;
                    plugin.getLogger().warning("Aucun level provider enregistré : prérequis de niveau " + (ignore ? "ignorés." : "non remplis."));
                }
                out.add(new Req("Niveau " + t.requiredLevel + (ignore ? " (non vérifié)" : ""), ignore));
            } else {
                int lvl = levelProvider.applyAsInt(p.getUniqueId());
                out.add(new Req("Niveau " + t.requiredLevel + " (tu es " + lvl + ")", lvl >= t.requiredLevel));
            }
        }
        if (t.permission != null && !t.permission.isBlank()) {
            out.add(new Req("Permission requise", p.hasPermission(t.permission)));
        }
        for (Map.Entry<Material, Integer> e : t.items.entrySet()) {
            int have = EcoBridge.count(p, e.getKey());
            out.add(new Req(Math.min(have, e.getValue()) + "/" + e.getValue() + " " + e.getKey().name().toLowerCase().replace('_', ' '), have >= e.getValue()));
        }
        return out;
    }

    /** @return null si OK, sinon message d'erreur. */
    public String rankUp(Player p, Job j) {
        Profile pr = profile(p.getUniqueId());
        if (!pr.jobs.contains(j.id)) return "&cSélectionne d'abord ce métier.";
        int cur = rankOf(p.getUniqueId(), j);
        if (cur + 1 >= j.tiers.size()) return "&cTu es déjà au rang maximum.";
        List<Req> reqs = requirements(p, j, cur + 1);
        if (reqs.stream().anyMatch(r -> !r.ok())) return "&cIl te manque des prérequis.";
        Tier t = j.tiers.get(cur + 1);

        if (t.costMoney > 0 && !eco.withdraw(p, t.costMoney)) return "&cPaiement impossible.";
        if (t.costGems > 0) eco.removeGems(p, t.costGems);
        t.items.forEach((m, n) -> EcoBridge.take(p, m, n));

        pr.rank.put(j.id, cur + 1);
        markDirty();
        eco.deposit(p, t.rewardMoney);
        eco.addGems(p, t.rewardGems);
        for (String cmd : t.rewardCommands) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("{player}", p.getName()));
        }
        plugin.msg(p, "&6&lFélicitations ! &7Tu es maintenant &e" + t.name + " &7(boost XP &a" + Util.pct(t.boostXp)
                + "&7, vente &a" + Util.pct(t.boostSell) + "&7).");
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        return null;
    }

    // ------------------------------------------------------------------ boosts

    private double boost(UUID id, Predicate<Job> scope, ToDoubleFunction<Tier> value) {
        double sum = 0;
        for (Job j : selected(id)) {
            if (scope.test(j)) sum += value.applyAsDouble(currentTier(id, j));
        }
        sum = Math.min(sum, plugin.getConfig().getDouble("max-total-boost", 500));
        return 1.0 + sum / 100.0;
    }

    @Override
    public double getXpMultiplier(UUID player, Material block) {
        return boost(player, j -> Job.matchesMaterial(j.scopeXpBlocks, block), t -> t.boostXp);
    }

    @Override
    public double getXpMultiplier(UUID player, EntityType entity) {
        return boost(player, j -> Job.matchesName(j.scopeXpEntities, entity.name()), t -> t.boostXp);
    }

    @Override
    public double getFishingXpMultiplier(UUID player) {
        return boost(player, j -> j.scopeXpFishing, t -> t.boostXp);
    }

    @Override
    public double getGlobalXpMultiplier(UUID player) {
        return boost(player, j -> true, t -> t.boostXp);
    }

    @Override
    public double getSellMultiplier(UUID player, Material item) {
        return boost(player, j -> Job.matchesMaterial(j.scopeSell, item), t -> t.boostSell);
    }

    @Override
    public Set<String> getSelectedJobs(UUID player) {
        Set<String> out = new LinkedHashSet<>();
        for (Job j : selected(player)) out.add(j.id);
        return out;
    }

    @Override
    public int getRank(UUID player, String jobId) {
        Job j = get(jobId);
        Profile p = profiles.get(player);
        if (j == null || p == null || !p.jobs.contains(j.id)) return 0;
        return rankOf(player, j) + 1;
    }

    @Override
    public void registerLevelProvider(ToIntFunction<UUID> provider) {
        this.levelProvider = provider;
    }

    private static String stripColor(String s) {
        return s.replaceAll("(?i)[&§][0-9a-fk-or]", "");
    }

    public static String strip(String s) {
        return stripColor(s);
    }
}
