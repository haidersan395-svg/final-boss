package net.blixsmp.finalboss;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** مجسم الزعيم مبني من BlockDisplay بدون أي ريسورس باك. الأمام = +Z ويمين الزعيم = -X */
final class BossModel {
    private boolean resting;
    private float death;
    private enum Group { BODY, HEAD, ARM_R, ARM_L, LEG_R, LEG_L, WING_R, WING_L, SWORD }

    private record Part(BlockDisplay display, Group group, Vector3f center, Vector3f size, Quaternionf rot) {}

    private static final Material ARMOR = Material.POLISHED_BLACKSTONE_BRICKS;
    private static final Material DARK = Material.BLACKSTONE;
    private static final Material CLOTH = Material.PURPLE_CONCRETE;
    private static final Material GOLD = Material.RAW_GOLD_BLOCK;
    private static final Material GLOW = Material.CRYING_OBSIDIAN;
    private static final Material EYE = Material.AMETHYST_BLOCK;
    private static final Material BONE = Material.BONE_BLOCK;
    private static final Material WING = Material.RED_NETHER_BRICKS;

    private final List<Part> parts = new ArrayList<>();
    private final Location origin;
    private final float scale;

    BossModel(Location at, float scale) {
        this.origin = at.clone();
        this.origin.setPitch(0);
        this.scale = scale;
        build();
        animate(0, 0, 0);
    }

    private void build() {
        // الأرجل والمخالب
        for (int s : new int[]{-1, 1}) {
            Group g = s < 0 ? Group.LEG_R : Group.LEG_L;
            box(g, DARK, s * .32f, .65f, 0, .4f, 1.0f, .45f);
            box(g, ARMOR, s * .34f, .2f, .08f, .5f, .35f, .65f);
            box(g, GOLD, s * .32f, .7f, .24f, .3f, .14f, .08f);
            for (int c = -1; c <= 1; c++) box(g, EYE, s * .34f + c * .16f, .07f, .46f, .09f, .12f, .2f);
        }
        // الجسم والدرع
        box(Group.BODY, DARK, 0, 1.45f, 0, .95f, .7f, .55f);
        box(Group.BODY, ARMOR, 0, 2.05f, 0, 1.25f, .65f, .7f);
        box(Group.BODY, GLOW, 0, 2.08f, .34f, .55f, .4f, .1f);
        box(Group.BODY, EYE, 0, 2.1f, .41f, .18f, .18f, .08f, 0, 0, 45);
        box(Group.BODY, GOLD, 0, 1.55f, .3f, 1.0f, .14f, .08f);
        box(Group.BODY, CLOTH, 0, .98f, .31f, .42f, 1.05f, .06f);
        box(Group.BODY, GOLD, 0, .5f, .35f, .2f, .2f, .05f, 0, 0, 45);
        box(Group.BODY, CLOTH, 0, 1.25f, -.42f, 1.05f, 1.9f, .08f, 10, 0, 0);
        for (int s : new int[]{-1, 1}) {
            box(Group.BODY, ARMOR, s * .78f, 2.4f, 0, .62f, .42f, .75f, 0, 0, -s * 14);
            box(Group.BODY, GOLD, s * .9f, 2.68f, .15f, .12f, .36f, .12f, 0, 0, -s * 30);
            box(Group.BODY, GOLD, s * 1.04f, 2.6f, -.18f, .1f, .3f, .1f, 0, 0, -s * 45);
        }
        // الرأس: قناع عظمي وقرون
        box(Group.HEAD, DARK, 0, 2.68f, 0, .6f, .6f, .55f);
        box(Group.HEAD, BONE, 0, 2.74f, .3f, .46f, .42f, .08f);
        box(Group.HEAD, BONE, 0, 2.45f, .31f, .2f, .26f, .07f);
        box(Group.HEAD, EYE, -.12f, 2.73f, .35f, .11f, .06f, .03f, 0, 0, -18);
        box(Group.HEAD, EYE, .12f, 2.73f, .35f, .11f, .06f, .03f, 0, 0, 18);
        box(Group.HEAD, EYE, 0, 2.89f, .35f, .08f, .12f, .03f, 0, 0, 45);
        box(Group.HEAD, ARMOR, 0, 3.08f, 0, .12f, .3f, .12f);
        for (int s : new int[]{-1, 1}) {
            box(Group.HEAD, DARK, s * .43f, 2.96f, 0, .38f, .2f, .2f, 0, 0, s * 22);
            box(Group.HEAD, ARMOR, s * .62f, 3.18f, 0, .17f, .4f, .17f, 0, 0, -s * 12);
            box(Group.HEAD, GOLD, s * .58f, 3.46f, 0, .11f, .28f, .11f, 0, 0, s * 20);
        }
        // الأذرع
        for (int s : new int[]{-1, 1}) {
            Group g = s < 0 ? Group.ARM_R : Group.ARM_L;
            box(g, DARK, s * .88f, 1.95f, 0, .34f, .7f, .38f, 0, 0, s * 12);
            box(g, ARMOR, s * 1.02f, 1.4f, .08f, .42f, .65f, .46f, -12, 0, s * 8);
            box(g, GOLD, s * 1.02f, 1.55f, .1f, .47f, .1f, .5f);
            box(g, s < 0 ? DARK : GLOW, s * 1.08f, 1.0f, .18f, .36f, .3f, .36f);
        }
        for (int c = -1; c <= 1; c++) box(Group.ARM_L, EYE, 1.08f + c * .12f, .78f, .28f, .07f, .24f, .07f, -25, 0, 0);
        // السيف العملاق
        box(Group.SWORD, GOLD, -1.14f, 1.0f, .32f, .2f, .2f, .5f);
        box(Group.SWORD, ARMOR, -1.18f, .93f, .62f, .65f, .2f, .14f);
        box(Group.SWORD, DARK, -1.3f, .68f, 1.25f, .34f, .1f, 1.35f, 20, -10, 0);
        box(Group.SWORD, GLOW, -1.3f, .68f, 1.25f, .18f, .13f, 1.25f, 20, -10, 0);
        box(Group.SWORD, EYE, -1.42f, .42f, 1.97f, .2f, .11f, .3f, 20, -10, 0);
        // أربعة أجنحة
        for (int s : new int[]{-1, 1}) {
            Group g = s < 0 ? Group.WING_R : Group.WING_L;
            box(g, DARK, s * .85f, 2.75f, -.45f, 1.25f, .13f, .13f, 0, 0, s * 35);
            box(g, DARK, s * 1.9f, 2.98f, -.45f, 1.2f, .11f, .11f, 0, 0, -s * 14);
            box(g, WING, s * 1.05f, 2.4f, -.47f, .95f, .85f, .05f, 0, 0, s * 25);
            box(g, WING, s * 1.95f, 2.48f, -.47f, .95f, .9f, .05f, 0, 0, -s * 8);
            for (int f = 0; f < 3; f++) {
                float x = s * (1.25f + f * .55f);
                box(g, DARK, x, 2.35f - f * .03f, -.44f, .08f, 1.15f, .08f, 0, 0, s * (6 + f * 12));
                box(g, GLOW, x, 2.25f + f * .2f, -.42f, .2f, .12f, .05f, 0, 0, s * 40);
            }
            // الجناحين السفليين
            box(g, DARK, s * 1.15f, 1.75f, -.5f, 1.3f, .1f, .1f, 0, 0, -s * 18);
            box(g, WING, s * 1.25f, 1.38f, -.52f, 1.0f, .65f, .05f, 0, 0, -s * 24);
            box(g, GLOW, s * 1.4f, 1.4f, -.48f, .24f, .1f, .04f, 0, 0, s * 30);
        }
    }

    private void box(Group g, Material m, float x, float y, float z, float sx, float sy, float sz) {
        box(g, m, x, y, z, sx, sy, sz, 0, 0, 0);
    }

    private void box(Group g, Material m, float x, float y, float z, float sx, float sy, float sz,
                     float rx, float ry, float rz) {
        BlockDisplay d = origin.getWorld().spawn(origin, BlockDisplay.class, e -> {
            e.setBlock(m.createBlockData());
            e.setPersistent(false);
            e.setTeleportDuration(3);
            e.setInterpolationDuration(3);
            e.setViewRange(2f);
            if (m == GLOW || m == EYE) {
                e.setBrightness(new Display.Brightness(15, 15));
                e.setGlowColorOverride(Color.PURPLE);
            }
        });
        Quaternionf rot = new Quaternionf().rotationXYZ(rad(rx), rad(ry), rad(rz));
        parts.add(new Part(d, g, new Vector3f(x, y, z), new Vector3f(sx, sy, sz), rot));
    }

    private static float rad(float deg) { return (float) Math.toRadians(deg); }

    void move(Location at) {
        Location l = at.clone();
        l.setPitch(0);
        for (Part p : parts) p.display.teleport(l);
    }

    /** walk = سرعة المشي 0..1 ، attack = تقدم الضربة 0..1 */
    void animate(int tick, float walk, float attack) {
        if (resting) { walk = 0; attack = 0; }
        float step = (float) Math.sin(tick * .35) * 28 * walk;
        float flap = (float) Math.sin(tick * .12) * 14;
        float swing = attack > 0 ? (float) Math.sin(attack * Math.PI) * -95 : 0;
        float breathe = (float) Math.sin(tick * .1) * .03f;

        for (Part p : parts) {
            Vector3f pivot = new Vector3f();
            Quaternionf q = new Quaternionf();
            float lift = breathe;
            switch (p.group) {
                case LEG_R -> { pivot.set(-.32f, 1.15f, 0); q.rotationX(rad(step)); lift = 0; }
                case LEG_L -> { pivot.set(.32f, 1.15f, 0); q.rotationX(rad(-step)); lift = 0; }
                case ARM_R, SWORD -> {
                    pivot.set(-.8f, 2.3f, 0);
                    if (!resting) q.rotationX(rad(swing - step * .4f));
                    else if (p.group == Group.ARM_R) q.rotationZ(rad(25)).rotateX(rad(-30));
                }
                case ARM_L -> {
                    pivot.set(.8f, 2.3f, 0);
                    if (resting) q.rotationZ(rad(-25)).rotateX(rad(-30));
                    else q.rotationX(rad(step * .6f));
                }
                case HEAD -> { pivot.set(0, 2.4f, 0); if (resting) q.rotationX(rad(16)); }
                case WING_R -> { pivot.set(-.35f, 2.3f, -.4f); q.rotationY(rad(-flap)); }
                case WING_L -> { pivot.set(.35f, 2.3f, -.4f); q.rotationY(rad(flap)); }
                default -> { }
            }
            Vector3f center = new Vector3f(p.center).sub(pivot);
            q.transform(center);
            center.add(pivot);
            Quaternionf rot = new Quaternionf(q).mul(p.rot);
            if (resting && p.group == Group.SWORD) { // السيف واقف كدامه
                Quaternionf down = new Quaternionf().rotationX(rad(90));
                center = down.transform(new Vector3f(0, 0, p.center.z - .62f)).add(0, 1.45f, .78f);
                rot = down;
            }
            center.add(0, lift, 0);
            Vector3f size = new Vector3f(p.size);
            if (death > 0) { // يرتفع ويرتجف وبعدين يتفتت
                float rise = Math.min(1, death * 2), burst = Math.max(0, death * 2 - 1);
                center.add((float) Math.sin(tick * 1.7 + p.center.y * 9) * .04f * rise, rise, 0);
                Vector3f out = new Vector3f(p.center).sub(0, 1.8f, 0);
                center.add(out.mul(burst * 2.5f));
                rot.rotateXYZ(burst * 4, burst * 3, burst * 2);
                size.mul(1 - burst);
            }
            center.mul(scale);
            size.mul(scale);
            Vector3f half = new Vector3f(size).mul(.5f);
            rot.transform(half);
            center.sub(half);
            p.display.setInterpolationDelay(0);
            p.display.setTransformation(new Transformation(center, rot, size, new Quaternionf()));
        }
    }

    void setResting(boolean value) { resting = value; }

    /** 0..1 */
    void setDeath(float value) { death = value; }

    void remove() {
        parts.forEach(p -> p.display.remove());
        parts.clear();
    }
}
