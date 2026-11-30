package fr.worldfarm.jobs;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Un rang d'un métier (ex : Mineur II). */
public final class Tier {
    public String name;
    public double xpRequired;
    public long costMoney;
    public long costGems;
    public int requiredLevel;
    public String permission = "";
    public Map<Material, Integer> items = new LinkedHashMap<>();
    public double boostXp;
    public double boostSell;
    public long rewardMoney;
    public long rewardGems;
    public List<String> rewardCommands = new ArrayList<>();

    public Tier(String name) {
        this.name = name;
    }

    public Tier copy(String newName) {
        Tier t = new Tier(newName);
        t.xpRequired = xpRequired;
        t.costMoney = costMoney;
        t.costGems = costGems;
        t.requiredLevel = requiredLevel;
        t.permission = permission;
        t.items = new LinkedHashMap<>(items);
        t.boostXp = boostXp;
        t.boostSell = boostSell;
        t.rewardMoney = rewardMoney;
        t.rewardGems = rewardGems;
        t.rewardCommands = new ArrayList<>(rewardCommands);
        return t;
    }
}
