package dev.nighthunt;

import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Watermark, coordinates, sus chunk list, nearby players and the chunk radar. */
final class Hud {
	private Hud() {}

	private static final String[] DIRS = {"S", "W", "N", "E"};

	static void render(GuiGraphicsExtractor g) {
		Config c = Config.get();
		Minecraft mc = Minecraft.getInstance();
		if (!c.hud || mc.player == null || mc.level == null) {
			return;
		}
		Font font = mc.font;
		int w = g.guiWidth();
		int h = g.guiHeight();
		int y = 4;
		if (c.hudWatermark) {
			y = watermark(g, font, y);
		}
		if (c.hudCoords) {
			y = coords(g, font, mc, y);
		}
		if (c.hudSusList && c.susChunks) {
			y = susList(g, font, mc, y);
		}
		if (c.hudPlayers && c.playerDetect) {
			players(g, font, w);
		}
		if (c.hudRadar) {
			radar(g, font, mc, w, h, c.radarRadius);
		}
	}

	static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, Theme.argb(Theme.PANEL, 0.8f));
		g.fill(x, y, x + 2, y + h, Theme.argb(Theme.accent(), 1f));
	}

	private static int watermark(GuiGraphicsExtractor g, Font font, int y) {
		String name = "NIGHTHUNT";
		String info = "  sus " + SusChunks.foundCount()
			+ (SusChunks.queued() > 0 ? "  scanning " + SusChunks.queued() : "");
		int w = font.width(name) + font.width(info) + 10;
		panel(g, 4, y, w, 14);
		g.text(font, name, 9, y + 3, Theme.argb(Theme.accent(), 1f), true);
		g.text(font, info, 9 + font.width(name), y + 3, Theme.argb(Theme.DIM, 1f), false);
		return y + 17;
	}

	private static int coords(GuiGraphicsExtractor g, Font font, Minecraft mc, int y) {
		int x = mc.player.getBlockX();
		int yy = mc.player.getBlockY();
		int z = mc.player.getBlockZ();
		float yaw = ((mc.player.getYRot() % 360f) + 360f) % 360f;
		String dir = DIRS[(int) ((yaw + 45f) / 90f) % 4];
		String line = x + ", " + yy + ", " + z + "   " + dir;
		int dim = SusChunks.currentDim();
		String second = null;
		if (dim == 1) {
			second = "overworld  " + (x * 8) + ", " + (z * 8);
		} else if (dim == 0) {
			second = "nether  " + (x / 8) + ", " + (z / 8);
		}
		int w = Math.max(font.width(line), second == null ? 0 : font.width(second)) + 10;
		int h = second == null ? 14 : 25;
		panel(g, 4, y, w, h);
		g.text(font, line, 9, y + 3, Theme.argb(Theme.TEXT, 1f), true);
		if (second != null) {
			g.text(font, second, 9, y + 14, Theme.argb(Theme.DIM, 1f), false);
		}
		return y + h + 3;
	}

	private static int susList(GuiGraphicsExtractor g, Font font, Minecraft mc, int y) {
		List<SusChunks.Found> found = SusChunks.foundHere(mc.player.getX(), mc.player.getZ());
		if (found.isEmpty()) {
			return y;
		}
		int shown = Math.min(5, found.size());
		String[] lines = new String[shown];
		int maxW = font.width("SUS CHUNKS");
		for (int i = 0; i < shown; i++) {
			SusChunks.Found f = found.get(i);
			double dx = f.centerX() - mc.player.getX();
			double dz = f.centerZ() - mc.player.getZ();
			lines[i] = (int) f.centerX() + ", " + (int) f.centerZ() + "   " + f.score + "   " + distText(Math.sqrt(dx * dx + dz * dz));
			maxW = Math.max(maxW, font.width(lines[i]));
		}
		int h = 14 + shown * 10;
		panel(g, 4, y, maxW + 10, h);
		g.text(font, "SUS CHUNKS", 9, y + 3, Theme.argb(Theme.accent(), 1f), true);
		for (int i = 0; i < shown; i++) {
			g.text(font, lines[i], 9, y + 14 + i * 10, Theme.argb(Theme.TEXT, 1f), false);
		}
		return y + h + 3;
	}

	private static String distText(double d) {
		return d >= 1000 ? String.format(Locale.ROOT, "%.1fk", d / 1000.0) : String.valueOf((int) d);
	}

	private static void players(GuiGraphicsExtractor g, Font font, int screenW) {
		List<Tracker.Near> near = Tracker.nearby();
		if (near.isEmpty()) {
			return;
		}
		int shown = Math.min(6, near.size());
		String title = "PLAYERS (" + near.size() + ")";
		String[] lines = new String[shown];
		int maxW = font.width(title);
		for (int i = 0; i < shown; i++) {
			Tracker.Near n = near.get(i);
			lines[i] = n.name + "  " + (int) n.dist + "m" + (n.friend ? "  (friend)" : "");
			maxW = Math.max(maxW, font.width(lines[i]));
		}
		int w = maxW + 12;
		int h = 14 + shown * 10;
		int x = screenW - w - 4;
		int y = 4;
		g.fill(x, y, x + w, y + h, Theme.argb(Theme.PANEL, 0.8f));
		g.fill(x + w - 2, y, x + w, y + h, Theme.argb(Theme.accent(), 1f));
		g.text(font, title, x + 5, y + 3, Theme.argb(Theme.accent(), 1f), true);
		for (int i = 0; i < shown; i++) {
			int color = near.get(i).friend ? 0xFF39FF6A : Theme.argb(Theme.TEXT, 1f);
			g.text(font, lines[i], x + 5, y + 14 + i * 10, color, false);
		}
	}

	private static void radar(GuiGraphicsExtractor g, Font font, Minecraft mc, int screenW, int screenH, int radius) {
		int cell = radius > 9 ? 4 : 5;
		int cells = radius * 2 + 1;
		int size = cells * cell;
		int x0 = screenW - size - 6;
		int y0 = screenH - size - 6;
		int accent = Theme.accent();

		g.fill(x0 - 2, y0 - 2, x0 + size + 2, y0 + size + 2, Theme.argb(Theme.BG, 0.85f));
		g.outline(x0 - 2, y0 - 2, size + 4, size + 4, Theme.argb(accent, 0.9f));

		double px = mc.player.getX();
		double pz = mc.player.getZ();
		int pcx = Math.floorDiv((int) Math.floor(px), 16);
		int pcz = Math.floorDiv((int) Math.floor(pz), 16);
		int thr = Math.max(1, Config.get().susThreshold);

		for (int dz = -radius; dz <= radius; dz++) {
			for (int dx = -radius; dx <= radius; dx++) {
				int cx = pcx + dx;
				int cz = pcz + dz;
				int sx = x0 + (dx + radius) * cell;
				int sy = y0 + (dz + radius) * cell;
				int color;
				SusChunks.Found f = SusChunks.foundAt(cx, cz);
				if (f != null) {
					float k = Math.min(1f, 0.55f + 0.45f * Math.min(1f, f.score / (thr * 3f)));
					color = Theme.argb(accent, k);
				} else if (SusChunks.isLoaded(cx, cz)) {
					color = Theme.argb(Theme.PANEL2, 1f);
				} else {
					color = Theme.argb(Theme.PANEL, 0.5f);
				}
				g.fill(sx, sy, sx + cell - 1, sy + cell - 1, color);
			}
		}

		// other players (red-ish dots), then you (white)
		for (Tracker.Near n : Tracker.nearby()) {
			int sx = x0 + (int) ((n.x / 16.0 - (pcx - radius)) * cell);
			int sy = y0 + (int) ((n.z / 16.0 - (pcz - radius)) * cell);
			if (sx >= x0 && sx < x0 + size - 2 && sy >= y0 && sy < y0 + size - 2) {
				g.fill(sx, sy, sx + 3, sy + 3, n.friend ? 0xFF39FF6A : 0xFFFFFFFF);
				g.outline(sx - 1, sy - 1, 5, 5, Theme.argb(accent, 1f));
			}
		}
		int mx = x0 + (int) ((px / 16.0 - (pcx - radius)) * cell);
		int my = y0 + (int) ((pz / 16.0 - (pcz - radius)) * cell);
		g.fill(mx - 1, my - 1, mx + 2, my + 2, 0xFFFFFFFF);
		g.text(font, "N", x0 + size / 2 - 2, y0 - 12, Theme.argb(Theme.DIM, 1f), false);
	}
}
