package net.blixsmp.finalboss;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.data.BlockData;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

final class Boss {
    private final FinalBossPlugin plugin;
    final Room arena;
    final WitherSkeleton entity;
    private final BossModel model;
    private final BossBar bar;
    private final Set<Player> viewers = new HashSet<>();
    private final Map<UUID, Integer> lastHit = new HashMap<>();
    private final List<Entity> minions = new ArrayList<>();
    private final Random random = ThreadLocalRandom.current();

    private boolean fighting, removed;
    private int phase = 1, tick, cooldown = 80, emptyTicks, attackAnim, invulnerable, charging,
            ultimate = 300, deathTick = -1, nextLine = 160;
    private double hp;

    Boss(FinalBossPlugin plugin, Room arena) {
        this.plugin = plugin;
        this.arena = arena;
        double size = plugin.getConfig().getDouble("boss.size", 1.3);
        entity = arena.world.spawn(arena.spawn, WitherSkeleton.class, e -> {
            e.setPersistent(false);
            e.setInvisible(true);
            e.setSilent(true);
            e.setRemoveWhenFarAway(false);
            e.setCanPickupItems(false);
            e.setAI(false);
            e.addScoreboardTag(FinalBossPlugin.TAG);
        });
        entity.getEquipment().clear();
        set(Attribute.MAX_HEALTH, 1024);
        set(Attribute.SCALE, size * 1.45);
        set(Attribute.KNOCKBACK_RESISTANCE, 1);
        set(Attribute.FOLLOW_RANGE, 64);
        set(Attribute.STEP_HEIGHT, 1.5);
        entity.setHealth(1024);
        hp = maxHp();
        model = new BossModel(arena.spawn, (float) size);
        model.setResting(true);
        model.animate(0, 0, 0);
        bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
        applyPhase();
    }

    private void set(Attribute attribute, double value) {
        AttributeInstance i = entity.getAttribute(attribute);
        if (i != null) i.setBaseValue(value);
    }

    boolean valid() { return !removed && (dying() || entity.isValid() && !entity.isDead()); }

    boolean isFighting() { return fighting; }

    private boolean dying() { return deathTick >= 0; }

    /** القلب = 2 دم */
    private double maxHp() {
        List<Integer> hearts = plugin.getConfig().getIntegerList("boss.hearts");
        return (hearts.size() == 3 ? hearts.get(phase - 1) : 200 + 200 * phase) * 2;
    }

    void startFight() {
        fighting = true;
        sound(Sound.ENTITY_WITHER_SPAWN, .7f);
        say("من تجرأ وأيقظني؟!");
    }

    private void reset() {
        phase = 1;
        hp = maxHp();
        cooldown = 80;
        charging = 0;
        ultimate = 300;
        clearMinions();
        entity.setAI(false);
        entity.setTarget(null);
        entity.teleport(arena.spawn);
        applyPhase();
    }

    private void applyPhase() {
        double base = plugin.getConfig().getDouble("boss.damage", 16);
        set(Attribute.MOVEMENT_SPEED, phase == 1 ? .26 : phase == 2 ? .32 : .39);
        set(Attribute.ATTACK_DAMAGE, base * (phase == 1 ? 1 : phase == 2 ? 1.3 : 1.7));
        // ماكو بار أسود بالماين كرافت، فالطور الثاني يبين الأسود بالمربعات فوق البار
        bar.color(phase == 3 ? BossBar.Color.PURPLE : phase == 2 ? BossBar.Color.PINK : BossBar.Color.WHITE);
    }

    void hit(Player p, double damage, boolean projectile) {
        if (!fighting || invulnerable > 0 || dying()) return;
        Integer last = lastHit.get(p.getUniqueId());
        if (last != null && tick - last < 10) return;
        lastHit.put(p.getUniqueId(), tick);
        hp -= damage * (phase == 1 ? 1 : phase == 2 ? .9 : .8) * (projectile ? .6 : 1);
        if (hp > 0) return;
        if (phase < 3) nextPhase();
        else die(p);
    }

    void swing() { attackAnim = 10; }

    private List<Player> players() {
        return arena.world.getPlayers().stream()
                .filter(p -> (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE)
                        && !p.isDead() && arena.inside(p.getLocation()))
                .toList();
    }

    /** يشتغل كل تكتين */
    void tick() {
        tick += 2;
        if (dying()) {
            deathAnimation();
            return;
        }
        entity.setHealth(1024);
        entity.setFireTicks(0);
        if (invulnerable > 0) invulnerable -= 2;

        Location here = entity.getLocation();
        if (arena.clamp(here).distanceSquared(here) > .04) {
            entity.teleport(arena.clamp(here));
            entity.setVelocity(new Vector());
        }

        float walk = fighting && entity.hasAI() ? 1 : 0;
        float attack = attackAnim > 0 ? 1 - attackAnim / 10f : 0;
        if (attackAnim > 0) attackAnim -= 2;
        Location look = entity.getLocation();
        look.setYaw(fighting ? entity.getBodyYaw() : arena.spawn.getYaw());
        model.setResting(!fighting);
        model.move(look);
        model.animate(tick, walk, attack);
        updateBar();
        if (tick % 6 == 0) aura();

        if (!fighting) return;
        List<Player> players = players();
        if (players.isEmpty()) {
            if (entity.hasAI()) entity.setAI(false);
            emptyTicks += 2;
            if (emptyTicks == 200) reset(); // ما بقى أحد: يرجع دمه كامل
            return;
        }
        emptyTicks = 0;
        if (invulnerable > 0) return;
        if (tick >= nextLine) chatter();
        if (charging > 0) {
            charging -= 2;
            return;
        }
        if (!entity.hasAI()) entity.setAI(true);

        Player target = players.stream()
                .min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(entity.getLocation())))
                .orElseThrow();
        if (tick % 20 == 0) {
            entity.setTarget(target);
            for (Player p : players) {
                if (p.getLocation().getY() - entity.getLocation().getY() > 5 && !p.isGliding()) pull(p, 1.3);
            }
        }
        ultimate -= 2;
        if (ultimate <= 0 && players.stream().anyMatch(p -> p.getLocation().distance(entity.getLocation()) <= 9)) {
            finisher();
            ultimate = phase == 1 ? 500 : phase == 2 ? 400 : 300;
            cooldown = Math.max(cooldown, 80);
            return;
        }
        cooldown -= 2;
        if (cooldown <= 0) {
            attack(players, players.get(random.nextInt(players.size())));
            cooldown = phase == 1 ? 100 : phase == 2 ? 70 : 45;
        }
        if (phase == 3 && tick % 100 == 0) {
            players.forEach(p -> p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 60, 0)));
        }
    }

    private void nextPhase() {
        phase++;
        hp = maxHp();
        applyPhase();
        invulnerable = 60;
        charging = 0;
        entity.setAI(false);
        sound(Sound.ENTITY_ENDER_DRAGON_GROWL, .6f);
        say(phase == 2 ? "لم تروا شيئاً بعد... الظلام يطيعني!" : "الآن ستذوقون غضبي الكامل!");
        shockwave(10, 8, 2.0);
    }

    private void chatter() {
        nextLine = tick + 140 + random.nextInt(140);
        sound(phase == 3 ? Sound.ENTITY_WARDEN_ROAR : Sound.ENTITY_RAVAGER_ROAR, .5f + random.nextFloat() * .2f);
        if (random.nextInt(3) == 0) return; // مرات يزأر بس وما يحچي
        String[] lines = switch (phase) {
            case 1 -> new String[]{"ضعفاء...", "هذا كل ما عندكم؟", "اركعوا لسيد السرداب!"};
            case 2 -> new String[]{"الظلال جائعة!", "لن تخرجوا من هنا!", "سيفي لم يشبع بعد!"};
            default -> new String[]{"سآخذكم معي!", "أنا لا أموت!", "احترقوا في الظلام!"};
        };
        say(lines[random.nextInt(lines.length)]);
    }

    private void say(String text) {
        players().forEach(p -> p.sendActionBar(Component.text(text, NamedTextColor.WHITE)));
    }

    private void attack(List<Player> players, Player target) {
        switch (random.nextInt(phase == 1 ? 2 : phase == 2 ? 4 : 6)) {
            case 0 -> slam();
            case 1 -> sweep();
            case 2 -> bolts(players);
            case 3 -> summon();
            case 4 -> meteors(players);
            default -> blink(target);
        }
    }

    /** الضربة القاضية: 7-10 قلوب على كل اللي بالمدى وتهز الأرض */
    private void finisher() {
        charging = 30;
        entity.setAI(false);
        Location c = entity.getLocation();
        say("☠ ابتعدوا إن استطعتم! ☠");
        sound(Sound.ENTITY_WARDEN_SONIC_CHARGE, .6f);
        warn(c, 9);
        later(15, () -> warn(c, 9));
        later(30, () -> {
            swing();
            c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 3, 2, .2, 2);
            sound(Sound.ENTITY_GENERIC_EXPLODE, .4f);
            sound(Sound.ENTITY_WARDEN_SONIC_BOOM, .5f);
            double min = plugin.getConfig().getDouble("boss.finisher-min-hearts", 7) * 2;
            double max = plugin.getConfig().getDouble("boss.finisher-max-hearts", 10) * 2;
            for (Player p : players()) {
                double distance = p.getLocation().distance(c);
                if (distance > 9) continue;
                crush(p, max - (max - min) * distance / 9);
                p.setVelocity(new Vector(0, .9, 0));
            }
            for (int r = 2; r <= 9; r++) {
                int radius = r;
                later((r - 2) * 2, () -> ripple(c, radius));
            }
            for (int t = 0; t < 30; t += 5) later(t, this::shake);
        });
    }

    /** ضرر يخترق الدرع، ومعدل حتى ما يتغير بصعوبة العالم */
    private void crush(Player p, double amount) {
        Difficulty d = p.getWorld().getDifficulty();
        if (d == Difficulty.HARD) amount /= 1.5;
        else if (d == Difficulty.EASY) amount = (amount - 1) * 2;
        DamageSource source = DamageSource.builder(DamageType.SONIC_BOOM)
                .withCausingEntity(entity).withDirectEntity(entity).build();
        plugin.abilityHit = true;
        try {
            p.damage(amount, source);
        } finally {
            plugin.abilityHit = false;
        }
    }

    private void shake() {
        for (Player p : players()) {
            p.sendHurtAnimation(random.nextFloat() * 360);
            p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_STEP, 2f, .5f);
        }
    }

    private void ripple(Location c, int radius) {
        for (int a = 0; a < 360; a += 90 / radius + 6) {
            double angle = Math.toRadians(a);
            Location l = c.clone().add(Math.cos(angle) * radius, -.5, Math.sin(angle) * radius);
            BlockData ground = l.getBlock().getBlockData();
            if (!ground.getMaterial().isSolid()) continue;
            l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, .8, 0), 8, .3, .2, .3, ground);
            Location base = l.getBlock().getLocation().add(0, .5, 0);
            BlockDisplay debris = l.getWorld().spawn(base, BlockDisplay.class, e -> {
                e.setBlock(ground);
                e.setPersistent(false);
            });
            Bukkit.getScheduler().runTaskLater(plugin, debris::remove, 8);
        }
    }

    private void slam() {
        warn(entity.getLocation(), 7);
        later(20, () -> {
            swing();
            shockwave(7, phase * 5 + 6, 1.4);
        });
    }

    private void shockwave(double radius, double damage, double push) {
        Location c = entity.getLocation();
        c.getWorld().spawnParticle(Particle.EXPLOSION, c, 12, radius / 3, .2, radius / 3);
        sound(Sound.ENTITY_GENERIC_EXPLODE, .6f);
        for (Player p : players()) {
            if (p.getLocation().distance(c) > radius) continue;
            hurt(p, damage);
            Vector away = p.getLocation().toVector().subtract(c.toVector()).setY(0);
            if (away.lengthSquared() < .01) away = new Vector(1, 0, 0);
            p.setVelocity(away.normalize().multiply(push).setY(.65));
        }
    }

    private void sweep() {
        swing();
        sound(Sound.ENTITY_PLAYER_ATTACK_SWEEP, .5f);
        Vector facing = entity.getLocation().getDirection().setY(0).normalize();
        for (Player p : players()) {
            Vector to = p.getLocation().toVector().subtract(entity.getLocation().toVector()).setY(0);
            if (to.length() > 6 || to.lengthSquared() < .01 || to.clone().normalize().dot(facing) < .2) continue;
            hurt(p, 9 + phase * 4);
            p.setVelocity(to.normalize().multiply(1.6).setY(.4));
        }
    }

    private void bolts(List<Player> players) {
        sound(Sound.ENTITY_EVOKER_PREPARE_ATTACK, .6f);
        for (int i = 0; i < phase + 1; i++) {
            Player target = players.get(i % players.size());
            later(i * 8, () -> bolt(target));
        }
    }

    private void bolt(Player target) {
        Location at = entity.getLocation().add(0, entity.getHeight() * .7, 0);
        new BukkitRunnable() {
            int life;

            @Override
            public void run() {
                if (!valid() || !fighting || ++life > 80 || !target.isOnline() || target.isDead()
                        || !target.getWorld().equals(at.getWorld())) {
                    cancel();
                    return;
                }
                Vector step = target.getEyeLocation().toVector().subtract(at.toVector());
                if (step.length() < 1.2) {
                    hurt(target, 6 + phase * 2);
                    target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 1));
                    cancel();
                    return;
                }
                at.add(step.normalize().multiply(.55));
                if (at.getBlock().getType().isSolid()) {
                    cancel();
                    return;
                }
                at.getWorld().spawnParticle(Particle.WITCH, at, 6, .15, .15, .15, 0);
                at.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, at, 4, .1, .1, .1, .01);
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    private void summon() {
        minions.removeIf(e -> !e.isValid());
        sound(Sound.ENTITY_EVOKER_PREPARE_SUMMON, .7f);
        for (int i = 0; i < phase + 1 && minions.size() < 8; i++) {
            Location l = entity.getLocation().add(random.nextDouble() * 6 - 3, 0, random.nextDouble() * 6 - 3);
            if (!arena.inside(l) || !l.getBlock().isPassable()) l = entity.getLocation();
            WitherSkeleton m = l.getWorld().spawn(l, WitherSkeleton.class, e -> {
                e.setPersistent(false);
                e.addScoreboardTag(FinalBossPlugin.TAG);
                e.customName(Component.text("خادم الظلام", NamedTextColor.DARK_PURPLE));
            });
            minions.add(m);
            l.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, l, 30, .3, .8, .3, .02);
        }
    }

    private void meteors(List<Player> players) {
        for (Player p : players) {
            Location spot = p.getLocation();
            warn(spot, 3);
            later(30, () -> {
                spot.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, spot, 1);
                spot.getWorld().playSound(spot, Sound.ENTITY_GENERIC_EXPLODE, 2f, .8f);
                for (Player q : players()) {
                    if (q.getLocation().distance(spot) <= 3) {
                        hurt(q, 18);
                        q.setVelocity(new Vector(0, 1, 0));
                    }
                }
            });
        }
    }

    private void blink(Player target) {
        Location behind = target.getLocation()
                .subtract(target.getLocation().getDirection().setY(0).normalize().multiply(2.5));
        sound(Sound.ENTITY_ENDERMAN_TELEPORT, .5f);
        entity.getWorld().spawnParticle(Particle.PORTAL, entity.getLocation(), 80, .8, 1.5, .8);
        entity.teleport(arena.clamp(behind));
        later(12, this::sweep);
    }

    private void pull(Player p, double power) {
        Vector v = entity.getLocation().toVector().subtract(p.getLocation().toVector());
        if (v.lengthSquared() > .01) p.setVelocity(v.normalize().multiply(power));
    }

    private void hurt(Player p, double amount) {
        plugin.abilityHit = true;
        try {
            p.damage(amount, entity);
        } finally {
            plugin.abilityHit = false;
        }
    }

    private void warn(Location c, double radius) {
        for (int t = 0; t < 20; t += 5) {
            later(t, () -> {
                for (int a = 0; a < 360; a += 10) {
                    double r = Math.toRadians(a);
                    c.getWorld().spawnParticle(Particle.DUST, c.clone().add(Math.cos(r) * radius, .2, Math.sin(r) * radius),
                            1, new Particle.DustOptions(Color.fromRGB(0xA855F7), 1.6f));
                }
            });
        }
    }

    private void later(int delay, Runnable task) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (valid() && fighting) task.run();
        }, delay);
    }

    private void aura() {
        Location l = entity.getLocation().add(0, 1.5, 0);
        l.getWorld().spawnParticle(Particle.REVERSE_PORTAL, l, 6 * phase, .9, 1.2, .9, .01);
        if (phase == 3) l.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, l, 6, .8, 1.2, .8, .01);
    }

    private void updateBar() {
        double ratio = Math.max(0, Math.min(1, hp / maxHp()));
        bar.progress((float) ratio);
        NamedTextColor color = phase == 1 ? NamedTextColor.WHITE
                : phase == 2 ? NamedTextColor.BLACK : NamedTextColor.DARK_PURPLE;
        int filled = (int) Math.ceil(ratio * 20);
        bar.name(Component.text(plugin.getConfig().getString("boss.name", "finel Boss"), NamedTextColor.BLACK)
                .append(Component.text("  " + "█".repeat(filled) + "░".repeat(20 - filled), color))
                .append(Component.text("  " + (int) Math.ceil(hp / 2) + "❤", NamedTextColor.WHITE)));
        Set<Player> now = new HashSet<>(players());
        for (Player p : viewers) if (!now.contains(p)) p.hideBossBar(bar);
        for (Player p : now) if (!viewers.contains(p)) p.showBossBar(bar);
        viewers.clear();
        viewers.addAll(now);
    }

    private void sound(Sound s, float pitch) {
        entity.getWorld().playSound(entity.getLocation(), s, 2.5f, pitch);
    }

    private void clearMinions() {
        minions.forEach(Entity::remove);
        minions.clear();
    }

    private void die(Player killer) {
        say("مستحيل... سأعود...");
        sound(Sound.ENTITY_WITHER_DEATH, .6f);
        deathTick = 0;
        fighting = false;
        clearMinions();
        entity.remove();
        plugin.killed(arena, killer);
    }

    void skip() {
        if (dying()) deathTick = 200;
    }

    private void deathAnimation() {
        deathTick += 2;
        model.setDeath(Math.min(1f, deathTick / 200f));
        model.animate(tick, 0, 0);
        Location c = entity.getLocation().add(0, 3, 0);
        if (deathTick % 10 == 0) {
            c.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, c, 40, 1.5, 1.5, 1.5, .08);
            c.getWorld().spawnParticle(Particle.END_ROD, c, 30, .5, 2, .5, .15);
            c.getWorld().playSound(c, Sound.ENTITY_WARDEN_HEARTBEAT, 3f, .5f + deathTick / 200f);
        }
        if (deathTick >= 200) {
            c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 5, 1, 1, 1);
            c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 3f, .5f);
            remove();
        }
    }

    void remove() {
        if (removed) return;
        removed = true;
        viewers.forEach(p -> p.hideBossBar(bar));
        viewers.clear();
        clearMinions();
        model.remove();
        if (!entity.isDead()) entity.remove();
    }
}
