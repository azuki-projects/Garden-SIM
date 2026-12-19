package com.azuki.gardensim;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class GardenModels {

    public static final int START_PLOTS = 12;
    public static final int MAX_PLOTS = 50;
    public static final int MAX_STORAGE = 100;
    public static final double HARVEST_ALL_COST = 1_000_000.0;
    public static final int GRID_MIN_COL = 0;
    public static final int GRID_MAX_COL = 9;
    public static final int GRID_MIN_ROW = 0;
    public static final int GRID_MAX_ROW = 4;

    public static boolean isValidFixedPlotCell(int col, int row) {
        return col >= GRID_MIN_COL && col <= GRID_MAX_COL
                && row >= GRID_MIN_ROW && row <= GRID_MAX_ROW;
    }

    public enum Tool {
        PLANT_HARVEST("HAND"),
        WATER("WATER"),
        LOCK("LOCK"),
        INFO("INFO"),
        BUILD_PLOT("BUILD"),
        CLEAR("CLEAR");

        public final String label;
        Tool(String label) { this.label = label; }
    }

    public enum CropType {
        CARROT("Carrot", 5, 20_000L, 0.25f, 0.65f, 34, 1, false, 4, 5, 6, 8, 10),
        RADISH("Radish", 8, 28_000L, 0.18f, 0.48f, 52, 1, false, 16, 17, 18, 20, 22),
        STRAWBERRY("Strawberry", 10, 25_000L, 0.14f, 0.38f, 68, 1, true, 16, 17, 18, 19, 20),
        WHEAT("Wheat", 12, 36_000L, 0.45f, 1.20f, 28, 1, false, 64, 65, 66, 68, 70),
        POTATO("Potato", 14, 40_000L, 0.40f, 1.15f, 34, 1, true, 24, 25, 26, 27, 28),
        TOMATO("Tomato", 16, 46_000L, 0.35f, 0.90f, 48, 1, false, 40, 41, 42, 44, 46),
        CORN("Corn", 22, 58_000L, 0.65f, 1.55f, 42, 2, false, 28, 29, 30, 32, 34),
        EGGPLANT("Eggplant", 26, 65_000L, 0.50f, 1.40f, 50, 2, true, 32, 33, 34, 35, 36),
        CABBAGE("Cabbage", 30, 75_000L, 1.05f, 2.60f, 35, 2, false, 52, 53, 54, 56, 58),
        BLUEBERRY("Blueberry", 36, 82_000L, 0.20f, 0.55f, 155, 3, true, 40, 41, 42, 43, 44),
        PUMPKIN("Pumpkin", 45, 98_000L, 2.80f, 8.40f, 23, 3, true, 0, 1, 2, 3, 4),
        WATERMELON("Watermelon", 65, 120_000L, 4.50f, 14.00f, 20, 4, true, 48, 49, 50, 51, 52),
        PINEAPPLE("Pineapple", 95, 145_000L, 2.40f, 6.80f, 46, 5, 0),
        DRAGON_FRUIT("Dragon Fruit", 135, 175_000L, 1.50f, 4.40f, 98, 6, 1),
        STARFRUIT("Starfruit", 185, 210_000L, 0.90f, 2.80f, 220, 7, 2),
        GOLDEN_MELON("Golden Melon", 260, 250_000L, 6.50f, 19.50f, 45, 8, 3),
        DURIAN("Durian", 360, 290_000L, 3.20f, 9.60f, 128, 9, 4),
        MANGOSTEEN("Mangosteen", 490, 330_000L, 1.10f, 3.40f, 495, 10, 5),
        ROYAL_TRUFFLE("Royal Truffle", 650, 380_000L, 0.65f, 2.10f, 1080, 11, 6),
        CRYSTAL_BERRY("Crystal Berry", 860, 430_000L, 0.45f, 1.45f, 2060, 12, 7),
        MOON_PEACH("Moon Peach", 1150, 490_000L, 1.80f, 5.20f, 750, 13, 8),
        SAFFRON_BLOOM("Saffron Bloom", 1500, 550_000L, 0.25f, 0.85f, 6300, 14, 9),
        SUNBURST_CITRUS("Sunburst Citrus", 1980, 620_000L, 2.60f, 7.80f, 880, 15, 10),
        EMERALD_FIG("Emerald Fig", 2600, 700_000L, 1.40f, 4.20f, 2150, 16, 11),
        PHOENIX_PEPPER("Phoenix Pepper", 3400, 790_000L, 0.80f, 2.40f, 4950, 17, 12),
        CELESTIAL_LOTUS("Celestial Lotus", 4500, 900_000L, 3.50f, 10.50f, 1520, 18, 13),
        YUZU("Yuzu", 5900, 980_000L, 0.90f, 2.70f, 7600, 19, 14),
        LYCHEE("Lychee", 7600, 1_060_000L, 0.50f, 1.60f, 17500, 20, 15),
        KIWI("Kiwi", 9800, 1_140_000L, 0.65f, 2.10f, 16800, 21, 16),
        POMEGRANATE("Pomegranate", 12800, 1_220_000L, 1.30f, 4.00f, 11500, 22, 17),
        PASSIONFRUIT("Passionfruit", 16500, 1_300_000L, 0.70f, 2.30f, 26500, 23, 18),
        PERSIMMON("Persimmon", 21500, 1_380_000L, 1.10f, 3.50f, 23200, 24, 19),
        CLOUDBERRY("Cloudberry", 28000, 1_460_000L, 0.35f, 1.10f, 98000, 25, 20),
        BLACKBERRY("Blackberry", 36500, 1_540_000L, 0.45f, 1.45f, 96000, 26, 21),
        BLOOD_ORANGE("Blood Orange", 47500L, 1_620_000L, 1.60f, 5.00f, 36500L, 27, 22),
        AMBROSIA_MELON("Ambrosia Melon", 62000L, 1_720_000L, 4.50f, 14.00f, 17800L, 28, 23),
        NEBULA_PEAR("Nebula Pear", 450_000L, 1_820_000L, 1.50f, 4.50f, 220_000L, 29, 24),
        CHRONO_BERRY("Chrono Berry", 2_500_000L, 1_920_000L, 0.80f, 2.40f, 3_500_000L, 30, 25),
        SOLAR_MELON("Solar Melon", 15_000_000L, 2_040_000L, 5.00f, 15.00f, 4_200_000L, 31, 26),
        ABYSSAL_GRAPE("Abyssal Grape", 85_000_000L, 2_160_000L, 1.20f, 3.60f, 95_000_000L, 32, 27),
        STARLIGHT_FIG("Starlight Fig", 420_000_000L, 2_280_000L, 2.00f, 6.00f, 280_000_000L, 33, 28),
        ASTRAL_PLUM("Astral Plum", 1_800_000_000L, 2_400_000L, 1.60f, 4.80f, 1_600_000_000L, 34, 29),
        TITAN_PUMPKIN("Titan Pumpkin", 6_500_000_000L, 2_550_000L, 6.00f, 18.00f, 1_400_000_000L, 35, 30),
        PRISM_PINEAPPLE("Prism Pineapple", 14_000_000_000L, 2_700_000L, 3.00f, 9.00f, 6_000_000_000L, 36, 31),
        VOID_DURIAN("Void Durian", 22_000_000_000L, 2_850_000L, 4.00f, 12.00f, 6_500_000_000L, 37, 32),
        INFINITY_PEACH("Infinity Peach", 32_000_000_000L, 3_000_000L, 2.50f, 7.50f, 16_000_000_000L, 38, 33),
        // 10 New High-Tier OP Regular Crops (customArtId 34..43)
        ETERNITY_MELON("Eternity Melon", 65_000_000_000.0, 3_150_000L, 6.00f, 18.00f, 25_000_000_000.0, 39, 34),
        GALAXY_BERRY("Galaxy Berry", 180_000_000_000.0, 3_300_000L, 1.50f, 4.50f, 140_000_000_000.0, 40, 35),
        SUPERNOVA_MANGO("Supernova Mango", 520_000_000_000.0, 3_450_000L, 2.50f, 7.50f, 280_000_000_000.0, 41, 36),
        NEBULA_FIG("Nebula Fig", 1_600_000_000_000.0, 3_600_000L, 2.00f, 6.00f, 1_100_000_000_000.0, 42, 37),
        HYPERION_PEPPER("Hyperion Pepper", 4_800_000_000_000.0, 3_750_000L, 1.80f, 5.40f, 3_800_000_000_000.0, 43, 38),
        QUASAR_CITRUS("Quasar Citrus", 14_000_000_000_000.0, 3_900_000L, 3.20f, 9.60f, 6_500_000_000_000.0, 44, 39),
        CELESTIAL_APPLE("Celestial Apple", 42_000_000_000_000.0, 4_050_000L, 2.80f, 8.40f, 22_000_000_000_000.0, 45, 40),
        COSMIC_COCONUT("Cosmic Coconut", 130_000_000_000_000.0, 4_200_000L, 4.50f, 13.50f, 45_000_000_000_000.0, 46, 41),
        SINGULARITY_GRAPE("Singularity Grape", 400_000_000_000_000.0, 4_400_000L, 2.20f, 6.60f, 280_000_000_000_000.0, 47, 42),
        PARADISE_LOTUS("Paradise Lotus", 1_200_000_000_000_000.0, 4_600_000L, 4.00f, 12.00f, 550_000_000_000_000.0, 48, 43),
        // 5 Super OP Admin-Exclusive Limited Seeds (customArtId 44..48)
        DIVINE_WORLDTREE("Worldtree Fruit", 500_000_000_000_000.0, 4_800_000L, 8.00f, 25.00f, 500_000_000_000_000_000.0, 1, 44, true),
        QUANTUM_BERRY("Quantum Berry", 2_000_000_000_000_000.0, 5_000_000L, 3.00f, 9.50f, 4_000_000_000_000_000_000.0, 1, 45, true),
        CHRONO_PUMPKIN("Chrono Pumpkin", 10_000_000_000_000_000.0, 5_200_000L, 12.00f, 36.00f, 18_000_000_000_000_000_000.0, 1, 46, true),
        OMNIVERSE_APPLE("Omniverse Apple", 50_000_000_000_000_000.0, 5_400_000L, 6.00f, 18.00f, 250_000_000_000_000_000_000.0, 1, 47, true),
        GENESIS_PEACH("Genesis Peach", 250_000_000_000_000_000.0, 5_600_000L, 9.00f, 28.00f, 2_500_000_000_000_000_000_000.0, 1, 48, true);

        public final String displayName;
        public final double seedCost;
        public final long growMs;
        public final float minWeightKg;
        public final float maxWeightKg;
        public final double pricePerKg;
        public final int unlockLevel;
        public final boolean useExtrasSheet;
        public final int sproutTile;
        public final int midTile;
        public final int ripeTile;
        public final int itemTile;
        public final int pouchTile;
        public final int customArtId;
        public final boolean isLimited;

        CropType(String displayName, double seedCost, long growMs, float minWeightKg, float maxWeightKg,
                 double pricePerKg, int unlockLevel, boolean useExtrasSheet,
                 int sproutTile, int midTile, int ripeTile, int itemTile, int pouchTile) {
            this(displayName, seedCost, growMs, minWeightKg, maxWeightKg, pricePerKg, unlockLevel,
                    useExtrasSheet, sproutTile, midTile, ripeTile, itemTile, pouchTile, -1, false);
        }

        CropType(String displayName, double seedCost, long growMs, float minWeightKg, float maxWeightKg,
                 double pricePerKg, int unlockLevel, int customArtId) {
            this(displayName, seedCost, growMs, minWeightKg, maxWeightKg, pricePerKg, unlockLevel,
                    false, -1, -1, -1, -1, -1, customArtId, false);
        }

        CropType(String displayName, double seedCost, long growMs, float minWeightKg, float maxWeightKg,
                 double pricePerKg, int unlockLevel, int customArtId, boolean isLimited) {
            this(displayName, seedCost, growMs, minWeightKg, maxWeightKg, pricePerKg, unlockLevel,
                    false, -1, -1, -1, -1, -1, customArtId, isLimited);
        }

        CropType(String displayName, double seedCost, long growMs, float minWeightKg, float maxWeightKg,
                 double pricePerKg, int unlockLevel, boolean useExtrasSheet,
                 int sproutTile, int midTile, int ripeTile, int itemTile, int pouchTile,
                 int customArtId, boolean isLimited) {
            this.displayName = displayName;
            this.seedCost = seedCost;
            this.growMs = growMs;
            this.minWeightKg = minWeightKg;
            this.maxWeightKg = maxWeightKg;
            this.pricePerKg = pricePerKg;
            this.unlockLevel = unlockLevel;
            this.useExtrasSheet = useExtrasSheet;
            this.sproutTile = sproutTile;
            this.midTile = midTile;
            this.ripeTile = ripeTile;
            this.itemTile = itemTile;
            this.pouchTile = pouchTile;
            this.customArtId = customArtId;
            this.isLimited = isLimited;
        }
    }

    public static List<CropType> getShopSeedCrops() {
        List<CropType> list = new ArrayList<>();
        for (CropType ct : CropType.values()) {
            if (!ct.isLimited) list.add(ct);
        }
        return list;
    }

    public static List<CropType> getLimitedSeedCrops() {
        List<CropType> list = new ArrayList<>();
        for (CropType ct : CropType.values()) {
            if (ct.isLimited) list.add(ct);
        }
        return list;
    }

    public enum PixelEmoji {
        HAPPY(":happy:", "Happy", 0),
        LOVE(":love:", "Love", 1),
        STAR(":star:", "Star", 2),
        FIRE(":fire:", "Fire", 3),
        LEAF(":leaf:", "Sprout", 4),
        SUN(":sun:", "Sun", 5),
        RAIN(":rain:", "Rain", 6),
        COIN(":coin:", "Coin", 7),
        CROWN(":crown:", "Crown", 8),
        GG(":gg:", "GG", 9);

        public final String code;
        public final String label;
        public final int spriteCol;

        PixelEmoji(String code, String label, int spriteCol) {
            this.code = code;
            this.label = label;
            this.spriteCol = spriteCol;
        }

        public static PixelEmoji findByCode(String token) {
            if (token == null) return null;
            for (PixelEmoji e : values()) {
                if (e.code.equals(token)) return e;
            }
            return null;
        }
    }

    public enum DecorType {
        PICKET_FENCE("Wood Fence", 12, true, 29),
        FLOWER_PATCH("Flower Bed", 15, true, 30),
        SUNFLOWER("Sunflower", 18, false, 83),
        HAY_BALE("Hay Bale", 20, false, 97),
        BERRY_BUSH("Berry Bush", 22, false, 78),
        WATER_BARREL("Oak Barrel", 24, false, 85),
        GARDEN_LANTERN("Lantern", 25, true, 31),
        PINE_TREE("Pine Tree", 35, false, 27),
        STONE_PILE("Garden Rocks", 14, false, 89);

        public final String displayName;
        public final int cost;
        public final boolean useExtrasSheet;
        public final int tileId;

        DecorType(String displayName, int cost, boolean useExtrasSheet, int tileId) {
            this.displayName = displayName;
            this.cost = cost;
            this.useExtrasSheet = useExtrasSheet;
            this.tileId = tileId;
        }
    }

    public enum InvKind {
        SEED,
        COMPOST,
        DECOR,
        SPRINKLER
    }

    public static final class InvSlot {
        public final InvKind kind;
        public final int itemIndex;

        public InvSlot(InvKind kind, int itemIndex) {
            this.kind = kind;
            this.itemIndex = itemIndex;
        }

        public boolean matches(InvKind k, int idx) {
            return kind == k && itemIndex == idx;
        }
    }

    public static final class DecorProp {
        public final DecorType type;
        public float gridX; // In plot-width units relative to farm origin
        public float gridY; // In plot-height units relative to farm origin

        public DecorProp(DecorType type, float gridX, float gridY) {
            this.type = type;
            this.gridX = gridX;
            this.gridY = gridY;
        }
    }

    public enum QualityTier {
        LIGHT("SMALL", 0.85f, 0xffd0d7c7),
        NORMAL("FRESH", 1.00f, 0xffffffff),
        PLUMP("PLUMP", 1.25f, 0xffa7f086),
        GIANT("GIANT!", 1.75f, 0xffffd859);

        public final String tag;
        public final float priceMultiplier;
        public final int color;

        QualityTier(String tag, float priceMultiplier, int color) {
            this.tag = tag;
            this.priceMultiplier = priceMultiplier;
            this.color = color;
        }
    }

    public static final long MUTATION_MASK_ALL = 0x7FFFFFFFFL;
    public static final long MUTATION_MASK_OP = 0x3FF00000L;
    public static final long MUTATION_MASK_LIMITED = 0x7C0000000L;

    public enum MutationType {
        WET("Wet", "WET", 1.5f, 0xff4cc4ff, 0xffc2f0ff),
        CHILLED("Chilled", "CHILL", 2.0f, 0xff7ae8ff, 0xffe8fcff),
        SUNLIT("Sunlit", "SUN", 2.0f, 0xffffd64a, 0xfffff6b3),
        HONEYGLAZED("Honeyglazed", "HONEY", 2.5f, 0xffffaa2b, 0xffffe599),
        STARSTRUCK("Starstruck", "STAR", 3.0f, 0xffb894ff, 0xfffff5a6),
        BLOODLIT("Bloodlit", "BLOOD", 3.5f, 0xffff4255, 0xffffa6b0),
        SHOCKED("Shocked", "SHOCK", 4.0f, 0xff52f2ff, 0xffffff7a),
        AURORA("Aurora", "AURORA", 5.0f, 0xff54ffad, 0xffb085ff),
        PRISMATIC("Prismatic", "PRISM", 6.0f, 0xffff6ec7, 0xff70f8ff),
        CELESTIAL("Celestial", "CELES", 8.0f, 0xfffff078, 0xffffffff),
        DEWKISSED("Dewkissed", "DEW", 1.8f, 0xff66f0c8, 0xffd9fff4),
        MOSSY("Mossy", "MOSS", 2.2f, 0xff6cd94c, 0xffc8ff9e),
        WINDSWEPT("Windswept", "WIND", 2.5f, 0xff8ee8d8, 0xffe6fffb),
        BLOSSOMED("Blossomed", "PETAL", 3.0f, 0xffff94c2, 0xffffe6f2),
        SANDWASHED("Sandwashed", "SAND", 3.2f, 0xffe8c068, 0xfffff0ba),
        GLACIAL("Glacial", "ICE", 4.5f, 0xff63d4ff, 0xffffffff),
        MAGMA("Magma", "MAGMA", 5.5f, 0xffff6229, 0xffffd65c),
        METEORIC("Meteoric", "METEOR", 7.0f, 0xffff8e42, 0xfffff2a6),
        SOLARFLARE("Solarflare", "SOLAR", 9.0f, 0xffffc42e, 0xffffffff),
        VOIDBORN("Voidborn", "VOID", 10.0f, 0xffb45cff, 0xffe8c2ff),
        // 10 OP Mutations (ordinals 20..29)
        SUPERNOVA("Supernova", "NOVA", 15.0f, 0xffff7a2e, 0xfffffae0),
        QUANTUM("Quantum", "QTM", 22.0f, 0xff36f0ff, 0xffb58eff),
        ASTRAL_CORE("Astral Core", "ASTRAL", 35.0f, 0xffa890ff, 0xfff5e8ff),
        CHRONOSHIFT("Chronoshift", "CHRONO", 50.0f, 0xffffd24d, 0xff7ae8ff),
        HYPERION("Hyperion", "HYPER", 75.0f, 0xffff552e, 0xffffe47a),
        SINGULARITY("Singularity", "SING", 110.0f, 0xffa64aff, 0xffff9eff),
        DIVINE_GRACE("Divine Grace", "DIVINE", 160.0f, 0xfffff08a, 0xffffffff),
        OMEGA_SURGE("Omega Surge", "OMEGA", 250.0f, 0xff3de8ff, 0xffff5cd6),
        INFINITE("Infinite", "INF", 400.0f, 0xff7affea, 0xfffff280),
        GENESIS("Genesis", "GEN", 750.0f, 0xffff77cc, 0xffffffb8),
        // 5 Admin-Exclusive Limited Mutations (ordinals 30..34)
        SUPERCHARGED("Supercharged", "SUPR", 1200.0f, 0xff6eeeff, 0xfffff088, true),
        CYCLONIC("Cyclonic", "CYCL", 1500.0f, 0xffa6e8ff, 0xffffffff, true),
        SOLAR_BLAZED("Solar Blazed", "BLAZE", 2000.0f, 0xffff8833, 0xfffff599, true),
        METEOR_STRUCK("Meteor Struck", "MSTRK", 3000.0f, 0xffff5e2e, 0xffffd866, true),
        ABYSSAL_RIFT("Abyssal Rift", "ABYSS", 5000.0f, 0xffc85cff, 0xffffa6ff, true);

        public final String displayName;
        public final String shortTag;
        public final float multiplier;
        public final int primaryColor;
        public final int secondaryColor;
        public final boolean isLimited;

        MutationType(String displayName, String shortTag, float multiplier, int primaryColor, int secondaryColor) {
            this(displayName, shortTag, multiplier, primaryColor, secondaryColor, false);
        }

        MutationType(String displayName, String shortTag, float multiplier, int primaryColor, int secondaryColor, boolean isLimited) {
            this.displayName = displayName;
            this.shortTag = shortTag;
            this.multiplier = multiplier;
            this.primaryColor = primaryColor;
            this.secondaryColor = secondaryColor;
            this.isLimited = isLimited;
        }

        public long bit() {
            return 1L << ordinal();
        }

        public static boolean has(long mask, MutationType type) {
            return (mask & type.bit()) != 0L;
        }

        public static int count(long mask) {
            return Long.bitCount(mask & MUTATION_MASK_ALL);
        }

        public static double computeMultiplier(long mask) {
            long clean = mask & MUTATION_MASK_ALL;
            if (clean == 0L) return 1.0;
            double mult = 1.0;
            for (MutationType m : values()) {
                if ((clean & m.bit()) != 0L) {
                    mult *= m.multiplier;
                }
            }
            return mult;
        }

        public static String formatMultiplier(double mult) {
            if (mult >= 100.0) return String.format(java.util.Locale.US, "x%.0f", mult);
            if (Math.abs(mult - Math.round(mult)) < 0.05) {
                return String.format(java.util.Locale.US, "x%.0f", mult);
            }
            return String.format(java.util.Locale.US, "x%.1f", mult);
        }

        public static String formatTags(long mask, int maxShown) {
            long clean = mask & MUTATION_MASK_ALL;
            if (clean == 0L) return "";
            StringBuilder sb = new StringBuilder();
            int shown = 0;
            int total = count(clean);
            for (MutationType m : values()) {
                if ((clean & m.bit()) != 0L) {
                    if (shown < maxShown) {
                        if (sb.length() > 0) sb.append(", ");
                        sb.append(m.displayName);
                        shown++;
                    }
                }
            }
            if (total > shown) {
                sb.append(" +").append(total - shown);
            }
            return sb.toString();
        }
    }

    public enum WorldEventType {
        RAINSTORM("RAINSTORM", "Auto-waters + 1.35x grow | Wet (1.5x)", 1.35f, 1.00f, 75_000L,
                MutationType.WET, 0.56f, 4500L, true, 1, 0x241c3b57),
        FROST_CHILL("FROST CHILL", "Crisp frost air | Chilled (2x)", 0.95f, 1.08f, 65_000L,
                MutationType.CHILLED, 0.46f, 5000L, false, 1, 0x2278d8ff),
        GOLDEN_HOUR("GOLDEN SUN", "1.20x grow & +20% sell | Sunlit (2x)", 1.20f, 1.20f, 75_000L,
                MutationType.SUNLIT, 0.48f, 5000L, false, 2, 0x22ff9e38),
        HONEY_BREEZE("HONEY BREEZE", "Sweet nectar wind | Honeyglazed (2.5x)", 1.15f, 1.10f, 65_000L,
                MutationType.HONEYGLAZED, 0.42f, 5200L, false, 2, 0x20ffbe3b),
        STARRY_NIGHT("STARFALL", "+Giant luck | Starstruck (3x)", 1.05f, 1.10f, 75_000L,
                MutationType.STARSTRUCK, 0.36f, 5200L, false, 3, 0x38101638),
        BLOOD_MOON("BLOOD MOON", "Crimson harvest | Bloodlit (3.5x)", 1.25f, 1.18f, 60_000L,
                MutationType.BLOODLIT, 0.32f, 5500L, false, 3, 0x2e5e0f1c),
        THUNDERSTORM("THUNDER", "Auto-waters + 1.5x grow | Shocked (4x)", 1.50f, 1.15f, 60_000L,
                MutationType.SHOCKED, 0.28f, 5500L, true, 1, 0x30162742),
        AURORA_SKIES("AURORA", "Polar ribbons 1.3x grow | Aurora (5x)", 1.30f, 1.22f, 55_000L,
                MutationType.AURORA, 0.24f, 5800L, false, 3, 0x24124034),
        RAINBOW_PRISM("PRISM RAIN", "Spectral mist +25% sell | Prismatic (6x)", 1.35f, 1.25f, 50_000L,
                MutationType.PRISMATIC, 0.20f, 6000L, false, 2, 0x1c693678),
        CELESTIAL_ECLIPSE("ECLIPSE", "Cosmic 1.6x grow +30% sell | Celestial (8x)", 1.60f, 1.30f, 45_000L,
                MutationType.CELESTIAL, 0.16f, 6500L, false, 3, 0x3a1c1230),
        MORNING_MIST("MORNING MIST", "Auto-waters + gentle mist | Dewkissed (1.8x)", 1.15f, 1.05f, 70_000L,
                MutationType.DEWKISSED, 0.50f, 4600L, true, 1, 0x1e5cb8a4),
        FOREST_SPORES("SPORE BLOOM", "Lush spores 1.25x grow | Mossy (2.2x)", 1.25f, 1.08f, 65_000L,
                MutationType.MOSSY, 0.44f, 4900L, false, 0, 0x1e38752c),
        GALE_WINDS("GALE WINDS", "Fresh gusts 1.3x grow | Windswept (2.5x)", 1.30f, 1.10f, 60_000L,
                MutationType.WINDSWEPT, 0.40f, 5000L, false, 1, 0x1a78c4cf),
        SAKURA_BREEZE("SAKURA WIND", "Petal breeze +15% sell | Blossomed (3x)", 1.18f, 1.15f, 65_000L,
                MutationType.BLOSSOMED, 0.36f, 5200L, false, 2, 0x20ff8ec2),
        DESERT_MIRAGE("HEAT MIRAGE", "Sun-baked glow +18% sell | Sandwashed (3.2x)", 1.12f, 1.18f, 60_000L,
                MutationType.SANDWASHED, 0.34f, 5400L, false, 2, 0x22e8a438),
        BLIZZARD_GUST("BLIZZARD", "Deep freeze +22% sell | Glacial (4.5x)", 0.90f, 1.22f, 55_000L,
                MutationType.GLACIAL, 0.28f, 5600L, false, 1, 0x2c64b4f5),
        VOLCANIC_ASH("ASH FALL", "Warm volcanic soil 1.4x grow | Magma (5.5x)", 1.40f, 1.20f, 55_000L,
                MutationType.MAGMA, 0.24f, 5800L, false, 2, 0x286e2010),
        METEOR_SHOWER("METEOR RAIN", "+Giant luck & 1.35x grow | Meteoric (7x)", 1.35f, 1.26f, 50_000L,
                MutationType.METEORIC, 0.20f, 6000L, false, 3, 0x2c201640),
        SOLAR_FLARE("SOLAR FLARE", "Radiant 1.55x grow +28% sell | Solarflare (9x)", 1.55f, 1.28f, 48_000L,
                MutationType.SOLARFLARE, 0.16f, 6400L, false, 2, 0x28ffb82e),
        VOID_RIFT("VOID RIFT", "Cosmic rift +35% sell | Voidborn (10x)", 1.45f, 1.35f, 45_000L,
                MutationType.VOIDBORN, 0.14f, 6600L, false, 3, 0x361c0a33),
        // 10 New OP World Events (ordinals 20..29)
        SUPERNOVA_BURST("SUPERNOVA", "Stellar shockwave 1.7x grow +40% sell | Supernova (15x)", 1.70f, 1.40f, 46_000L,
                MutationType.SUPERNOVA, 0.18f, 5200L, false, 2, 0x2aff6a1f),
        QUANTUM_STORM("QUANTUM STORM", "Auto-waters + 1.85x grow | Quantum (22x)", 1.85f, 1.45f, 45_000L,
                MutationType.QUANTUM, 0.16f, 5200L, true, 1, 0x28184566),
        ASTRAL_CONVERGENCE("ASTRAL ALIGN", "+Giant luck +55% sell | Astral Core (35x)", 1.75f, 1.55f, 45_000L,
                MutationType.ASTRAL_CORE, 0.15f, 5400L, false, 3, 0x2c2b1e5c),
        CHRONO_SURGE("CHRONO SURGE", "Time warp 2.1x grow +60% sell | Chronoshift (50x)", 2.10f, 1.60f, 44_000L,
                MutationType.CHRONOSHIFT, 0.14f, 5400L, false, 2, 0x24ffcf40),
        HYPERION_DAWN("HYPERION DAWN", "Sunfire 2.0x grow +75% sell | Hyperion (75x)", 2.00f, 1.75f, 44_000L,
                MutationType.HYPERION, 0.13f, 5600L, false, 2, 0x2eff5018),
        SINGULARITY_WELL("SINGULARITY", "Gravity pulse +90% sell | Singularity (110x)", 1.90f, 1.90f, 42_000L,
                MutationType.SINGULARITY, 0.12f, 5600L, false, 3, 0x361e0936),
        DIVINE_BLESSING("DIVINE GRACE", "Auto-waters + 2.25x grow +110% sell | Divine (160x)", 2.25f, 2.10f, 42_000L,
                MutationType.DIVINE_GRACE, 0.12f, 5500L, true, 2, 0x24fff282),
        OMEGA_TEMPEST("OMEGA TEMPEST", "Auto-waters + 2.5x grow +140% sell | Omega (250x)", 2.50f, 2.40f, 40_000L,
                MutationType.OMEGA_SURGE, 0.11f, 5500L, true, 1, 0x2e1f1c52),
        INFINITY_AURORA("INFINITY SKY", "Prism vortex 2.75x grow +180% sell | Infinite (400x)", 2.75f, 2.80f, 38_000L,
                MutationType.INFINITE, 0.10f, 5600L, false, 3, 0x2629695e),
        GENESIS_OVERDRIVE("GENESIS DAWN", "OP Cosmic bloom 3.2x grow +250% sell | Genesis (750x)", 3.20f, 3.50f, 36_000L,
                MutationType.GENESIS, 0.10f, 5500L, true, 3, 0x2eff70c4),
        // 5 Admin-Exclusive Limited Plot Events (ordinals 30..34)
        ADMIN_SUPER_THUNDER("SUPER THUNDER", "Plot lightning strikes R:1.65 | Supercharged (1200x)", 3.50f, 2.50f, 90_000L,
                MutationType.SUPERCHARGED, 0.85f, 2400L, true, 1, 0x2a183b66, true, 1.65f),
        ADMIN_TORNADO("TORNADO", "Storm funnel roams plots R:1.45 | Cyclonic (1500x)", 3.40f, 2.80f, 90_000L,
                MutationType.CYCLONIC, 0.80f, 1800L, false, 1, 0x22263847, true, 1.45f),
        ADMIN_SOLAR_ERUPTION("SOLAR ERUPTION", "Plot sun-plasma pillars R:1.75 | Solar Blazed (2000x)", 3.80f, 3.20f, 90_000L,
                MutationType.SOLAR_BLAZED, 0.82f, 2200L, false, 2, 0x28ff6b1a, true, 1.75f),
        ADMIN_METEOR_IMPACT("METEOR IMPACT", "Plot meteor craters R:1.85 | Meteor Struck (3000x)", 3.60f, 3.60f, 90_000L,
                MutationType.METEOR_STRUCK, 0.86f, 2500L, false, 3, 0x2e4a1c12, true, 1.85f),
        ADMIN_VOID_VORTEX("VOID VORTEX", "Plot abyssal rift R:1.80 | Abyssal Rift (5000x)", 4.20f, 4.50f, 90_000L,
                MutationType.ABYSSAL_RIFT, 0.88f, 2100L, true, 3, 0x36240c42, true, 1.80f);

        public final String label;
        public final String effectText;
        public final float growMultiplier;
        public final float sellMultiplier;
        public final long durationMs;
        public final MutationType mutation;
        public final float mutationChance;
        public final long mutateIntervalMs;
        public final boolean autoWaters;
        public final int iconCol;
        public final int tintColor;
        public final boolean isLimited;
        public final float radiusPlots;

        WorldEventType(String label, String effectText, float growMultiplier, float sellMultiplier,
                       long durationMs, MutationType mutation, float mutationChance,
                       long mutateIntervalMs, boolean autoWaters, int iconCol, int tintColor) {
            this(label, effectText, growMultiplier, sellMultiplier, durationMs, mutation,
                    mutationChance, mutateIntervalMs, autoWaters, iconCol, tintColor, false, 0f);
        }

        WorldEventType(String label, String effectText, float growMultiplier, float sellMultiplier,
                       long durationMs, MutationType mutation, float mutationChance,
                       long mutateIntervalMs, boolean autoWaters, int iconCol, int tintColor,
                       boolean isLimited, float radiusPlots) {
            this.label = label;
            this.effectText = effectText;
            this.growMultiplier = growMultiplier;
            this.sellMultiplier = sellMultiplier;
            this.durationMs = durationMs;
            this.mutation = mutation;
            this.mutationChance = mutationChance;
            this.mutateIntervalMs = mutateIntervalMs;
            this.autoWaters = autoWaters;
            this.iconCol = iconCol;
            this.tintColor = tintColor;
            this.isLimited = isLimited;
            this.radiusPlots = radiusPlots;
        }
    }

    public static List<WorldEventType> getRegularEvents() {
        List<WorldEventType> out = new ArrayList<>();
        for (WorldEventType t : WorldEventType.values()) {
            if (!t.isLimited) out.add(t);
        }
        return out;
    }

    public static List<WorldEventType> getLimitedAdminEvents() {
        List<WorldEventType> out = new ArrayList<>();
        for (WorldEventType t : WorldEventType.values()) {
            if (t.isLimited) out.add(t);
        }
        return out;
    }

    public static final class WorldPhenomenon {
        public final WorldEventType type;
        public float gridX; // Plot-grid X coordinate (0..10), anchored to farm world
        public float gridY; // Plot-grid Y coordinate (0..5), anchored to farm world
        public float vx;
        public float vy;
        public final long createdAtMs;
        public long expiresAtMs;
        public long nextTickAtMs;
        public final int seed;

        public WorldPhenomenon(WorldEventType type, float gridX, float gridY, float vx, float vy,
                               long createdAtMs, long expiresAtMs, long nextTickAtMs, int seed) {
            this.type = type;
            this.gridX = gridX;
            this.gridY = gridY;
            this.vx = vx;
            this.vy = vy;
            this.createdAtMs = createdAtMs;
            this.expiresAtMs = expiresAtMs;
            this.nextTickAtMs = nextTickAtMs;
            this.seed = seed;
        }
    }

    public static final class ActiveEvent {
        public final WorldEventType type;
        public final long startedAtMs;
        public long endsAtMs;
        public long lastMutateAtMs;

        public ActiveEvent(WorldEventType type, long startedAtMs, long endsAtMs) {
            this.type = type;
            this.startedAtMs = startedAtMs;
            this.endsAtMs = endsAtMs;
            this.lastMutateAtMs = startedAtMs;
        }

        public long remainingMs(long nowMs) {
            return Math.max(0L, endsAtMs - nowMs);
        }

        public String formatRemaining(long nowMs) {
            long sec = (remainingMs(nowMs) + 999L) / 1000L;
            long m = sec / 60L;
            long s = sec % 60L;
            return String.format(java.util.Locale.US, "%d:%02d", m, s);
        }
    }

    public enum SprinklerType {
        BASIC("Basic Sprinkler", 75, 1.35f, 120_000L, 0.40f, 0.25f, 0.08f, 0xff7da6b8, 0xffd2f3ff),
        COPPER("Copper Sprinkler", 220, 1.85f, 180_000L, 0.70f, 0.48f, 0.13f, 0xffd17c47, 0xffffcfa6),
        SILVER("Silver Sprinkler", 550, 2.45f, 240_000L, 1.05f, 0.80f, 0.18f, 0xffc7d9e8, 0xffffffff),
        GOLD("Gold Sprinkler", 1400, 3.15f, 300_000L, 1.55f, 1.25f, 0.24f, 0xffffc83d, 0xfffff29e),
        GRANDMASTER("Master Sprinkler", 3200, 4.00f, 420_000L, 2.25f, 1.85f, 0.32f, 0xff73f2ff, 0xffffeb7a);

        public final String displayName;
        public final int cost;
        public final float radiusPlots;
        public final long durationMs;
        public final float speedBonus;
        public final float weightBonus;
        public final float sizeScaleBonus;
        public final int primaryColor;
        public final int accentColor;

        SprinklerType(String displayName, int cost, float radiusPlots, long durationMs,
                      float speedBonus, float weightBonus, float sizeScaleBonus,
                      int primaryColor, int accentColor) {
            this.displayName = displayName;
            this.cost = cost;
            this.radiusPlots = radiusPlots;
            this.durationMs = durationMs;
            this.speedBonus = speedBonus;
            this.weightBonus = weightBonus;
            this.sizeScaleBonus = sizeScaleBonus;
            this.primaryColor = primaryColor;
            this.accentColor = accentColor;
        }
    }

    public static final class PlacedSprinkler {
        public final SprinklerType type;
        public float gridX; // Plot-grid X coordinate (0..10 inside plot bed)
        public float gridY; // Plot-grid Y coordinate (0..5 inside plot bed)
        public long endsAtMs;

        public PlacedSprinkler(SprinklerType type, float gridX, float gridY, long endsAtMs) {
            this.type = type;
            this.gridX = gridX;
            this.gridY = gridY;
            this.endsAtMs = endsAtMs;
        }

        public boolean coversPlot(int col, int row) {
            float dx = (col + 0.5f) - gridX;
            float dy = (row + 0.5f) - gridY;
            return Math.hypot(dx, dy) <= type.radiusPlots;
        }

        public String formatRemaining(long nowMs) {
            long sec = Math.max(0L, (endsAtMs - nowMs + 999L) / 1000L);
            return String.format(java.util.Locale.US, "%d:%02d", sec / 60L, sec % 60L);
        }
    }

    public static final class SprinklerEffect {
        public final int count;
        public final float speedMultiplier;
        public final float weightMultiplier;
        public final float cropVisualScale;
        public final float luckBonus;

        public SprinklerEffect(int count, float speedMultiplier, float weightMultiplier,
                               float cropVisualScale, float luckBonus) {
            this.count = count;
            this.speedMultiplier = speedMultiplier;
            this.weightMultiplier = weightMultiplier;
            this.cropVisualScale = cropVisualScale;
            this.luckBonus = luckBonus;
        }
    }

    public static SprinklerEffect computePlotSprinklerEffect(List<PlacedSprinkler> sprinklers,
                                                             int col, int row, long nowMs) {
        if (sprinklers == null || sprinklers.isEmpty()) {
            return new SprinklerEffect(0, 1.0f, 1.0f, 1.0f, 0f);
        }
        int count = 0;
        float speedSum = 0f;
        float weightSum = 0f;
        float sizeSum = 0f;
        for (PlacedSprinkler sp : sprinklers) {
            if (nowMs < sp.endsAtMs && sp.coversPlot(col, row)) {
                count++;
                speedSum += sp.type.speedBonus;
                weightSum += sp.type.weightBonus;
                sizeSum += sp.type.sizeScaleBonus;
            }
        }
        if (count == 0) {
            return new SprinklerEffect(0, 1.0f, 1.0f, 1.0f, 0f);
        }
        float visualScale = 1.0f + Math.min(0.68f, sizeSum);
        float luck = Math.min(0.45f, count * 0.08f + weightSum * 0.05f);
        return new SprinklerEffect(count, 1.0f + speedSum, 1.0f + weightSum, visualScale, luck);
    }

    public static float computeEventsGrowMultiplier(List<ActiveEvent> activeEvents, WeatherType fallbackWeather) {
        if (activeEvents == null || activeEvents.isEmpty()) {
            return fallbackWeather != null ? fallbackWeather.growMultiplier : 1.0f;
        }
        float mult = 1.0f;
        for (ActiveEvent ev : activeEvents) {
            mult *= ev.type.growMultiplier;
        }
        return Math.max(0.65f, Math.min(4.5f, mult));
    }

    public static double computeEventsSellMultiplier(List<ActiveEvent> activeEvents, WeatherType fallbackWeather) {
        if (activeEvents == null || activeEvents.isEmpty()) {
            return fallbackWeather != null ? fallbackWeather.sellMultiplier : 1.0;
        }
        double mult = 1.0;
        for (ActiveEvent ev : activeEvents) {
            mult *= ev.type.sellMultiplier;
        }
        return Math.min(5.0, mult);
    }

    public static boolean hasAutoWaterEvent(List<ActiveEvent> activeEvents, WeatherType fallbackWeather) {
        if (activeEvents != null && !activeEvents.isEmpty()) {
            for (ActiveEvent ev : activeEvents) {
                if (ev.type.autoWaters) return true;
            }
            return false;
        }
        return fallbackWeather == WeatherType.RAINY;
    }

    public enum WeatherType {
        SUNNY("SUNNY", "Normal growth", 1.0f, 1.0f, 0),
        RAINY("RAINY", "Auto-waters + 1.35x speed", 1.35f, 1.0f, 1),
        GOLDEN_HOUR("GOLDEN", "+20% Market value!", 1.15f, 1.20f, 2),
        STARRY_NIGHT("NIGHT", "+Giant crop luck!", 0.95f, 1.10f, 3);

        public final String label;
        public final String effectText;
        public final float growMultiplier;
        public final float sellMultiplier;
        public final int iconCol;

        WeatherType(String label, String effectText, float growMultiplier, float sellMultiplier, int iconCol) {
            this.label = label;
            this.effectText = effectText;
            this.growMultiplier = growMultiplier;
            this.sellMultiplier = sellMultiplier;
            this.iconCol = iconCol;
        }
    }

    public enum BasketTier {
        WOVEN("Woven Basket", 15.0f, 0),
        OAK_CRATE("Oak Crate", 30.0f, 120),
        WHEELBARROW("Wheelbarrow", 55.0f, 280),
        FARM_CART("Farm Cart", 95.0f, 520),
        GRAND_WAGON("Grand Wagon", 160.0f, 900);

        public final String title;
        public final float maxKg;
        public final int upgradeCost;

        BasketTier(String title, float maxKg, int upgradeCost) {
            this.title = title;
            this.maxKg = maxKg;
            this.upgradeCost = upgradeCost;
        }
    }

    public static final class PlotState {
        public int col;
        public int row;
        public int cropIndex = -1;
        public float progress = 0f;
        public boolean watered = false;
        public boolean fertilized = false;
        public boolean hasWeed = false;
        public long mutationsMask = 0L;
        public boolean locked = false;

        public PlotState(int col, int row) {
            this.col = col;
            this.row = row;
        }

        public boolean isEmpty() {
            return cropIndex < 0;
        }

        public boolean isRipe() {
            return cropIndex >= 0 && progress >= 1f;
        }
    }

    public static final class HarvestItem {
        public final CropType type;
        public final float weightKg;
        public final QualityTier quality;
        public boolean favorite;
        public final long mutationsMask;

        public HarvestItem(CropType type, float weightKg, QualityTier quality) {
            this(type, weightKg, quality, false, 0L);
        }

        public HarvestItem(CropType type, float weightKg, QualityTier quality, boolean favorite) {
            this(type, weightKg, quality, favorite, 0L);
        }

        public HarvestItem(CropType type, float weightKg, QualityTier quality, boolean favorite, long mutationsMask) {
            this.type = type;
            this.weightKg = weightKg;
            this.quality = quality;
            this.favorite = favorite;
            this.mutationsMask = mutationsMask & MUTATION_MASK_ALL;
        }

        public double computePrice(WeatherType weather, int surgeCropIndex) {
            return computePrice(null, weather, surgeCropIndex);
        }

        public double computePrice(List<ActiveEvent> activeEvents, int surgeCropIndex) {
            return computePrice(activeEvents, null, surgeCropIndex);
        }

        public double computePrice(List<ActiveEvent> activeEvents, WeatherType fallbackWeather, int surgeCropIndex) {
            double base = (double) weightKg * (double) type.pricePerKg * (double) quality.priceMultiplier;
            base *= computeEventsSellMultiplier(activeEvents, fallbackWeather);
            if (type.ordinal() == surgeCropIndex) base *= 1.35;
            base *= MutationType.computeMultiplier(mutationsMask);
            if (!Double.isFinite(base)) return 1e306;
            if (base < 1e15) {
                return Math.max(2.0, (double) Math.round(base));
            }
            return Math.min(1e306, Math.floor(base));
        }
    }

    private static final String[] SHORT_SUFFIXES = {
            "", "K", "M", "B", "T", "QA", "QI", "SX", "SP", "OC", "NO"
    };
    private static final String[] ILLION_UNITS = {
            "", "U", "D", "T", "QA", "QI", "SX", "SP", "OC", "NO"
    };
    private static final String[] ILLION_TENS = {
            "", "DC", "VG", "TG", "QAG", "QIG", "SXG", "SPG", "OCG", "NOG"
    };

    public static String suffixForTier(int tier) {
        if (tier <= 0) return "";
        if (tier < SHORT_SUFFIXES.length) return SHORT_SUFFIXES[tier];
        int illionIndex = tier - 1; // 10 = DC (10^33), 20 = VG (10^63), ..., 100 = CE (10^303), 101 = UCE (10^306)
        if (illionIndex >= 100) {
            int rem = illionIndex - 100;
            if (rem == 0) return "CE";
            if (rem < ILLION_UNITS.length) return ILLION_UNITS[rem] + "CE";
            return "CE+";
        }
        int u = illionIndex % 10;
        int t = illionIndex / 10;
        return ILLION_UNITS[u] + ILLION_TENS[t];
    }

    public static String formatCoins(double value) {
        if (Double.isNaN(value)) return "0";
        if (value < 0.0) return "-" + formatCoins(-value);
        if (Double.isInfinite(value)) return "MAX";
        long roundedSmall = Math.round(value);
        if (value < 1000.0 && roundedSmall < 1000L) {
            return String.valueOf(roundedSmall);
        }
        int tier = (int) Math.floor(Math.log10(value) / 3.0);
        if (tier < 1) tier = 1;
        if (tier > 102) tier = 102;
        double scale = Math.pow(1000.0, tier);
        double scaled = value / scale;
        while (Math.round(scaled * 100.0) >= 100000L && tier < 102) {
            tier++;
            scale = Math.pow(1000.0, tier);
            scaled = value / scale;
        }
        return String.format(java.util.Locale.US, "%.2f%s", scaled, suffixForTier(tier));
    }

    public static double parseCoinInput(String raw) {
        if (raw == null) return -1.0;
        String s = raw.trim().replace(",", "");
        if (s.isEmpty()) return -1.0;
        int split = 0;
        while (split < s.length()) {
            char ch = s.charAt(split);
            if ((ch >= '0' && ch <= '9') || ch == '.' || ch == 'e' || ch == 'E' || ch == '+' || ch == '-') {
                split++;
            } else {
                break;
            }
        }
        if (split == 0) return -1.0;
        double num;
        try {
            num = Double.parseDouble(s.substring(0, split));
        } catch (Exception e) {
            return -1.0;
        }
        if (!Double.isFinite(num) || num <= 0.0) return -1.0;
        String suf = s.substring(split).trim();
        if (suf.isEmpty()) {
            return Math.min(1e306, Math.floor(num));
        }
        for (int tier = 1; tier <= 102; tier++) {
            if (suffixForTier(tier).equalsIgnoreCase(suf)) {
                double val = num * Math.pow(1000.0, tier);
                return Double.isFinite(val) ? Math.min(1e306, Math.floor(val)) : 1e306;
            }
        }
        return -1.0;
    }

    public static final class FarmQuest {
        public final String title;
        public final String description;
        public final int kind; // 0=harvest count, 1=sell kg, 2=giant/plump, 3=water plots
        public final int targetCrop; // -1 for any
        public final float targetAmount;
        public final int rewardCoins;
        public final int rewardXp;

        public FarmQuest(String title, String description, int kind, int targetCrop,
                         float targetAmount, int rewardCoins, int rewardXp) {
            this.title = title;
            this.description = description;
            this.kind = kind;
            this.targetCrop = targetCrop;
            this.targetAmount = targetAmount;
            this.rewardCoins = rewardCoins;
            this.rewardXp = rewardXp;
        }
    }

    public static final FarmQuest[] QUEST_POOL = {
            new FarmQuest("Fresh Crunch", "Harvest 4 Carrots", 0, 0, 4f, 35, 30),
            new FarmQuest("Heavy Harvest", "Sell 4.0 kg of produce", 1, -1, 4.0f, 55, 45),
            new FarmQuest("Morning Dew", "Water 6 garden plots", 3, -1, 6f, 30, 25),
            new FarmQuest("Berry Basket", "Harvest 4 Strawberries", 0, 2, 4f, 50, 40),
            new FarmQuest("Prize Grower", "Harvest 2 Plump/Giant crops", 2, -1, 2f, 75, 60),
            new FarmQuest("Golden Loaves", "Harvest 4 Wheat sheaves", 0, 3, 4f, 45, 35),
            new FarmQuest("Market Freight", "Sell 8.5 kg of produce", 1, -1, 8.5f, 95, 75),
            new FarmQuest("Chef's Salsa", "Harvest 3 Tomatoes", 0, 5, 3f, 60, 45)
    };

    public static final class AnimalEntity {
        public final int spriteId;
        public final String soundBubble;
        public float xNorm;
        public float yNorm;
        public float vx;
        public float vy;
        public float bobPhase;
        public long bubbleUntil;

        public AnimalEntity(int spriteId, String soundBubble, float xNorm, float yNorm, float vx, float vy, float bobPhase) {
            this.spriteId = spriteId;
            this.soundBubble = soundBubble;
            this.xNorm = xNorm;
            this.yNorm = yNorm;
            this.vx = vx;
            this.vy = vy;
            this.bobPhase = bobPhase;
        }
    }

    public static final class FarmerState {
        public float gridX = -0.55f;
        public float gridY = 1.25f;
        public float targetX = -0.55f;
        public float targetY = 1.25f;
        public boolean facingLeft = false;
        public boolean walking = false;
        public float walkPhase = 0f;
    }

    public static final class Particle {
        public float x, y, vx, vy, size, life, maxLife;
        public int color;

        public Particle(float x, float y, float vx, float vy, float size, float maxLife, int color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.size = size;
            this.life = maxLife;
            this.maxLife = maxLife;
            this.color = color;
        }
    }

    public static final class FloatingText {
        public float x, y, vy, life, maxLife;
        public String text;
        public int color;

        public FloatingText(float x, float y, String text, int color) {
            this.x = x;
            this.y = y;
            this.vy = -34f;
            this.life = 1.45f;
            this.maxLife = 1.45f;
            this.text = text;
            this.color = color;
        }
    }

    public static final class LoadingPlant {
        public float xRatio;
        public int cropOrdinal;
        public float phaseOffset;
        public float speed;

        public LoadingPlant(float xRatio, int cropOrdinal, float phaseOffset, float speed) {
            this.xRatio = xRatio;
            this.cropOrdinal = cropOrdinal;
            this.phaseOffset = phaseOffset;
            this.speed = speed;
        }
    }

    public static HarvestItem rollHarvest(CropType type, boolean watered, boolean fertilized,
                                          WeatherType weather, Random rng) {
        return rollHarvest(type, watered, fertilized, 0L, null, null, weather, rng);
    }

    public static HarvestItem rollHarvest(CropType type, boolean watered, boolean fertilized,
                                          long mutationsMask, SprinklerEffect sprinklerFx,
                                          List<ActiveEvent> activeEvents, WeatherType fallbackWeather, Random rng) {
        float t = rng.nextFloat();
        float bonus = 0f;
        if (watered) bonus += 0.18f;
        if (fertilized) bonus += 0.28f;
        boolean hasStarfall = fallbackWeather == WeatherType.STARRY_NIGHT;
        if (activeEvents != null) {
            for (ActiveEvent ev : activeEvents) {
                if (ev.type == WorldEventType.STARRY_NIGHT
                        || ev.type == WorldEventType.CELESTIAL_ECLIPSE
                        || ev.type == WorldEventType.METEOR_SHOWER
                        || ev.type == WorldEventType.SOLAR_FLARE
                        || ev.type == WorldEventType.ASTRAL_CONVERGENCE
                        || ev.type == WorldEventType.SINGULARITY_WELL
                        || ev.type == WorldEventType.INFINITY_AURORA
                        || ev.type == WorldEventType.GENESIS_OVERDRIVE
                        || ev.type == WorldEventType.ADMIN_METEOR_IMPACT
                        || ev.type == WorldEventType.ADMIN_VOID_VORTEX) {
                    hasStarfall = true;
                }
            }
        }
        if (hasStarfall) bonus += 0.12f;
        if (sprinklerFx != null) {
            bonus += sprinklerFx.luckBonus;
        }

        float biased = Math.min(1.0f, t * 0.78f + bonus + rng.nextFloat() * 0.14f);
        QualityTier tier;
        float weightScale = 1.0f;
        if (biased > 0.88f) {
            tier = QualityTier.GIANT;
            weightScale = 1.25f + rng.nextFloat() * 0.35f;
        } else if (biased > 0.62f) {
            tier = QualityTier.PLUMP;
            weightScale = 1.05f + rng.nextFloat() * 0.18f;
        } else if (biased < 0.18f) {
            tier = QualityTier.LIGHT;
            weightScale = 0.85f;
        } else {
            tier = QualityTier.NORMAL;
        }

        float sprinklerMult = sprinklerFx != null ? sprinklerFx.weightMultiplier : 1.0f;
        float baseWeight = type.minWeightKg + (type.maxWeightKg - type.minWeightKg) * biased;
        float finalWeight = Math.round(baseWeight * weightScale * sprinklerMult * 100f) / 100f;
        return new HarvestItem(type, Math.max(0.10f, finalWeight), tier, false, mutationsMask);
    }

    public static int xpForNextLevel(int level) {
        return 75 + (level - 1) * 60;
    }

    public static int nextPlotBuildCost(int currentPlots) {
        return 25 + Math.max(0, currentPlots - START_PLOTS) * 12;
    }

    public static List<LoadingPlant> createLoadingPlants() {
        List<LoadingPlant> list = new ArrayList<>();
        int[] crops = {0, 2, 12, 5, 10, 13, 7, 11, 14, 15};
        for (int i = 0; i < crops.length; i++) {
            float xRatio = 0.08f + i * 0.092f;
            list.add(new LoadingPlant(xRatio, crops[i], i * 0.11f, 0.22f + (i % 3) * 0.04f));
        }
        return list;
    }
}
