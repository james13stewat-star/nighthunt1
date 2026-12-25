package dev.nighthunt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Watches for other players coming into render distance, and remembers who is nearby right now. */
final class Tracker {
	private Tracker() {}

	static final class Near {
		final UUID id;
		final String name;
		final boolean friend;
		double x;
		double y;
		double z;
		double dist;

		Near(UUID id, String name, boolean friend) {
			this.id = id;
			this.name = name;
			this.friend = friend;
		}
	}

	private static final Map<UUID, Near> NEAR = new HashMap<>();
	private static Object levelRef;

	static synchronized void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			NEAR.clear();
			levelRef = null;
			return;
		}
		if (levelRef != mc.level) {
			levelRef = mc.level;
			NEAR.clear(); // new dimension: everyone is "new" again
		}
		Config c = Config.get();
		if (!c.playerDetect) {
			NEAR.clear();
			return;
		}

		Set<UUID> seenNow = new HashSet<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof Player p) || p == mc.player) {
				continue;
			}
			UUID id = p.getUUID();
			seenNow.add(id);
			Near n = NEAR.get(id);
			if (n == null) {
				String name = p.getName().getString();
				n = new Near(id, name, c.isFriend(name));
				NEAR.put(id, n);
				n.x = p.getX();
				n.y = p.getY();
				n.z = p.getZ();
				n.dist = mc.player.distanceTo(p);
				announceArrival(n);
			}
			n.x = p.getX();
			n.y = p.getY();
			n.z = p.getZ();
			n.dist = mc.player.distanceTo(p);
		}

		// anyone we saw before who is no longer around
		List<UUID> gone = new ArrayList<>();
		for (UUID id : NEAR.keySet()) {
			if (!seenNow.contains(id)) {
				gone.add(id);
			}
		}
		for (UUID id : gone) {
			Near n = NEAR.remove(id);
			if (c.playerLeave && !n.friend) {
				Log.say("\u00A77" + n.name + " left render distance");
			}
		}
	}

	private static void announceArrival(Near n) {
		Config c = Config.get();
		if (n.friend) {
			return;
		}
		int dim = SusChunks.currentDim();
		String where = (int) n.x + ", " + (int) n.y + ", " + (int) n.z;
		if (c.staffAlerts && c.isWatched(n.name)) {
			Log.say("\u00A7eWATCHLIST ALERT\u00A7f " + n.name + " appeared nearby at " + where);
			Sfx.play("block.note_block.pling", 0.9f, 0);
			Sfx.play("block.note_block.pling", 1.15f, 110);
			Log.append("watchlist.txt", Log.dimName(dim) + "  " + n.name + "  x=" + (int) n.x
				+ " y=" + (int) n.y + " z=" + (int) n.z);
		}
		if (c.playerChat) {
			Log.say("\u00A7" + Theme.chatCode() + n.name + "\u00A7f is nearby at " + where + "  \u00A77(" + (int) n.dist + " blocks)");
		}
		if (c.playerSound) {
			Sfx.play("entity.experience_orb.pickup", 0.6f, 0);
			Sfx.play("block.note_block.pling", 0.5f, 90);
		}
		if (c.playerLog) {
			Log.append("players.txt", Log.dimName(dim) + "  " + n.name + "  x=" + (int) n.x + " y=" + (int) n.y
				+ " z=" + (int) n.z + "  dist=" + (int) n.dist);
		}
	}

	/** A snapshot, nearest first. */
	static synchronized List<Near> nearby() {
		List<Near> out = new ArrayList<>(NEAR.values());
		out.sort((a, b) -> Double.compare(a.dist, b.dist));
		return out;
	}
}
