package net.blixsmp.finalboss;

import org.bukkit.Material;

import java.util.*;

/** الألوان: أساسي، ثانوي، زينة، ضوء، زجاج */
final class Themes {
    record Palette(Material main, Material alt, Material accent, Material light, Material glass) {}

    static final Map<String, Palette> ALL = new LinkedHashMap<>();
    static final List<String> DESIGNS = List.of("gothic", "temple", "crystal", "rings", "ruins", "arches", "chaos", "royal");

    private static void add(String name, String main, String alt, String accent, String light, String glass) {
        ALL.put(name, new Palette(Material.valueOf(main), Material.valueOf(alt), Material.valueOf(accent),
                Material.valueOf(light), Material.valueOf(glass + "_STAINED_GLASS")));
    }

    static {
        add("shadow", "POLISHED_BLACKSTONE_BRICKS", "BLACKSTONE", "CRYING_OBSIDIAN", "PEARLESCENT_FROGLIGHT", "PURPLE");
        add("ice", "PACKED_ICE", "SNOW_BLOCK", "BLUE_ICE", "SEA_LANTERN", "LIGHT_BLUE");
        add("black", "DEEPSLATE_TILES", "BLACK_CONCRETE", "POLISHED_BLACKSTONE", "SEA_LANTERN", "BLACK");
        add("nether", "NETHER_BRICKS", "RED_NETHER_BRICKS", "MAGMA_BLOCK", "SHROOMLIGHT", "RED");
        add("blood", "RED_CONCRETE", "RED_NETHER_BRICKS", "REDSTONE_BLOCK", "SHROOMLIGHT", "RED");
        add("end", "PURPUR_BLOCK", "END_STONE_BRICKS", "PURPUR_PILLAR", "PEARLESCENT_FROGLIGHT", "MAGENTA");
        add("ocean", "DARK_PRISMARINE", "PRISMARINE_BRICKS", "PRISMARINE", "SEA_LANTERN", "CYAN");
        add("gold", "SMOOTH_SANDSTONE", "CUT_SANDSTONE", "GOLD_BLOCK", "OCHRE_FROGLIGHT", "YELLOW");
        add("nature", "STONE_BRICKS", "MOSSY_STONE_BRICKS", "MOSS_BLOCK", "VERDANT_FROGLIGHT", "GREEN");
        add("white", "QUARTZ_BRICKS", "SMOOTH_QUARTZ", "CHISELED_QUARTZ_BLOCK", "SEA_LANTERN", "WHITE");
        add("amethyst", "AMETHYST_BLOCK", "CALCITE", "PURPLE_CONCRETE", "PEARLESCENT_FROGLIGHT", "PURPLE");
        add("copper", "WAXED_OXIDIZED_CUT_COPPER", "WAXED_CUT_COPPER", "WAXED_COPPER_BLOCK", "OCHRE_FROGLIGHT", "ORANGE");
        add("deepslate", "DEEPSLATE_BRICKS", "COBBLED_DEEPSLATE", "CHISELED_DEEPSLATE", "SEA_LANTERN", "GRAY");
        add("cherry", "CHERRY_PLANKS", "PINK_TERRACOTTA", "PINK_CONCRETE", "PEARLESCENT_FROGLIGHT", "PINK");
    }
}
