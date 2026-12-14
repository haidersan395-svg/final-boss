package net.blixsmp.finalboss;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.*;

/** r = يمين/يسار (-11..11) ، u = ارتفاع (0 = الأرض) ، f = للأمام (1..26) */
final class Room {
    static final int HALF = 11, TOP = 12, END = 26;

    final String name;
    World world;
    int ox, oy, oz, dir;
    List<String> colors = new ArrayList<>(List.of("shadow"));
    String design = "gothic";
    Location spawn;
    boolean bossAlive = true, awake, waking;
    long nextFight, respawnAt;

    Room(String name) { this.name = name; }

    static Room at(String name, Player p) {
        Room r = new Room(name);
        r.world = p.getWorld();
        r.ox = p.getLocation().getBlockX();
        r.oy = p.getLocation().getBlockY() - 1;
        r.oz = p.getLocation().getBlockZ();
        r.dir = Math.floorMod(Math.round(p.getLocation().getYaw() / 90f), 4);
        r.spawn = r.loc(0, 1, 16);
        r.spawn.setYaw(r.dir * 90f + 180);
        return r;
    }

    private int fx() { return dir == 1 ? -1 : dir == 3 ? 1 : 0; }

    private int fz() { return dir == 0 ? 1 : dir == 2 ? -1 : 0; }

    private Block block(int r, int u, int f) {
        return world.getBlockAt(ox - fz() * r + fx() * f, oy + u, oz + fx() * r + fz() * f);
    }

    Location loc(double r, double u, double f) {
        return new Location(world, ox + .5 - fz() * r + fx() * f, oy + u, oz + .5 + fx() * r + fz() * f);
    }

    /** {r, u, f} */
    private double[] local(Location l) {
        double dx = l.getX() - (ox + .5), dz = l.getZ() - (oz + .5);
        return new double[]{-fz() * dx + fx() * dz, l.getY() - oy, fx() * dx + fz() * dz};
    }

    boolean inside(Location l) {
        if (!world.equals(l.getWorld())) return false;
        double[] p = local(l);
        return Math.abs(p[0]) < HALF - .5 && p[1] >= 0 && p[1] < TOP && p[2] >= 3.5 && p[2] < END - .5;
    }

    boolean protects(Location l) {
        if (!world.equals(l.getWorld())) return false;
        double[] p = local(l.getBlock().getLocation().add(.5, 0, .5));
        return Math.abs(p[0]) <= HALF + .2 && p[1] >= -.2 && p[1] <= TOP + .2 && p[2] >= .8 && p[2] <= END + .2;
    }

    /** يبقي البوس بعيد عن الحيطان والباب */
    Location clamp(Location l) {
        double[] p = local(l);
        Location c = loc(Math.max(-7.5, Math.min(7.5, p[0])), Math.max(1, Math.min(TOP - 5, p[1])),
                Math.max(7, Math.min(22, p[2])));
        c.setYaw(l.getYaw());
        return c;
    }

    Location outside() {
        Location l = loc(0, 1, -1);
        l.setYaw(dir * 90f);
        return l;
    }

    boolean loaded() {
        return world.isChunkLoaded(spawn.getBlockX() >> 4, spawn.getBlockZ() >> 4);
    }

    boolean overlaps(Room o) {
        if (!world.equals(o.world)) return false;
        Vector a = loc(-HALF, 0, 1).toVector(), b = loc(HALF, TOP, END).toVector();
        Vector c = o.loc(-HALF, 0, 1).toVector(), d = o.loc(HALF, TOP, END).toVector();
        return Vector.getMinimum(a, b).getX() <= Vector.getMaximum(c, d).getX()
                && Vector.getMaximum(a, b).getX() >= Vector.getMinimum(c, d).getX()
                && Vector.getMinimum(a, b).getY() <= Vector.getMaximum(c, d).getY()
                && Vector.getMaximum(a, b).getY() >= Vector.getMinimum(c, d).getY()
                && Vector.getMinimum(a, b).getZ() <= Vector.getMaximum(c, d).getZ()
                && Vector.getMaximum(a, b).getZ() >= Vector.getMinimum(c, d).getZ();
    }

    /** يرجع null إذا المكان ما يصلح (صناديق أو خارج حدود العالم) */
    List<String> snapshot() {
        if (oy < world.getMinHeight() || oy + TOP >= world.getMaxHeight()) return null;
        List<String> out = new ArrayList<>();
        for (int r = -HALF; r <= HALF; r++)
            for (int u = 0; u <= TOP; u++)
                for (int f = 1; f <= END; f++) {
                    Block b = block(r, u, f);
                    if (b.getState() instanceof TileState) return null;
                    out.add(b.getBlockData().getAsString());
                }
        return out;
    }

    void restore(List<String> data) {
        int i = 0;
        for (int r = -HALF; r <= HALF; r++)
            for (int u = 0; u <= TOP; u++)
                for (int f = 1; f <= END; f++) {
                    if (i >= data.size()) return;
                    block(r, u, f).setBlockData(Bukkit.createBlockData(data.get(i++)), false);
                }
    }

    private Themes.Palette palette(int i) {
        return Themes.ALL.get(colors.get(Math.min(i, colors.size() - 1)));
    }

    private static void set(Block b, Material m) { b.setBlockData(m.createBlockData(), false); }

    void build(boolean open) {
        Themes.Palette a = palette(0), b = palette(1);
        Random random = new Random(Objects.hash(name, design, colors));
        for (int r = -HALF; r <= HALF; r++)
            for (int u = 0; u <= TOP; u++)
                for (int f = 1; f <= END; f++) {
                    boolean shell = Math.abs(r) == HALF || u == 0 || u == TOP || f <= 3 || f == END;
                    if (!shell) {
                        set(block(r, u, f), Material.AIR);
                        continue;
                    }
                    // تدرج: الأسفل من اللون الثاني والأعلى من الأول مع خلط عشوائي
                    Themes.Palette p = u + random.nextInt(7) - 3 < TOP / 2 ? b : a;
                    Material m = random.nextInt(4) == 0 ? p.alt() : p.main();
                    if (u == 0) m = floor(r, f, a, b, random);
                    else if (decorated(r, u, f, random)) m = a.accent();
                    if (u == TOP && r % 5 == 0 && f % 5 == 0) m = a.light();
                    set(block(r, u, f), m);
                }
        features(a, b, random);
        door(open);
    }

    private Material floor(int r, int f, Themes.Palette a, Themes.Palette b, Random random) {
        int dist = (int) Math.round(Math.hypot(r, f - 16));
        boolean mark = switch (design) {
            case "rings", "royal" -> dist % 3 == 0;
            case "temple" -> Math.max(Math.abs(r), Math.abs(f - 16)) % 3 == 0;
            case "chaos", "crystal", "ruins" -> random.nextInt(6) == 0;
            default -> dist == 7 || r == 0 || Math.abs(r) == Math.abs(f - 16);
        };
        if (mark) return random.nextInt(5) == 0 ? a.light() : a.accent();
        return (r + f + random.nextInt(2)) % 3 == 0 ? b.alt() : b.main();
    }

    private boolean decorated(int r, int u, int f, Random random) {
        int w = Math.abs(r) == HALF ? f : r + HALF; // الموقع على طول الحايط
        return switch (design) {
            case "gothic" -> w % 5 == 2 && u < 9 || u == 9 && w % 5 != 0;
            case "temple" -> u == 3 || u == 8 || w % 6 == 0;
            case "crystal" -> random.nextInt(9) == 0;
            case "rings" -> u % 3 == 0;
            case "ruins" -> random.nextInt(11) < 2 && u < 6;
            case "arches" -> Math.round(Math.hypot(w % 8 - 4, u - 4)) == 4 && u >= 4 || w % 8 == 0;
            case "chaos" -> Math.sin(w * 1.3) + Math.cos(u * 1.7 + w * .4) > 1.1;
            default -> Math.abs(w % 8 - 4) + Math.abs(u - 6) == 4; // royal: معينات
        };
    }

    private void features(Themes.Palette a, Themes.Palette b, Random random) {
        // مشاعل اللهب الأزرق
        for (int r : new int[]{-8, 8})
            for (int f = 7; f <= 23; f += 8) {
                set(block(r, 1, f), b.main());
                set(block(r, 2, f), Material.SOUL_SOIL);
                set(block(r, 3, f), Material.SOUL_FIRE);
                set(block(r, TOP - 1, f), a.light());
            }
        // أعمدة بالزوايا وعلى الحيطان حسب الديزاين
        int gap = switch (design) { case "temple", "royal" -> 5; case "arches" -> 8; default -> 6; };
        for (int r : new int[]{-(HALF - 1), HALF - 1})
            for (int f = 4; f < END; f += gap) {
                int height = design.equals("ruins") ? 3 + random.nextInt(6) : TOP - 1;
                for (int u = 1; u <= height; u++) set(block(r, u, f), u % 4 == 0 ? a.accent() : a.alt());
            }
        if (design.equals("crystal") || design.equals("chaos")) {
            for (int i = 0; i < 45; i++) {
                int r = (random.nextBoolean() ? -1 : 1) * (7 + random.nextInt(4));
                int f = 4 + random.nextInt(22);
                if (Math.abs(r) == 8 && (f - 7) % 8 == 0) continue;
                for (int u = 1; u <= 1 + random.nextInt(4); u++) set(block(r, u, f), a.accent());
            }
        }
    }

    /** باب من 3 طبقات زجاج وحوله إطار */
    void door(boolean open) {
        Themes.Palette a = palette(0), b = palette(1);
        for (int r = -4; r <= 4; r++)
            for (int u = 1; u <= 8; u++)
                for (int f = 1; f <= 3; f++) {
                    int arch = Math.abs(r) == 4 ? 5 : Math.abs(r) == 3 ? 6 : 7;
                    if (u > arch) {
                        if (u == arch + 1) set(block(r, u, f), a.accent());
                        continue;
                    }
                    boolean second = switch (design) {
                        case "gothic" -> r % 2 == 0;
                        case "temple", "rings" -> u % 3 == 0;
                        case "royal", "arches" -> Math.floorMod(r + u, 4) == 0;
                        default -> Math.floorMod(r * 7 + u * 3 + f, 5) == 0;
                    };
                    set(block(r, u, f), open ? Material.AIR : second ? b.glass() : a.glass());
                }
    }

    void save(ConfigurationSection s) {
        s.set("world", world.getName());
        s.set("origin", List.of(ox, oy, oz, dir));
        s.set("colors", colors);
        s.set("design", design);
        s.set("spawn", List.of(spawn.getX(), spawn.getY(), spawn.getZ(), (double) spawn.getYaw()));
        s.set("boss-alive", bossAlive);
        s.set("awake", awake);
        s.set("next-fight", nextFight);
        s.set("respawn-at", respawnAt);
    }

    static Room load(String name, YamlConfiguration yaml) {
        ConfigurationSection s = yaml.getConfigurationSection("rooms." + name);
        Room r = new Room(name);
        r.world = Bukkit.getWorld(s.getString("world", ""));
        if (r.world == null) return null;
        List<Integer> o = s.getIntegerList("origin");
        r.ox = o.get(0);
        r.oy = o.get(1);
        r.oz = o.get(2);
        r.dir = o.get(3);
        r.colors = s.getStringList("colors");
        r.design = s.getString("design", "gothic");
        List<Double> p = s.getDoubleList("spawn");
        r.spawn = new Location(r.world, p.get(0), p.get(1), p.get(2), p.get(3).floatValue(), 0);
        r.bossAlive = s.getBoolean("boss-alive");
        r.awake = s.getBoolean("awake");
        r.nextFight = s.getLong("next-fight");
        r.respawnAt = s.getLong("respawn-at");
        return r;
    }
}
