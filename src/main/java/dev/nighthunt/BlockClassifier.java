package dev.nighthunt;

/**
 * Decides how "player-made" a block (or block entity / entity) looks, from its registry path
 * such as "red_concrete" or "chest". Pure logic, no Minecraft classes, so it can be tested alone.
 *
 * Weights: 0 = ignore, 1 = common (could be a village / mineshaft), 3 = medium, 8 = strong
 * (essentially never generated naturally).
 */
final class BlockClassifier {
	private BlockClassifier() {}

	static final int IGNORE = 0;
	static final int COMMON = 1;
	static final int MEDIUM = 3;
	static final int STRONG = 8;

	// ---- dimensions: 0 = overworld, 1 = nether, 2 = end ----

	private static final String[] STRONG_CONTAINS = {
		"concrete", "stripped_", "glazed_terracotta", "stained_glass", "shulker_box", "beacon", "end_rod",
		"observer", "piston", "repeater", "comparator", "redstone_lamp", "hopper", "dropper", "ender_chest",
		"enchanting_table", "anvil", "netherite_block", "diamond_block", "emerald_block", "lapis_block",
		"redstone_block", "nether_portal", "daylight_detector", "note_block", "jukebox", "lightning_rod",
		"conduit", "crafter", "powered_rail", "activator_rail", "detector_rail", "redstone_torch"
	};

	private static final String[] MEDIUM_CONTAINS = {
		"glass", "polished_", "smooth_", "chiseled_", "quartz", "obsidian", "tnt", "lever", "tripwire_hook",
		"dispenser", "bookshelf", "copper_block", "cut_copper", "waxed_", "mud_bricks"
	};

	private static final String[] COMMON_CONTAINS = {
		"planks", "cobblestone", "stone_bricks", "_slab", "_stairs", "_fence", "_door", "_trapdoor", "torch",
		"ladder", "crafting_table", "furnace", "chest", "barrel", "lantern", "campfire", "bell", "hay_block",
		"_wool", "_carpet", "scaffolding", "iron_bars", "chain", "flower_pot", "cauldron", "composter",
		"lectern", "loom", "grindstone", "stonecutter", "smithing_table", "cartography_table",
		"fletching_table", "smoker", "brewing_stand", "_wall", "bricks"
	};

	/** Nether blocks that generate naturally (anything else in the Nether was put there by a player). */
	private static final String[] NETHER_NATIVE = {
		"netherrack", "nether_", "blackstone", "basalt", "soul_", "crimson_stem", "crimson_hyphae", "crimson_nylium",
		"crimson_fungus", "crimson_roots", "warped_stem", "warped_hyphae", "warped_nylium", "warped_fungus",
		"warped_roots", "warped_wart", "shroomlight", "glowstone", "magma", "quartz_ore", "ancient_debris",
		"bedrock", "lava", "fire", "gravel", "mushroom", "vine", "wart", "fungus", "roots", "sprouts",
		"bone_block", "gold_block", "chain", "lantern", "obsidian", "iron_bars", "chest", "spawner",
		"gilded", "polished_blackstone", "chiseled_polished", "cobweb", "red_nether", "basalt"
	};

	/** End blocks that generate naturally. */
	private static final String[] END_NATIVE = {
		"end_", "purpur", "chorus", "obsidian", "bedrock", "dragon", "brewing_stand", "chest", "fire", "spawner"
	};

	private static boolean containsAny(String p, String[] list) {
		for (String s : list) {
			if (p.contains(s)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isSign(String p) {
		return p.endsWith("_sign") || p.endsWith("_hanging_sign");
	}

	private static boolean isFluidOrAir(String p) {
		return p.equals("air") || p.equals("cave_air") || p.equals("void_air") || p.equals("water") || p.equals("lava")
			|| p.equals("bubble_column") || p.equals("light") || p.equals("structure_void");
	}

	/** Base tier from the lists, ignoring dimension. */
	private static int baseTier(String p) {
		if (isSign(p) || containsAny(p, STRONG_CONTAINS)) {
			return STRONG;
		}
		// natural stone bricks / nether bricks / prismarine should not read as "medium bricks"
		if (p.endsWith("stone_bricks") || p.contains("nether_brick") || p.contains("prismarine")) {
			return p.contains("prismarine") ? IGNORE : COMMON;
		}
		if (p.endsWith("_terracotta") && !p.equals("terracotta")) {
			return MEDIUM; // coloured terracotta: not generated except badlands bands, which use plain / few colours
		}
		if (p.equals("bricks") || p.equals("brick")) {
			return MEDIUM;
		}
		if (p.endsWith("glass_pane")) {
			return COMMON; // villages have plenty of plain glass panes (coloured ones were caught above)
		}
		if (containsAny(p, MEDIUM_CONTAINS)) {
			return MEDIUM;
		}
		if (p.equals("rail") || p.endsWith("_bed") || p.endsWith("_banner") || containsAny(p, COMMON_CONTAINS)) {
			return COMMON;
		}
		return IGNORE;
	}

	/** Weight of one block (by registry path) in the given dimension. */
	static int weight(String p, int dim) {
		if (isFluidOrAir(p)) {
			return IGNORE;
		}
		int tier = baseTier(p);
		if (dim == 0) {
			return tier;
		}

		// A few "strong" blocks are natural in the End (end cities).
		if (dim == 2 && (p.equals("end_rod") || p.startsWith("magenta_stained_glass"))) {
			return IGNORE;
		}

		boolean nativeBlock = containsAny(p, dim == 1 ? NETHER_NATIVE : END_NATIVE);
		if (nativeBlock) {
			// generated here naturally: only the blocks that are never natural anywhere still count
			return tier >= STRONG ? tier : IGNORE;
		}
		// foreign to this dimension, so a player put it there
		if (tier >= MEDIUM) {
			return tier;
		}
		return (tier == COMMON || isForeignTerrain(p)) ? MEDIUM : IGNORE;
	}

	/** Plain overworld terrain / building blocks that never generate in the Nether or the End. */
	private static boolean isForeignTerrain(String p) {
		return p.equals("stone") || p.equals("cobblestone") || p.equals("dirt") || p.equals("grass_block")
			|| p.equals("sand") || p.equals("sandstone") || p.equals("deepslate") || p.equals("cobbled_deepslate")
			|| p.equals("andesite") || p.equals("granite") || p.equals("diorite") || p.equals("coal_block")
			|| p.equals("iron_block") || p.endsWith("_log") || p.endsWith("_wood") || p.endsWith("_leaves")
			|| p.endsWith("_planks");
	}

	/** Extra points for a block entity, by the registry path of its block. */
	static int blockEntityScore(String p) {
		if (p.equals("chest")) {
			return 3;
		}
		if (p.equals("trapped_chest")) {
			return 4;
		}
		if (p.equals("ender_chest")) {
			return 8;
		}
		if (p.endsWith("shulker_box")) {
			return 10;
		}
		if (p.equals("barrel")) {
			return 3;
		}
		if (p.equals("furnace") || p.equals("blast_furnace") || p.equals("smoker") || p.equals("brewing_stand")) {
			return 2;
		}
		if (p.equals("hopper")) {
			return 4;
		}
		if (p.equals("dropper") || p.equals("dispenser") || p.equals("comparator") || p.equals("daylight_detector")
			|| p.equals("chiseled_bookshelf")) {
			return 3;
		}
		if (isSign(p)) {
			return 3;
		}
		if (p.equals("beacon") || p.equals("conduit")) {
			return 15;
		}
		if (p.equals("enchanting_table")) {
			return 6;
		}
		if (p.equals("jukebox")) {
			return 4;
		}
		if (p.equals("crafter")) {
			return 5;
		}
		if (p.equals("lectern") || p.endsWith("_bed") || p.endsWith("_banner")) {
			return 1;
		}
		return 0;
	}

	/** Storage kinds for the storage ESP: 0 none, 1 chest, 2 trapped chest, 3 ender chest, 4 shulker, 5 barrel, 6 other. */
	static int storageKind(String p) {
		if (p.equals("chest")) {
			return 1;
		}
		if (p.equals("trapped_chest")) {
			return 2;
		}
		if (p.equals("ender_chest")) {
			return 3;
		}
		if (p.endsWith("shulker_box")) {
			return 4;
		}
		if (p.equals("barrel")) {
			return 5;
		}
		if (p.equals("furnace") || p.equals("blast_furnace") || p.equals("smoker") || p.equals("hopper")
			|| p.equals("dropper") || p.equals("dispenser") || p.equals("crafter") || p.equals("brewing_stand")) {
			return 6;
		}
		return 0;
	}

	/** Points for an entity type (registry path of the entity type). */
	static int entityScore(String p) {
		switch (p) {
			case "armor_stand":
				return 3;
			case "item_frame":
			case "glow_item_frame":
				return 2;
			case "end_crystal":
				return 6;
			default:
				break;
		}
		if (p.endsWith("_boat") || p.endsWith("_raft") || p.endsWith("_chest_boat") || p.endsWith("_chest_raft")) {
			return 3;
		}
		return 0;
	}
}
