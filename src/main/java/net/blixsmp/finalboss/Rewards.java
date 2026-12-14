package net.blixsmp.finalboss;

import com.google.common.collect.HashMultimap;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** الأسلحة والدروع واللعنة السوداء */
final class Rewards implements Listener {
    private final FinalBossPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Random random = new Random();

    Rewards(FinalBossPlugin plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "curses.yml");
        data = YamlConfiguration.loadConfiguration(file);
    }

    void save() {
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("ما انحفظ curses.yml: " + e.getMessage());
        }
    }

    void reward(Player p) {
        List<ItemStack> items = List.of(sword(),
                armor(Material.NETHERITE_HELMET, "تاج السرداب", EquipmentSlot.HEAD, EquipmentSlotGroup.HEAD),
                armor(Material.NETHERITE_CHESTPLATE, "صدر الظلام", EquipmentSlot.CHEST, EquipmentSlotGroup.CHEST),
                armor(Material.NETHERITE_LEGGINGS, "درع الهاوية", EquipmentSlot.LEGS, EquipmentSlotGroup.LEGS),
                armor(Material.NETHERITE_BOOTS, "خطوات الفناء", EquipmentSlot.FEET, EquipmentSlotGroup.FEET));
        for (ItemStack item : items) {
            p.getInventory().addItem(item).values().forEach(left -> p.getWorld().dropItemNaturally(p.getLocation(), left));
        }
        String path = p.getUniqueId().toString();
        data.set(path + ".cursed", true);
        data.set(path + ".ticks", 0);
        data.set(path + ".step", 0);
        save();
        effects(p);
        p.showTitle(Title.title(
                Component.text("THE BLACK CURSE ++", NamedTextColor.BLACK, TextDecoration.BOLD),
                Component.text("أصابتك اللعنة السوداء", NamedTextColor.DARK_PURPLE)));
    }

    private static Component title(String name) {
        return Component.text(name, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false);
    }

    private ItemStack sword() {
        ItemStack item = new ItemStack(Material.NETHERITE_SWORD);
        ItemMeta m = item.getItemMeta();
        m.displayName(title("⚔ سيف سيد السرداب"));
        m.addEnchant(Enchantment.SHARPNESS, 7, true);
        m.addEnchant(Enchantment.SWEEPING_EDGE, 3, true);
        m.addEnchant(Enchantment.FIRE_ASPECT, 2, true);
        m.addEnchant(Enchantment.LOOTING, 3, true);
        m.addEnchant(Enchantment.UNBREAKING, 5, true);
        m.addEnchant(Enchantment.MENDING, 1, true);
        m.setAttributeModifiers(HashMultimap.create(Material.NETHERITE_SWORD.getDefaultAttributeModifiers(EquipmentSlot.HAND)));
        m.addAttributeModifier(Attribute.ENTITY_INTERACTION_RANGE, new AttributeModifier(
                new NamespacedKey(plugin, "reach"), 1, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        item.setItemMeta(m);
        return item;
    }

    private ItemStack armor(Material type, String name, EquipmentSlot slot, EquipmentSlotGroup group) {
        ItemStack item = new ItemStack(type);
        ArmorMeta m = (ArmorMeta) item.getItemMeta();
        m.displayName(title(name));
        m.addEnchant(Enchantment.PROTECTION, 5, true);
        m.addEnchant(Enchantment.UNBREAKING, 5, true);
        m.addEnchant(Enchantment.MENDING, 1, true);
        m.setTrim(new ArmorTrim(TrimMaterial.AMETHYST, TrimPattern.SILENCE));
        m.setAttributeModifiers(HashMultimap.create(type.getDefaultAttributeModifiers(slot)));
        m.addAttributeModifier(Attribute.MAX_HEALTH, new AttributeModifier(
                new NamespacedKey(plugin, "hp_" + slot.name().toLowerCase(Locale.ROOT)), 2,
                AttributeModifier.Operation.ADD_NUMBER, group));
        item.setItemMeta(m);
        return item;
    }

    private void effects(Player p) {
        int forever = PotionEffect.INFINITE_DURATION;
        p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, forever, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, forever, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, forever, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, forever, 0));
    }

    /** يشتغل كل ثانية */
    void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            String path = p.getUniqueId().toString();
            if (!data.getBoolean(path + ".cursed") || p.isDead()) continue;
            BossBar bar = bars.computeIfAbsent(p.getUniqueId(), id -> BossBar.bossBar(
                    Component.text("☠ THE BLACK CURSE ++ ☠", NamedTextColor.BLACK, TextDecoration.BOLD),
                    1f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS));
            p.showBossBar(bar);
            effects(p); // حتى الحليب ما يشيلها
            int every = Math.max(200, plugin.getConfig().getInt("curse.every-ticks", 24000));
            int ticks = data.getInt(path + ".ticks") + 20;
            if (ticks >= every) {
                int step = data.getInt(path + ".step");
                strike(p, step % 4);
                data.set(path + ".step", step + 1);
                ticks = 0;
                data.set(path + ".ticks", ticks);
                save();
            }
            data.set(path + ".ticks", ticks);
        }
    }

    private void strike(Player p, int kind) {
        String message;
        switch (kind) {
            case 0 -> {
                hide(p);
                message = "اللعنة أخذت شيئاً من حقيبتك...";
            }
            case 1 -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 600, 0));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 600, 1));
                message = "الظلام يثقل خطواتك...";
            }
            case 2 -> {
                p.setFoodLevel(Math.min(p.getFoodLevel(), 6));
                p.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER, 600, 1));
                message = "جوع لا يشبع...";
            }
            default -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 300, 0));
                p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_ROAR, 1f, .5f);
                message = "إنه يهمس في رأسك...";
            }
        }
        p.sendMessage(Component.text("☠ " + message, NamedTextColor.DARK_PURPLE));
    }

    /** خانة وحدة من الحقيبة (مو الملبوس ولا اليد الثانية ولا الشلكر) */
    private void hide(Player p) {
        ItemStack[] slots = p.getInventory().getStorageContents();
        List<Integer> choices = new ArrayList<>();
        for (int i = 0; i < slots.length; i++) {
            ItemStack item = slots[i];
            if (item == null || item.getType().isAir() || Tag.SHULKER_BOXES.isTagged(item.getType())
                    || item.getType().name().endsWith("BUNDLE")) continue;
            choices.add(i);
        }
        if (choices.isEmpty()) return;
        int slot = choices.get(random.nextInt(choices.size()));
        String path = p.getUniqueId() + ".hidden";
        List<Object> hidden = new ArrayList<>(data.getList(path, new ArrayList<>()));
        hidden.add(slots[slot].clone());
        data.set(path, hidden);
        p.getInventory().setItem(slot, null);
        save();
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        String path = p.getUniqueId().toString();
        if (!data.getBoolean(path + ".cursed")) return;
        data.set(path + ".cursed", false);
        BossBar bar = bars.remove(p.getUniqueId());
        if (bar != null) p.hideBossBar(bar);
        save();
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> giveBack(p));
    }

    private void giveBack(Player p) {
        String path = p.getUniqueId() + ".hidden";
        List<?> hidden = data.getList(path);
        if (hidden == null || data.getBoolean(p.getUniqueId() + ".cursed")) return;
        if (plugin.getConfig().getBoolean("curse.return-items-on-death", true)) {
            for (Object o : hidden) {
                if (o instanceof ItemStack s) {
                    p.getInventory().addItem(s).values().forEach(l -> p.getWorld().dropItemNaturally(p.getLocation(), l));
                }
            }
        }
        data.set(path, null);
        save();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        BossBar bar = bars.remove(e.getPlayer().getUniqueId());
        if (bar != null) e.getPlayer().hideBossBar(bar);
        save();
    }
}
