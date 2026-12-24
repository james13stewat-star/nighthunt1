package dev.nighthunt;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Finds chunks that look like someone built or stored things in them.
 *
 * Every chunk the server sends is queued and scanned a little at a time on the main thread (a couple of
 * milliseconds per tick at most, so no lag spikes and no thread-safety problems). Blocks that never generate
 * naturally score high, things that might be a village or mineshaft score low and are capped, and block
 * entities (chests, hoppers, signs, shulkers...) and entities (armor stands, item frames, boats) add points.
 * A chunk whose total reaches the threshold is flagged and remembered for the session.
 */
final class SusChunks {
	private SusChunks() {}

	static final class Info {
		final int cx;
		final int cz;
		final int dim;
		int blockScore;
		int beScore;
		int entityScore;
		int minY = Integer.MAX_VALUE;
		int maxY = Integer.MIN_VALUE;
		String top = "";

		Info(int cx, int cz, int dim) {
			this.cx = cx;
			this.cz = cz;
			this.dim = dim;
		}

		int total() {
			return blockScore + beScore + entityScore;
		}
	}

	static final class Found {
		final int cx;
		final int cz;
		final int dim;
		int score;
		int minY;
		int maxY;
		String top;
		final long time = System.currentTimeMillis();

		Found(int cx, int cz, int dim) {
			this.cx = cx;
			this.cz = cz;
			this.dim = dim;
		}

		double centerX() {
			return cx * 16 + 8;
		}

		double centerZ() {
			return cz * 16 + 8;
		}
	}

	private static final Map<Long, LevelChunk> LOADED = new HashMap<>();
	private static final Map<Long, Info> INFO = new HashMap<>();
	private static final Map<String, Found> FOUND = new LinkedHashMap<>();
	private static final ArrayDeque<LevelChunk> QUEUE = new ArrayDeque<>();
	private static final Map<Block, String> PATHS = new HashMap<>();
	private static final List<Map<Block, Integer>> WEIGHTS = List.of(new HashMap<>(), new HashMap<>(), new HashMap<>());
	private static final Map<EntityType<?>, Integer> ENTITY_WEIGHTS = new HashMap<>();

	private static Object levelRef;
	private static int dim;
	private static int tickCounter;

	static long key(int cx, int cz) {
		return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
	}

	static int dimOf(ClientLevel level) {
		String s = String.valueOf(level.dimension());
		if (s.contains("the_nether")) {
			return 1;
		}
		return s.contains("the_end") ? 2 : 0;
	}

	static synchronized int currentDim() {
		return dim;
	}

	// ------------------------------------------------------------------------------------------
	// chunk events
	// ------------------------------------------------------------------------------------------

	private static void ensureLevel(ClientLevel level) {
		if (levelRef != level) {
			levelRef = level;
			dim = dimOf(level);
			LOADED.clear();
			INFO.clear();
			QUEUE.clear();
		}
	}

	static synchronized void onLoad(ClientLevel level, LevelChunk chunk) {
		ensureLevel(level);
		var p = chunk.getPos();
		LOADED.put(key(p.x(), p.z()), chunk);
		if (Config.get().susChunks) {
			QUEUE.add(chunk);
		}
	}

	static synchronized void onUnload(ClientLevel level, LevelChunk chunk) {
		var p = chunk.getPos();
		long k = key(p.x(), p.z());
		if (LOADED.get(k) == chunk) {
			LOADED.remove(k);
			INFO.remove(k);
		}
	}

	// ------------------------------------------------------------------------------------------
	// per-tick work
	// ------------------------------------------------------------------------------------------

	static synchronized void tick(Minecraft mc) {
		if (mc.level == null) {
			if (levelRef != null) {
				levelRef = null;
				LOADED.clear();
				INFO.clear();
				QUEUE.clear();
			}
			return;
		}
		ensureLevel(mc.level);
		Config c = Config.get();
		if (!c.enabledSus()) {
			return;
		}

		// scan queued chunks, with a small time budget so the game never stutters
		long end = System.nanoTime() + 3_000_000L;
		boolean first = true;
		while (!QUEUE.isEmpty() && (first || System.nanoTime() < end)) {
			first = false;
			LevelChunk chunk = QUEUE.poll();
			var p = chunk.getPos();
			if (LOADED.get(key(p.x(), p.z())) != chunk) {
				continue; // unloaded while waiting
			}
			try {
				Info info = scan(mc.level, chunk);
				INFO.put(key(info.cx, info.cz), info);
				evaluate(info);
			} catch (RuntimeException e) {
				NightHuntClient.LOGGER.warn("Chunk scan failed at {},{}: {}", p.x(), p.z(), e.toString());
			}
		}

		// entities add points too; refresh once a second
		if (++tickCounter >= 20) {
			tickCounter = 0;
			updateEntities(mc);
		}
	}

	private static void updateEntities(Minecraft mc) {
		for (Info i : INFO.values()) {
			i.entityScore = 0;
		}
		for (Entity e : mc.level.entitiesForRendering()) {
			int w = entityWeight(e.getType());
			if (w == 0) {
				continue;
			}
			Info i = INFO.get(key(e.getBlockX() >> 4, e.getBlockZ() >> 4));
			if (i != null) {
				i.entityScore += w;
			}
		}
		for (Info i : INFO.values()) {
			if (i.entityScore > 0) {
				evaluate(i);
			}
		}
	}

	private static int entityWeight(EntityType<?> type) {
		Integer cached = ENTITY_WEIGHTS.get(type);
		if (cached != null) {
			return cached;
		}
		int w = BlockClassifier.entityScore(BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath());
		ENTITY_WEIGHTS.put(type, w);
		return w;
	}

	// ------------------------------------------------------------------------------------------
	// scanning
	// ------------------------------------------------------------------------------------------

	static String pathOf(Block block) {
		String s = PATHS.get(block);
		if (s == null) {
			s = BuiltInRegistries.BLOCK.getKey(block).getPath();
			PATHS.put(block, s);
		}
		return s;
	}

	private static int weightOf(Block block, int dimension) {
		Integer cached = WEIGHTS.get(dimension).get(block);
		if (cached != null) {
			return cached;
		}
		int w = BlockClassifier.weight(pathOf(block), dimension);
		WEIGHTS.get(dimension).put(block, w);
		return w;
	}

	private static Info scan(ClientLevel level, LevelChunk chunk) {
		var cp = chunk.getPos();
		Info info = new Info(cp.x(), cp.z(), dim);
		int minX = cp.getMinBlockX();
		int minZ = cp.getMinBlockZ();
		int levelMin = level.getMinY();
		Heightmap heightmap = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		Map<String, Integer> counts = new HashMap<>();

		int common = 0;
		int medium = 0;
		int strong = 0;
		Block last = null;
		int lastW = 0;
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int top = heightmap.getFirstAvailable(lx, lz);
				for (int y = levelMin; y < top; y++) {
					pos.set(minX + lx, y, minZ + lz);
					BlockState state = chunk.getBlockState(pos);
					if (state.isAir()) {
						continue;
					}
					Block block = state.getBlock();
					if (block != last) {
						last = block;
						lastW = weightOf(block, dim);
					}
					if (lastW == 0) {
						continue;
					}
					if (lastW >= BlockClassifier.MEDIUM) {
						counts.merge(pathOf(block), 1, Integer::sum);
						info.minY = Math.min(info.minY, y);
						info.maxY = Math.max(info.maxY, y);
						if (lastW >= BlockClassifier.STRONG) {
							strong += lastW;
						} else {
							medium += lastW;
						}
					} else {
						common += lastW;
					}
				}
			}
		}

		Config c = Config.get();
		int commonCap = c.ignoreNatural ? 12 : 30;
		int mediumCap = (dim == 0 && c.ignoreNatural) ? 21 : 45;
		info.blockScore = Math.min(commonCap, common) + Math.min(mediumCap, medium) + Math.min(400, strong);

		int be = 0;
		for (BlockEntity entity : chunk.getBlockEntities().values()) {
			int s = BlockClassifier.blockEntityScore(pathOf(entity.getBlockState().getBlock()));
			if (s > 0) {
				be += s;
				int by = entity.getBlockPos().getY();
				info.minY = Math.min(info.minY, by);
				info.maxY = Math.max(info.maxY, by);
			}
		}
		// a village / dungeon has a few chests and beds; give that much for free when filtering natural structures
		info.beScore = Math.min(60, Math.max(0, be - (c.ignoreNatural ? 8 : 0)));
		info.top = summarize(counts);
		if (info.minY > info.maxY) {
			info.minY = levelMin + 4;
			info.maxY = info.minY + 2;
		}
		return info;
	}

	private static String summarize(Map<String, Integer> counts) {
		List<Map.Entry<String, Integer>> list = new ArrayList<>(counts.entrySet());
		list.sort((a, b) -> b.getValue() - a.getValue());
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < Math.min(3, list.size()); i++) {
			if (i > 0) {
				sb.append(", ");
			}
			sb.append(list.get(i).getKey()).append(" x").append(list.get(i).getValue());
		}
		return sb.toString();
	}

	// ------------------------------------------------------------------------------------------
	// flagging
	// ------------------------------------------------------------------------------------------

	private static void evaluate(Info info) {
		Config c = Config.get();
		if (info.total() < c.susThreshold) {
			return;
		}
		String k = info.dim + ":" + info.cx + ":" + info.cz;
		Found f = FOUND.get(k);
		boolean isNew = f == null;
		if (isNew) {
			f = new Found(info.cx, info.cz, info.dim);
			FOUND.put(k, f);
		}
		f.score = Math.max(f.score, info.total());
		f.minY = info.minY;
		f.maxY = info.maxY;
		f.top = info.top;
		if (isNew) {
			announce(f);
		}
	}

	private static void announce(Found f) {
		Config c = Config.get();
		int x = (int) f.centerX();
		int z = (int) f.centerZ();
		String where = x + ", " + z + (f.dim == 1 ? " (overworld ~" + (x * 8) + ", " + (z * 8) + ")" : "");
		if (c.susChat) {
			Minecraft mc = Minecraft.getInstance();
			String dist = "";
			if (mc.player != null) {
				double dx = mc.player.getX() - x;
				double dz = mc.player.getZ() - z;
				dist = "  \u00A77(" + (int) Math.sqrt(dx * dx + dz * dz) + " blocks)";
			}
			Log.say("\u00A7" + Theme.chatCode() + "Sus chunk\u00A7f at " + where + "  \u00A77score " + f.score
				+ (f.top.isEmpty() ? "" : " - " + f.top) + dist);
		}
		if (c.susSound) {
			Sfx.play("block.note_block.bell", 0.8f, 0);
			Sfx.play("block.note_block.bell", 1.2f, 140);
		}
		if (c.susLog) {
			Log.append("suschunks.txt", Log.dimName(f.dim) + "  x=" + x + " z=" + z + "  chunk=" + f.cx + "," + f.cz
				+ "  score=" + f.score + "  y=" + f.minY + ".." + f.maxY + "  " + f.top);
		}
	}

	// ------------------------------------------------------------------------------------------
	// queries used by the HUD, ESP, commands and menu
	// ------------------------------------------------------------------------------------------

	static synchronized void rescanAll() {
		INFO.clear();
		QUEUE.clear();
		QUEUE.addAll(LOADED.values());
	}

	static synchronized void clearFound() {
		FOUND.clear();
	}

	/** Flagged chunks in the current dimension, nearest first. */
	static synchronized List<Found> foundHere(double px, double pz) {
		List<Found> out = new ArrayList<>();
		for (Found f : FOUND.values()) {
			if (f.dim == dim) {
				out.add(f);
			}
		}
		out.sort(Comparator.comparingDouble(f -> {
			double dx = f.centerX() - px;
			double dz = f.centerZ() - pz;
			return dx * dx + dz * dz;
		}));
		return out;
	}

	static synchronized int foundCount() {
		int n = 0;
		for (Found f : FOUND.values()) {
			if (f.dim == dim) {
				n++;
			}
		}
		return n;
	}

	static synchronized int queued() {
		return QUEUE.size();
	}

	static synchronized boolean isLoaded(int cx, int cz) {
		return LOADED.containsKey(key(cx, cz));
	}

	/** Runs the action for every loaded chunk (holds the lock, so keep it quick). */
	static synchronized void forEachLoaded(Consumer<LevelChunk> action) {
		for (LevelChunk chunk : LOADED.values()) {
			action.accept(chunk);
		}
	}

	static synchronized Found foundAt(int cx, int cz) {
		return FOUND.get(dim + ":" + cx + ":" + cz);
	}
}
