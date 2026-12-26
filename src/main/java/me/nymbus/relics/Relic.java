package me.nymbus.relics;

import org.bukkit.Material;

import java.util.List;
import java.util.Locale;

/** Все сферы и талисманы: вид, описание и бонус здоровья. */
public enum Relic {
    CRYSTAL(true, Material.HEART_OF_THE_SEA, "&b&lСФЕРА ХРУСТАЛЯ", 2,
            "Сопротивление I", "Стойкость к откидыванию", "+2 HP"),
    HOLIDAY(true, Material.FIREWORK_STAR, "&a&lСФЕРА ПРАЗДНИКА", 2,
            "+25% опыта с мобов и руды", "Спешка I", "+2 HP"),
    FIRES(true, Material.MAGMA_CREAM, "&6&lСФЕРА ОГНЕЙ", 0,
            "Сила I", "20% поджечь на 3 сек. (КД 6 сек.)", "+2 урона при поджоге"),
    BLIZZARD(true, Material.FIREWORK_STAR, "&f&lСФЕРА ВЬЮГИ", 4,
            "Скорость II", "+4 HP"),
    SNOWFLAKE(false, Material.PRISMARINE_CRYSTALS, "&3&lТАЛИСМАН СНЕЖИНКИ", 2,
            "-10% входящего крит-урона", "Замедляет атакующего (КД 9 сек.)", "+2 HP"),
    FIR(false, Material.SPRUCE_SAPLING, "&2&lТАЛИСМАН ЁЛКИ", 0,
            "Насыщение", "При сытости: Регенерация I и +4 HP"),
    GIFT(false, Material.CHEST_MINECART, "&c&lТАЛИСМАН ПОДАРКА", -2,
            "15% шанс доп. дропа", "+10% к скупке", "-2 HP"),
    MIDNIGHT(false, Material.CLOCK, "&5&lТАЛИСМАН ПОЛНОЧИ", 4,
            "Ночью Сила II, днём Сила I", "Скорость I", "+4 HP");

    final boolean sphere;
    final Material material;
    final String title;
    final int health;
    final List<String> lore;

    Relic(boolean sphere, Material material, String title, int health, String... lore) {
        this.sphere = sphere;
        this.material = material;
        this.title = title;
        this.health = health;
        this.lore = List.of(lore);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean isSphere() {
        return sphere;
    }

    public static Relic byId(String id) {
        for (Relic r : values()) {
            if (r.id().equalsIgnoreCase(id)) return r;
        }
        return null;
    }
}
