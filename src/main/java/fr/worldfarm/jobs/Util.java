package fr.worldfarm.jobs;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Locale;

public final class Util {
    private static final LegacyComponentSerializer LEG = LegacyComponentSerializer.legacyAmpersand();
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII", "XIII", "XIV"};

    private Util() {
    }

    public static Component c(String s) {
        return LEG.deserialize(s).decoration(TextDecoration.ITALIC, false);
    }

    public static ItemStack item(Material m, String name, List<String> lore) {
        return item(m, name, lore, false);
    }

    public static ItemStack item(Material m, String name, List<String> lore, boolean glow) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(c(name));
        if (lore != null) meta.lore(lore.stream().map(Util::c).toList());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        if (glow) meta.setEnchantmentGlintOverride(true);
        it.setItemMeta(meta);
        return it;
    }

    public static String fmt(double d) {
        if (Math.abs(d - Math.rint(d)) < 0.0001) return String.format(Locale.FRANCE, "%,d", (long) Math.rint(d));
        return String.format(Locale.FRANCE, "%,.1f", d);
    }

    public static String pct(double d) {
        return (d >= 0 ? "+" : "") + fmt(d) + "%";
    }

    public static String bar(double ratio, int len) {
        ratio = Math.max(0, Math.min(1, ratio));
        int f = (int) Math.round(ratio * len);
        return "&a" + "▮".repeat(f) + "&8" + "▮".repeat(len - f);
    }

    public static String roman(int n) {
        return n >= 1 && n <= ROMAN.length ? ROMAN[n - 1] : String.valueOf(n);
    }

    public static Double parseDouble(String s) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.').replace(" ", ""));
        } catch (Exception e) {
            return null;
        }
    }

    public static Material material(String s) {
        return s == null ? null : Material.matchMaterial(s.trim());
    }
}
