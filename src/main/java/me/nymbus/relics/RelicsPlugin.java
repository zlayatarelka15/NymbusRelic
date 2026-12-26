package me.nymbus.relics;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkEffectMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Основной класс. Публичные методы - это API для ивентов и других плагинов:
 * createItem, activeSphere, activeTalisman, sellMultiplier, setSuppressed.
 */
public final class RelicsPlugin extends JavaPlugin {

    private NamespacedKey relicKey, healthKey, knockbackKey;
    private final Set<UUID> suppressed = new HashSet<>();
    boolean enabled = true;     // /relic off выключает все эффекты на время ивента
    private int seconds;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        relicKey = new NamespacedKey(this, "relic");
        healthKey = new NamespacedKey(this, "health");
        knockbackKey = new NamespacedKey(this, "knockback");
        getServer().getPluginManager().registerEvents(new RelicListener(this), this);
        PluginCommand command = getCommand("relic");
        if (command != null) {
            RelicCommand executor = new RelicCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
        getServer().getScheduler().runTaskTimer(this, () -> {
            seconds++;
            getServer().getOnlinePlayers().forEach(this::update);
        }, 20L, 20L);
    }

    @Override
    public void onDisable() {
        getServer().getOnlinePlayers().forEach(this::clearAttributes);
    }

    static Component color(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s)
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public ItemStack createItem(Relic relic) {
        ItemStack item = new ItemStack(relic.material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(color("&f❄ " + relic.title + " &f❄"));
        List<Component> lore = new ArrayList<>();
        lore.add(color("&8&m                        "));
        relic.lore.forEach(line -> lore.add(color(" &7▸ &f" + line)));
        lore.add(color("&8&m                        "));
        int slot = getConfig().getInt("talisman-slot", 8) + 1;
        lore.add(color(relic.sphere ? "&eДержите в левой руке" : "&eДержите в " + slot + " слоте хотбара"));
        meta.lore(lore);
        meta.setEnchantmentGlintOverride(true);
        meta.setCustomModelData(7001 + relic.ordinal());   // для будущего ресурспака
        meta.getPersistentDataContainer().set(relicKey, PersistentDataType.STRING, relic.id());
        if (meta instanceof FireworkEffectMeta star) {
            Color c = relic == Relic.HOLIDAY ? Color.LIME : Color.WHITE;
            star.setEffect(FireworkEffect.builder().withColor(c).build());
        }
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        item.setItemMeta(meta);
        return item;
    }

    public Relic relicOf(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(relicKey, PersistentDataType.STRING);
        return id == null ? null : Relic.byId(id);
    }

    private boolean active(Player p) {
        return enabled && !suppressed.contains(p.getUniqueId())
                && !getConfig().getStringList("disabled-worlds").contains(p.getWorld().getName());
    }

    public Relic activeSphere(Player p) {
        if (!active(p)) return null;
        Relic r = relicOf(p.getInventory().getItemInOffHand());
        return r != null && r.sphere ? r : null;
    }

    public Relic activeTalisman(Player p) {
        if (!active(p)) return null;
        int slot = Math.max(0, Math.min(8, getConfig().getInt("talisman-slot", 8)));
        Relic r = relicOf(p.getInventory().getItem(slot));
        return r != null && !r.sphere ? r : null;
    }

    /** Для плагина скупки: цену продажи нужно умножить на это число. */
    public double sellMultiplier(Player p) {
        return activeTalisman(p) == Relic.GIFT ? 1.10 : 1.0;
    }

    /** Ивент может временно выключить эффекты конкретному игроку. */
    public void setSuppressed(Player p, boolean value) {
        if (value) suppressed.add(p.getUniqueId());
        else suppressed.remove(p.getUniqueId());
    }

    boolean proc(Player p, Relic relic) {
        RelicProcEvent event = new RelicProcEvent(p, relic);
        getServer().getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    private void update(Player p) {
        if (p.isDead()) return;
        Relic sphere = activeSphere(p);
        Relic talisman = activeTalisman(p);

        double health = (sphere == null ? 0 : sphere.health) + (talisman == null ? 0 : talisman.health);
        if (talisman == Relic.FIR && p.getFoodLevel() >= 18) health += 4;
        setModifier(p, Attribute.GENERIC_MAX_HEALTH, healthKey, health);
        setModifier(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, knockbackKey, sphere == Relic.CRYSTAL ? 0.3 : 0);

        if (sphere != null) {
            switch (sphere) {
                case CRYSTAL -> effect(p, PotionEffectType.RESISTANCE, 0);
                case HOLIDAY -> effect(p, PotionEffectType.HASTE, 0);
                case FIRES -> effect(p, PotionEffectType.STRENGTH, 0);
                case BLIZZARD -> effect(p, PotionEffectType.SPEED, 1);
                default -> { }
            }
        }
        if (talisman == Relic.FIR) {
            if (seconds % 10 == 0 && p.getFoodLevel() < 20) p.setFoodLevel(p.getFoodLevel() + 1);
            if (p.getFoodLevel() >= 18) effect(p, PotionEffectType.REGENERATION, 0);
        } else if (talisman == Relic.MIDNIGHT) {
            long time = p.getWorld().getTime();
            effect(p, PotionEffectType.STRENGTH, time >= 13000 && time < 23000 ? 1 : 0);
            effect(p, PotionEffectType.SPEED, 0);
        }
    }

    /** Не обновляет эффект каждую секунду, иначе регенерация лечила бы быстрее обычной. */
    private void effect(Player p, PotionEffectType type, int amplifier) {
        PotionEffect now = p.getPotionEffect(type);
        boolean expiring = now != null && now.getDuration() != PotionEffect.INFINITE_DURATION
                && now.getAmplifier() == amplifier && now.getDuration() <= 20;
        if (now == null || now.getAmplifier() < amplifier || expiring) {
            p.addPotionEffect(new PotionEffect(type, 100, amplifier, true, false, true));
        }
    }

    private void setModifier(Player p, Attribute attribute, NamespacedKey key, double value) {
        AttributeInstance instance = p.getAttribute(attribute);
        if (instance == null) return;
        for (AttributeModifier m : new ArrayList<>(instance.getModifiers())) {
            if (m.getKey().equals(key)) {
                if (m.getAmount() == value) return;
                instance.removeModifier(m);
            }
        }
        if (value != 0) {
            instance.addModifier(new AttributeModifier(key, value,
                    AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        }
        AttributeInstance max = p.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (max != null && p.getHealth() > max.getValue()) p.setHealth(max.getValue());
    }

    void clearAttributes(Player p) {
        setModifier(p, Attribute.GENERIC_MAX_HEALTH, healthKey, 0);
        setModifier(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, knockbackKey, 0);
    }
}
