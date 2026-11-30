package fr.worldfarm.jobs.api;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;

import java.util.Set;
import java.util.UUID;
import java.util.function.ToIntFunction;

/**
 * API publique de WorldFarmJobs, à utiliser depuis ton plugin de niveau, /sell, quêtes...
 * Récupération :
 *   RegisteredServiceProvider<JobsAPI> rsp = Bukkit.getServicesManager().getRegistration(JobsAPI.class);
 *   JobsAPI jobs = rsp != null ? rsp.getProvider() : null;
 * Tous les multiplicateurs valent 1.0 s'il n'y a aucun boost (ex : 1.15 = +15 %).
 */
public interface JobsAPI {

    /** Multiplicateur d'XP de NIVEAU pour l'XP gagnée en cassant ce bloc. */
    double getXpMultiplier(UUID player, Material block);

    /** Multiplicateur d'XP de NIVEAU pour l'XP gagnée en tuant ce mob. */
    double getXpMultiplier(UUID player, EntityType entity);

    /** Multiplicateur d'XP de NIVEAU pour l'XP gagnée en pêchant. */
    double getFishingXpMultiplier(UUID player);

    /** Multiplicateur d'XP de NIVEAU, tous métiers confondus, sans filtre de source (temps de jeu, etc.). */
    double getGlobalXpMultiplier(UUID player);

    /** Multiplicateur de prix de vente pour cet objet (à appliquer dans /sell). */
    double getSellMultiplier(UUID player, Material item);

    /** Identifiants des métiers actuellement sélectionnés par le joueur. */
    Set<String> getSelectedJobs(UUID player);

    /** Rang actuel (1 = rang I) du joueur dans ce métier, 0 s'il ne le possède pas. */
    int getRank(UUID player, String jobId);

    /** Ton plugin de niveau enregistre ici une fonction UUID -> niveau, pour les prérequis "required-level". */
    void registerLevelProvider(ToIntFunction<UUID> provider);
}
