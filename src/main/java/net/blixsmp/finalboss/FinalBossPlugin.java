package net.blixsmp.finalboss;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class FinalBossPlugin extends JavaPlugin implements Listener {
    static final String TAG = "final_boss";
    boolean abilityHit;
    private final Map<String, Room> rooms = new HashMap<>();
    private final Map<String, Boss> bosses = new HashMap<>();
    private File roomFile;
    private Rewards rewards;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        roomFile = new File(getDataFolder(), "rooms.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(roomFile);
        ConfigurationSection all = yaml.getConfigurationSection("rooms");
        if (all != null) {
            for (String n : all.getKeys(false)) {
                Room r = Room.load(n, yaml);
                if (r != null) rooms.put(n, r);
            }
        }
        rewards = new Rewards(this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(rewards, this);
        Bukkit.getScheduler().runTaskTimer(this, this::tickBosses, 20, 2);
        Bukkit.getScheduler().runTaskTimer(this, this::everySecond, 20, 20);
    }

    @Override
    public void onDisable() {
        bosses.values().forEach(Boss::remove);
        bosses.clear();
        if (rewards != null) rewards.save();
    }

    private void tickBosses() {
        for (Room r : rooms.values()) {
            Boss b = bosses.get(r.name);
            if (b != null && !b.valid()) {
                b.remove();
                bosses.remove(r.name);
                b = null;
            }
            if (b != null) {
                b.tick();
            } else if (r.bossAlive && r.loaded()
                    && r.world.getPlayers().stream().anyMatch(p -> p.getLocation().distanceSquared(r.spawn) < 64 * 64)) {
                spawnEntity(r);
            }
        }
    }

    private void spawnEntity(Room r) {
        despawn(r.name);
        Boss b = new Boss(this, r);
        bosses.put(r.name, b);
        if (r.awake) b.startFight();
    }

    private void everySecond() {
        rewards.tick();
        long now = System.currentTimeMillis();
        for (Room r : rooms.values()) {
            if (!r.bossAlive && now >= r.respawnAt) spawnIdle(r);
            else if (r.bossAlive && !r.awake && !r.waking && now >= r.nextFight - 10_000) wake(r);
        }
    }

    private void spawnIdle(Room r) {
        for (Player p : r.world.getPlayers()) if (r.inside(p.getLocation())) p.teleport(r.outside());
        r.bossAlive = true;
        r.awake = false;
        r.waking = false;
        if (r.nextFight < System.currentTimeMillis() + 10_000) r.nextFight = System.currentTimeMillis() + week();
        r.door(false);
        spawnEntity(r);
        announce();
        save(r);
    }

    private long week() {
        return (long) (getConfig().getDouble("schedule.fight-every-days", 7) * 86_400_000L);
    }

    private void announce() {
        Title title = Title.title(Component.empty(),
                Component.text("البوس قد نهض، هيا اذهب للمواجهة", NamedTextColor.RED));
        Bukkit.getOnlinePlayers().forEach(p -> p.showTitle(title));
    }

    /** التايتل، وبعد 10 ثواني ينفتح الزجاج ويبدي القتال */
    private void wake(Room r) {
        r.waking = true;
        announce();
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (rooms.get(r.name) != r || !r.waking || !r.bossAlive) return;
            r.waking = false;
            r.awake = true;
            r.nextFight = System.currentTimeMillis() + week();
            r.door(true);
            Boss b = bosses.get(r.name);
            if (b != null) b.startFight();
            save(r);
        }, 200);
    }

    void killed(Room r, Player killer) {
        r.bossAlive = false;
        r.awake = false;
        r.respawnAt = System.currentTimeMillis()
                + (long) (getConfig().getDouble("schedule.respawn-after-hours", 24) * 3_600_000L);
        save(r);
        rewards.reward(killer);
        Bukkit.broadcast(Component.text("☠ " + killer.getName() + " قتل finel Boss!", NamedTextColor.LIGHT_PURPLE));
    }

    private void save(Room r) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(roomFile);
        r.save(yaml.createSection("rooms." + r.name));
        write(yaml, roomFile);
    }

    private boolean write(YamlConfiguration yaml, File file) {
        try {
            yaml.save(file);
            return true;
        } catch (IOException e) {
            getLogger().severe("ما انحفظ " + file.getName() + ": " + e.getMessage());
            return false;
        }
    }

    private File backup(String name) {
        return new File(getDataFolder(), "backup-" + name + ".yml");
    }

    private void despawn(String name) {
        Boss b = bosses.remove(name);
        if (b != null) b.remove();
    }

    private void create(Player p, String name) {
        Room r = Room.at(name, p);
        if (rooms.values().stream().anyMatch(r::overlaps)) {
            p.sendMessage("§cالمكان متداخل ويا غرفة ثانية");
            return;
        }
        List<String> snapshot = r.snapshot();
        if (snapshot == null) {
            p.sendMessage("§cالمكان بيه صناديق/أفران أو خارج ارتفاع العالم، جرب مكان غيره");
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("blocks", snapshot);
        if (!write(yaml, backup(name))) {
            p.sendMessage("§cما كدرت أحفظ نسخة من المكان، فما بنيت");
            return;
        }
        r.nextFight = System.currentTimeMillis() + week();
        r.build(false);
        rooms.put(name, r);
        save(r);
        p.teleport(r.outside());
        spawnEntity(r);
        announce();
        p.sendMessage("§aانبنت الغرفة. للقتال هسه: §f/pss fight " + name);
    }

    private void delete(Room r) {
        despawn(r.name);
        for (Player p : r.world.getPlayers()) if (r.protects(p.getLocation())) p.teleport(r.outside());
        File file = backup(r.name);
        r.restore(YamlConfiguration.loadConfiguration(file).getStringList("blocks"));
        file.delete();
        rooms.remove(r.name);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(roomFile);
        yaml.set("rooms." + r.name, null);
        write(yaml, roomFile);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        if (sub.equals("skip")) {
            bosses.values().forEach(Boss::skip);
            return true;
        }
        if (sub.equals("list")) {
            p.sendMessage("§5الغرف: §f" + String.join(", ", rooms.keySet()));
            p.sendMessage("§5الألوان: §f" + String.join(", ", Themes.ALL.keySet()));
            p.sendMessage("§5الديزاينات: §f" + String.join(", ", Themes.DESIGNS));
            return true;
        }
        if (args.length < 2 || !args[1].matches("[\\p{L}\\p{N}_-]+")) {
            p.sendMessage("§5/pss <setcreate|delete|respawnposs|natural|design|fight|spawn|sendtitle> <name>  |  /pss list | skip");
            return true;
        }
        String name = args[1].toLowerCase(Locale.ROOT);
        Room r = rooms.get(name);
        if (sub.equals("setcreate")) {
            if (r != null) p.sendMessage("§cهذا الاسم موجود");
            else create(p, name);
            return true;
        }
        if (r == null) {
            p.sendMessage("§cماكو غرفة بهذا الاسم");
            return true;
        }
        switch (sub) {
            case "delete" -> {
                delete(r);
                p.sendMessage("§aانحذفت الغرفة ورجع المكان مثل ما كان");
            }
            case "respawnposs" -> {
                if (!r.inside(p.getLocation())) {
                    p.sendMessage("§cلازم توكف داخل الغرفة");
                    return true;
                }
                r.spawn = r.clamp(p.getLocation());
                save(r);
                if (r.bossAlive) spawnEntity(r);
                p.sendMessage("§aتغير مكان البوس");
            }
            case "natural", "nurtal", "color" -> {
                String joined = String.join("", Arrays.copyOfRange(args, 2, args.length)).toLowerCase(Locale.ROOT);
                List<String> colors = Arrays.asList(joined.split(","));
                if (!Themes.ALL.keySet().containsAll(colors)) {
                    p.sendMessage("§cالألوان: §f" + String.join(", ", Themes.ALL.keySet()));
                    return true;
                }
                r.colors = new ArrayList<>(colors);
                r.build(r.awake || !r.bossAlive);
                save(r);
            }
            case "design", "disine" -> {
                String design = args.length > 2 ? args[2].toLowerCase(Locale.ROOT) : "";
                if (!Themes.DESIGNS.contains(design)) {
                    p.sendMessage("§cالديزاينات: §f" + String.join(", ", Themes.DESIGNS));
                    return true;
                }
                r.design = design;
                r.build(r.awake || !r.bossAlive);
                save(r);
            }
            case "fight" -> {
                if (!r.bossAlive) p.sendMessage("§cالبوس ميت، سوي /pss spawn " + name);
                else if (r.awake || r.waking) p.sendMessage("§eالقتال شغال أصلاً");
                else wake(r);
            }
            case "spawn" -> {
                r.nextFight = System.currentTimeMillis() + week();
                spawnIdle(r);
            }
            case "sendtitle" -> announce();
            default -> p.sendMessage("§cأمر غير معروف");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(List.of("setcreate", "delete", "respawnposs", "natural", "design", "fight", "spawn",
                    "sendtitle", "skip", "list"));
        } else if (args.length == 2) {
            options.addAll(rooms.keySet());
        } else if (args.length == 3) {
            options.addAll(args[0].equalsIgnoreCase("design") || args[0].equalsIgnoreCase("disine")
                    ? Themes.DESIGNS : Themes.ALL.keySet());
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(o -> !o.startsWith(typed));
        return options;
    }

    private Boss bossOf(Entity e) {
        for (Boss b : bosses.values()) if (b.entity.equals(e)) return b;
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        Boss b = bossOf(e.getEntity());
        if (b == null || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        Player attacker = null;
        boolean projectile = false;
        if (e instanceof EntityDamageByEntityEvent by) {
            if (by.getDamager() instanceof Player p) attacker = p;
            else if (by.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player p) {
                attacker = p;
                projectile = true;
            }
        }
        if (attacker == null || !b.arena.inside(attacker.getLocation()) || !b.isFighting()) {
            e.setCancelled(true);
            return;
        }
        double damage = e.getDamage();
        e.setDamage(.001); // تبقى حركة الضربة، والدم نحسبه احنا
        b.hit(attacker, damage, projectile);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBossHit(EntityDamageByEntityEvent e) {
        Boss b = bossOf(e.getDamager());
        if (b != null && !abilityHit) b.swing();
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        if (e.getEntity().getScoreboardTags().contains(TAG)) {
            e.getDrops().clear();
            e.setDroppedExp(0);
        }
    }

    // ---- حماية الغرفة ----
    private boolean guarded(Location l) {
        return rooms.values().stream().anyMatch(r -> r.protects(l));
    }

    private void guard(Player p, Location l, Cancellable e) {
        if (!p.isOp() && guarded(l)) e.setCancelled(true);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) { guard(e.getPlayer(), e.getBlock().getLocation(), e); }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) { guard(e.getPlayer(), e.getBlock().getLocation(), e); }

    @EventHandler
    public void onBucket(PlayerBucketEmptyEvent e) { guard(e.getPlayer(), e.getBlock().getLocation(), e); }

    @EventHandler
    public void onExplode(EntityExplodeEvent e) { e.blockList().removeIf(b -> guarded(b.getLocation())); }

    @EventHandler
    public void onBlockExplode(BlockExplodeEvent e) { e.blockList().removeIf(b -> guarded(b.getLocation())); }

    @EventHandler
    public void onPearl(PlayerTeleportEvent e) {
        if (e.getCause() != PlayerTeleportEvent.TeleportCause.ENDER_PEARL) return;
        for (Room r : rooms.values()) {
            if (!r.awake && r.bossAlive && r.inside(e.getTo()) && !r.inside(e.getFrom())) e.setCancelled(true);
        }
    }
}
