package fr.worldfarm.jobs;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Définition d'un métier. */
public final class Job {
    public final String id;
    public String name;
    public Material icon = Material.STONE;
    public boolean enabled = true;
    public List<String> description = new ArrayList<>();

    /** XP de métier par action : clé = nom exact / joker / "default". */
    public Map<String, Double> blockXp = new LinkedHashMap<>();
    public Map<String, Double> entityXp = new LinkedHashMap<>();
    public Map<String, Double> fishXp = new LinkedHashMap<>();

    /** Sur quelles sources d'XP de NIVEAU le boost d'XP s'applique. */
    public List<String> scopeXpBlocks = new ArrayList<>();
    public List<String> scopeXpEntities = new ArrayList<>();
    public boolean scopeXpFishing = false;
    /** Quels objets reçoivent le boost de vente. */
    public List<String> scopeSell = new ArrayList<>();

    public List<Tier> tiers = new ArrayList<>();

    public Job(String id) {
        this.id = id;
        this.name = "&f" + id;
    }

    /** Rang (index 0-based) borné. */
    public Tier tier(int index) {
        if (tiers.isEmpty()) tiers.add(new Tier(name + " I"));
        return tiers.get(Math.max(0, Math.min(index, tiers.size() - 1)));
    }

    /** XP de métier pour une clé donnée (0 si aucune règle). */
    public static double lookup(Map<String, Double> map, String key) {
        Double exact = map.get(key);
        if (exact != null) return exact;
        for (Map.Entry<String, Double> e : map.entrySet()) {
            String pat = e.getKey();
            if (!pat.equals("default") && wildcard(pat, key)) return e.getValue();
        }
        Double def = map.get("default");
        return def == null ? 0 : def;
    }

    public static boolean wildcard(String pattern, String name) {
        pattern = pattern.toUpperCase();
        if (pattern.equals("*")) return true;
        boolean start = pattern.startsWith("*");
        boolean end = pattern.endsWith("*");
        if (start && end && pattern.length() > 2) return name.contains(pattern.substring(1, pattern.length() - 1));
        if (start) return name.endsWith(pattern.substring(1));
        if (end) return name.startsWith(pattern.substring(0, pattern.length() - 1));
        return pattern.equals(name);
    }

    public static boolean matchesMaterial(List<String> tokens, Material m) {
        String n = m.name();
        for (String t : tokens) {
            String u = t.toUpperCase();
            if (u.equals("ALL") || u.equals("ALL_ITEMS")) return true;
            if (u.equals("ALL_BLOCKS")) {
                if (m.isBlock()) return true;
                continue;
            }
            if (wildcard(u, n)) return true;
        }
        return false;
    }

    public static boolean matchesName(List<String> tokens, String name) {
        for (String t : tokens) {
            String u = t.toUpperCase();
            if (u.equals("ALL") || u.equals("ALL_ITEMS") || wildcard(u, name)) return true;
        }
        return false;
    }
}
