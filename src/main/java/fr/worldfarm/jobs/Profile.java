package fr.worldfarm.jobs;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Données d'un joueur : métiers sélectionnés, XP et rang par métier. */
public final class Profile {
    public final Set<String> jobs = new LinkedHashSet<>();
    public final Map<String, Double> xp = new HashMap<>();
    /** Rang atteint, 0-based (0 = rang I). */
    public final Map<String, Integer> rank = new HashMap<>();

    public double xp(String job) {
        return xp.getOrDefault(job, 0.0);
    }

    public int rank(String job) {
        return rank.getOrDefault(job, 0);
    }
}
