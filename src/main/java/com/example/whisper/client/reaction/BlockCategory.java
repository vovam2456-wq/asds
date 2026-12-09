package com.example.whisper.client.reaction;

/** Категория добытого блока (по пути идентификатора, без тегов — работает и с модовыми блоками). */
public enum BlockCategory {
    ORE, DEEPSLATE, STONE, EARTH, WOOD, RARE, OTHER;

    /** «Тёмные» и редкие блоки: проверяются первыми. */
    private static final String[] RARE_KEYS = {
            "obsidian", "sculk", "spawner", "amethyst", "reinforced", "bedrock", "ancient_debris",
            "netherite", "blackstone", "basalt", "soul_", "end_portal", "respawn_anchor"};

    public static BlockCategory classify(String path) {
        for (String k : RARE_KEYS) if (path.contains(k)) return RARE;
        if (path.endsWith("_ore")) return ORE;
        if (path.contains("deepslate")) return DEEPSLATE;
        if (path.endsWith("_log") || path.endsWith("_wood") || path.endsWith("_planks")
                || path.endsWith("_stem") || path.endsWith("_hyphae") || path.endsWith("_leaves")
                || path.equals("mangrove_roots")) return WOOD;
        if (path.contains("sandstone")) return STONE;
        if (path.contains("dirt") || path.equals("grass_block") || path.equals("podzol")
                || path.equals("mycelium") || path.contains("mud") || path.contains("sand")
                || path.equals("gravel") || path.equals("clay") || path.contains("snow")
                || path.contains("moss")) return EARTH;
        if (path.contains("stone") || path.contains("andesite") || path.contains("diorite")
                || path.contains("granite") || path.contains("tuff") || path.contains("calcite")
                || path.contains("dripstone") || path.equals("netherrack")) return STONE;
        return OTHER;
    }
}
