package dev.nighthunt;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The NightHunt menu. Everything is drawn from the current {@link Theme}, so changing the theme
 * restyles the menu (and the HUD) instantly.
 */
public final class ClickGuiScreen extends Screen {
	private static final String[] TABS = {"Overview", "Detect", "ESP", "HUD", "Modules", "Theme", "Info"};

	private final List<List<Row>> pages = new ArrayList<>();
	private final double[] scroll = new double[TABS.length];
	private int tab;
	private Row dragging;
	private boolean mouseDown;
	private int mouseX;
	private int mouseY;

	// layout of the last frame, used for clicks
	private int wx;
	private int wy;
	private int ww;
	private int wh;
	private int cx;
	private int cy;
	private int cw;
	private int ch;

	// ------------------------------------------------------------------------------------------
	// rows
	// ------------------------------------------------------------------------------------------

	private static final int HEADER = 0;
	private static final int TOGGLE = 1;
	private static final int SLIDER = 2;
	private static final int BUTTON = 3;
	private static final int SWATCHES = 4;
	private static final int INFO = 5;

	private static final class Row {
		final int type;
		final String label;
		BooleanSupplier getB;
		Consumer<Boolean> setB;
		double min;
		double max;
		boolean whole;
		String unit = "";
		DoubleSupplier getD;
		DoubleConsumer setD;
		Runnable action;
		Supplier<String> info;
		// position from the last draw
		int x;
		int y;
		int w;

		Row(int type, String label) {
			this.type = type;
			this.label = label;
		}

		int height() {
			switch (type) {
				case HEADER:
					return 18;
				case TOGGLE:
					return 20;
				case SLIDER:
					return 28;
				case BUTTON:
					return 20;
				case SWATCHES:
					return 34;
				default:
					return 14;
			}
		}
	}

	private static void header(List<Row> l, String text) {
		l.add(new Row(HEADER, text));
	}

	private static void toggle(List<Row> l, String label, BooleanSupplier get, Consumer<Boolean> set) {
		Row r = new Row(TOGGLE, label);
		r.getB = get;
		r.setB = set;
		l.add(r);
	}

	private static void slider(List<Row> l, String label, double min, double max, boolean whole, String unit,
		DoubleSupplier get, DoubleConsumer set) {
		Row r = new Row(SLIDER, label);
		r.min = min;
		r.max = max;
		r.whole = whole;
		r.unit = unit;
		r.getD = get;
		r.setD = set;
		l.add(r);
	}

	private static void button(List<Row> l, String label, Runnable action) {
		Row r = new Row(BUTTON, label);
		r.action = action;
		l.add(r);
	}

	private static void info(List<Row> l, Supplier<String> text) {
		Row r = new Row(INFO, "");
		r.info = text;
		l.add(r);
	}

	// ------------------------------------------------------------------------------------------
	// building the pages
	// ------------------------------------------------------------------------------------------

	public ClickGuiScreen() {
		super(Component.literal("NightHunt"));
		build();
	}

	private void build() {
		Config c = Config.get();

		List<Row> overview = new ArrayList<>();
		header(overview, "Command centre");
		info(overview, () -> "Minecraft Java 26.2  /  Fabric client");
		info(overview, () -> "Theme: " + Config.get().themeName + "   |   Accent: #" + String.format(Locale.ROOT, "%06X", Theme.accent()));
		info(overview, () -> "Loaded chunks queued: " + SusChunks.queued() + "   |   Findings: " + SusChunks.foundCount());
		info(overview, () -> "Players nearby: " + Tracker.nearby().size() + "   |   Watchlist entries: " + Config.get().staffWatch.size());
		header(overview, "Quick actions");
		button(overview, "Rescan loaded chunks", () -> { SusChunks.rescanAll(); Log.say("Rescanning loaded chunks..."); });
		button(overview, "Clear detected chunks", () -> { SusChunks.clearFound(); Log.say("Cleared the found list."); });
		info(overview, () -> "Right Shift opens / closes this menu. Settings save when you close it.");
		pages.add(overview);

		List<Row> detect = new ArrayList<>();
		header(detect, "Sus chunk detector");
		toggle(detect, "Enabled", () -> c.susChunks, v -> {
			c.susChunks = v;
			if (v) {
				SusChunks.rescanAll();
			}
		});
		slider(detect, "Threshold (lower = more sensitive)", 15, 150, true, "", () -> c.susThreshold, v -> c.susThreshold = (int) v);
		toggle(detect, "Ignore natural structures", () -> c.ignoreNatural, v -> {
			c.ignoreNatural = v;
			SusChunks.rescanAll();
		});
		toggle(detect, "Chat alerts", () -> c.susChat, v -> c.susChat = v);
		toggle(detect, "Alert sound", () -> c.susSound, v -> c.susSound = v);
		toggle(detect, "Save finds to file", () -> c.susLog, v -> c.susLog = v);
		button(detect, "Rescan loaded chunks", () -> {
			SusChunks.rescanAll();
			Log.say("Rescanning loaded chunks...");
		});
		button(detect, "Clear found list", () -> {
			SusChunks.clearFound();
			Log.say("Cleared the found list.");
		});
		info(detect, () -> "Found here: " + SusChunks.foundCount() + "     Waiting to scan: " + SusChunks.queued());
		header(detect, "Player detector");
		toggle(detect, "Enabled", () -> c.playerDetect, v -> c.playerDetect = v);
		toggle(detect, "Chat alerts", () -> c.playerChat, v -> c.playerChat = v);
		toggle(detect, "Alert sound", () -> c.playerSound, v -> c.playerSound = v);
		toggle(detect, "Save sightings to file", () -> c.playerLog, v -> c.playerLog = v);
		toggle(detect, "Tell me when they leave", () -> c.playerLeave, v -> c.playerLeave = v);
		info(detect, () -> "Friends are never alerted:  /nh friend add <name>");
		pages.add(detect);

		List<Row> esp = new ArrayList<>();
		header(esp, "Sus chunks");
		toggle(esp, "Boxes through walls", () -> c.susBoxes, v -> c.susBoxes = v);
		toggle(esp, "Tracer to the nearest", () -> c.susTracer, v -> c.susTracer = v);
		slider(esp, "Max boxes", 5, 150, true, "", () -> c.susMaxBoxes, v -> c.susMaxBoxes = (int) v);
		header(esp, "Players");
		toggle(esp, "Player ESP", () -> c.playerEsp, v -> c.playerEsp = v);
		toggle(esp, "Tracers", () -> c.playerTracers, v -> c.playerTracers = v);
		toggle(esp, "Names and distance", () -> c.playerNames, v -> c.playerNames = v);
		header(esp, "Storage");
		toggle(esp, "Storage ESP (chests, barrels, shulkers)", () -> c.storageEsp, v -> c.storageEsp = v);
		toggle(esp, "Furnaces / hoppers / droppers too", () -> c.storageOthers, v -> c.storageOthers = v);
		slider(esp, "Range", 16, 256, true, " m", () -> c.storageRange, v -> c.storageRange = (int) v);
		header(esp, "Look");
		slider(esp, "Box fill opacity", 0, 60, true, "%", () -> c.boxFill, v -> c.boxFill = (int) v);
		pages.add(esp);

		List<Row> hud = new ArrayList<>();
		header(hud, "HUD");
		toggle(hud, "HUD", () -> c.hud, v -> c.hud = v);
		toggle(hud, "Watermark", () -> c.hudWatermark, v -> c.hudWatermark = v);
		toggle(hud, "Coordinates", () -> c.hudCoords, v -> c.hudCoords = v);
		toggle(hud, "Sus chunk list", () -> c.hudSusList, v -> c.hudSusList = v);
		toggle(hud, "Nearby players", () -> c.hudPlayers, v -> c.hudPlayers = v);
		toggle(hud, "Chunk radar", () -> c.hudRadar, v -> c.hudRadar = v);
		slider(hud, "Radar size", 4, 14, true, " chunks", () -> c.radarRadius, v -> c.radarRadius = (int) v);
		header(hud, "Other");
		toggle(hud, "Title screen overlay", () -> c.titleOverlay, v -> c.titleOverlay = v);
		toggle(hud, "Sounds", () -> c.sounds, v -> c.sounds = v);
		pages.add(hud);

		List<Row> modules = new ArrayList<>();
		header(modules, "Inventory utilities");
		toggle(modules, "Auto Totem", () -> c.autoTotem, v -> c.autoTotem = v);
		toggle(modules, "Fast XP throwing", () -> c.fastXp, v -> c.fastXp = v);
		slider(modules, "XP throw interval", 2, 20, true, " ticks", () -> c.fastXpDelay, v -> c.fastXpDelay = (int) v);
		header(modules, "Combat");
		toggle(modules, "KillAura (players only)", () -> c.killAura, v -> c.killAura = v);
		slider(modules, "Attack range", 2.5, 4.5, false, " blocks", () -> c.killAuraRange, v -> c.killAuraRange = v);
		header(modules, "Player watchlist");
		toggle(modules, "Watchlist alerts", () -> c.staffAlerts, v -> c.staffAlerts = v);
		info(modules, () -> "Add names manually: /nh staff add <name>");
		info(modules, () -> "This cannot verify server staff permissions.");
		info(modules, () -> "Freecam is not included in this build yet.");
		pages.add(modules);

		List<Row> theme = new ArrayList<>();
		header(theme, "Presets");
		theme.add(new Row(SWATCHES, ""));
		info(theme, () -> "Selected: " + Config.get().themeName + "   (last swatch = custom)");
		header(theme, "Custom accent");
		slider(theme, "Red", 0, 255, true, "", () -> (c.customAccent >> 16) & 0xFF, v -> setCustom(0, (int) v));
		slider(theme, "Green", 0, 255, true, "", () -> (c.customAccent >> 8) & 0xFF, v -> setCustom(1, (int) v));
		slider(theme, "Blue", 0, 255, true, "", () -> c.customAccent & 0xFF, v -> setCustom(2, (int) v));
		header(theme, "Menu");
		slider(theme, "Menu opacity", 40, 100, true, "%", () -> c.menuOpacity * 100.0, v -> c.menuOpacity = v / 100.0);
		pages.add(theme);

		List<Row> about = new ArrayList<>();
		header(about, "Controls");
		info(about, () -> "Right Shift  -  open / close this menu");
		info(about, () -> "/nh list | clear | rescan | theme <name>");
		info(about, () -> "/nh friend add <name> | remove <name> | list");
		header(about, "How sus chunks work");
		info(about, () -> "Each chunk you load is scored: blocks that never generate");
		info(about, () -> "naturally (concrete, hoppers, signs...) count a lot,");
		info(about, () -> "chests / furnaces / shulkers add more, and armor stands, item");
		info(about, () -> "frames and boats add a little. Reach the threshold = flagged.");
		info(about, () -> "Villages and mineshafts are capped so they rarely trigger.");
		header(about, "Notes");
		info(about, () -> "Only chunks your client has loaded can be scanned.");
		info(about, () -> "Logs: .minecraft/nighthunt/suschunks.txt and players.txt");
		pages.add(about);
	}

	private static void setCustom(int channel, int value) {
		Config c = Config.get();
		int r = (c.customAccent >> 16) & 0xFF;
		int g = (c.customAccent >> 8) & 0xFF;
		int b = c.customAccent & 0xFF;
		value = Math.max(0, Math.min(255, value));
		if (channel == 0) {
			r = value;
		} else if (channel == 1) {
			g = value;
		} else {
			b = value;
		}
		c.customAccent = (r << 16) | (g << 8) | b;
		c.themeName = "Custom";
	}

	// ------------------------------------------------------------------------------------------
	// drawing
	// ------------------------------------------------------------------------------------------

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
		int w = this.width;
		int h = this.height;
		long now = System.currentTimeMillis();
		for (int y = 0; y < h; y += 4) {
			float t = y / (float) Math.max(1, h);
			int sky = Theme.mix(0x07101F, 0x30213A, t);
			g.fill(0, y, w, Math.min(h, y + 4), Theme.argb(sky, 1f));
		}
		for (int i = 0; i < 110; i++) {
			int sx = Math.floorMod(i * 97 + 31, Math.max(1, w));
			int sy = Math.floorMod(i * 53 + 11, Math.max(1, h / 2));
			float twinkle = 0.35f + 0.55f * (float) (0.5 + 0.5 * Math.sin(now / 620.0 + i * 1.7));
			g.fill(sx, sy, sx + 2, sy + 2, Theme.argb(0xB9D7FF, twinkle));
		}
		for (int x = 0; x < w; x += 5) {
			int y1 = (int) (h * (0.23 + 0.035 * Math.sin(x * 0.012 + now / 2400.0)));
			int y2 = (int) (h * (0.30 + 0.025 * Math.sin(x * 0.009 + now / 3100.0 + 1.2)));
			g.fill(x, y1, x + 5, y1 + 2, Theme.argb(0x37CBB6, 0.25f));
			g.fill(x, y2, x + 5, y2 + 2, Theme.argb(Theme.accent(), 0.16f));
		}
		int moonX = (int) (w * 0.78);
		int moonY = (int) (h * 0.19);
		g.fill(moonX - 7, moonY - 7, moonX + 7, moonY + 7, Theme.argb(0xF4E6D7, 0.92f));
		for (int x = 0; x < w; x += 4) {
			int far = (int) (h * (0.58 + 0.035 * Math.sin(x * 0.011) + 0.020 * Math.sin(x * 0.027 + 1.8)));
			int near = (int) (h * (0.69 + 0.045 * Math.sin(x * 0.008 + 2.1) + 0.025 * Math.sin(x * 0.021)));
			g.fill(x, far, x + 5, h, Theme.argb(0x111C32, 0.93f));
			g.fill(x, near, x + 5, h, Theme.argb(0x080E1B, 0.98f));
		}
		for (int i = 0; i < 24; i++) {
			float a = 1f - i / 24f;
			g.fill(0, h - (i + 1) * 2, w, h - i * 2, Theme.argb(Theme.accent(), 0.20f * a * a));
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		this.mouseX = mx;
		this.mouseY = my;
		extractBackground(g, mx, my, delta);

		Config cfg = Config.get();
		Font font = this.font;
		int accent = Theme.accent();
		float opacity = (float) cfg.menuOpacity;

		ww = Math.min(650, this.width - 20);
		wh = Math.min(410, this.height - 20);
		wx = (this.width - ww) / 2;
		wy = (this.height - wh) / 2;
		cx = wx + 126;
		cy = wy + 46;
		cw = ww - 138;
		ch = wh - 56;

		// window
		g.fill(wx + 3, wy + 3, wx + ww + 3, wy + wh + 3, 0x66000000);
		g.fill(wx, wy, wx + ww, wy + wh, Theme.argb(Theme.PANEL, opacity));
		g.outline(wx, wy, ww, wh, Theme.argb(accent, 0.55f));

		// title bar
		g.fill(wx, wy, wx + ww, wy + 36, Theme.argb(Theme.BG, Math.min(1f, opacity + 0.05f)));
		g.fill(wx, wy + 35, wx + ww, wy + 37, Theme.argb(accent, 1f));
		g.text(font, "NIGHTHUNT", wx + 13, wy + 8, Theme.argb(accent, 1f), true);
		g.text(font, "CLIENT  /  26.2", wx + 13 + font.width("NIGHTHUNT") + 10, wy + 9, Theme.argb(Theme.DIM, 1f), false);
		String hint = "RSHIFT  -  CLOSE";
		g.text(font, hint, wx + ww - font.width(hint) - 13, wy + 10, Theme.argb(Theme.DIM, 1f), false);

		g.fill(wx, wy + 37, wx + 116, wy + wh, Theme.argb(Theme.BG, Math.min(1f, opacity)));
		g.text(font, "NAVIGATION", wx + 12, wy + 43, Theme.argb(Theme.DIM, 1f), true);
		for (int i = 0; i < TABS.length; i++) {
			int ty = wy + 57 + i * 25;
			boolean sel = i == tab;
			boolean hover = mx >= wx + 7 && mx < wx + 109 && my >= ty && my < ty + 22;
			if (sel || hover) g.fill(wx + 7, ty, wx + 109, ty + 22, Theme.argb(Theme.PANEL2, sel ? 1f : 0.6f));
			if (sel) g.fill(wx + 7, ty, wx + 9, ty + 22, Theme.argb(accent, 1f));
			g.text(font, TABS[i], wx + 17, ty + 7, sel ? Theme.argb(accent, 1f) : Theme.argb(Theme.TEXT, 1f), sel);
		}

		// content
		List<Row> rows = pages.get(tab);
		int total = 0;
		for (Row r : rows) {
			total += r.height() + 3;
		}
		double maxScroll = Math.max(0, total - ch);
		scroll[tab] = Math.max(0, Math.min(maxScroll, scroll[tab]));

		// keep dragged sliders following the mouse
		if (dragging != null && mouseDown) {
			applySlider(dragging, mx);
		}

		g.enableScissor(cx, cy, cx + cw, cy + ch);
		int y = cy - (int) scroll[tab];
		for (Row r : rows) {
			r.x = cx;
			r.y = y;
			r.w = cw - 6;
			if (y + r.height() >= cy && y <= cy + ch) {
				drawRow(g, font, r, mx, my);
			}
			y += r.height() + 3;
		}
		g.disableScissor();

		// scroll bar
		if (maxScroll > 0) {
			int barH = Math.max(16, (int) (ch * (ch / (double) total)));
			int barY = cy + (int) ((ch - barH) * (scroll[tab] / maxScroll));
			g.fill(cx + cw - 3, cy, cx + cw - 1, cy + ch, Theme.argb(Theme.PANEL2, 1f));
			g.fill(cx + cw - 3, barY, cx + cw - 1, barY + barH, Theme.argb(accent, 1f));
		}
	}

	private void drawRow(GuiGraphicsExtractor g, Font font, Row r, int mx, int my) {
		int accent = Theme.accent();
		int h = r.height();
		boolean hover = mx >= r.x && mx < r.x + r.w && my >= r.y && my < r.y + h && my >= cy && my < cy + ch;
		switch (r.type) {
			case HEADER -> {
				g.text(font, r.label.toUpperCase(Locale.ROOT), r.x + 2, r.y + 6, Theme.argb(accent, 1f), true);
				g.fill(r.x, r.y + 16, r.x + r.w, r.y + 17, Theme.argb(accent, 0.35f));
			}
			case TOGGLE -> {
				if (hover) {
					g.fill(r.x, r.y, r.x + r.w, r.y + h, Theme.argb(Theme.PANEL2, 0.7f));
				}
				boolean on = r.getB.getAsBoolean();
				g.text(font, r.label, r.x + 6, r.y + 6, Theme.argb(Theme.TEXT, 1f), false);
				int sx = r.x + r.w - 30;
				int sy = r.y + 5;
				g.fill(sx, sy, sx + 24, sy + 10, on ? Theme.argb(accent, 1f) : 0xFF2A2A32);
				int kx = on ? sx + 14 : sx + 2;
				g.fill(kx, sy + 2, kx + 8, sy + 8, on ? Theme.argb(Theme.onAccent(), 1f) : 0xFF8C8C96);
			}
			case SLIDER -> {
				if (hover || dragging == r) {
					g.fill(r.x, r.y, r.x + r.w, r.y + h, Theme.argb(Theme.PANEL2, 0.7f));
				}
				double v = r.getD.getAsDouble();
				String value = (r.whole ? String.valueOf((int) Math.round(v)) : String.format(Locale.ROOT, "%.2f", v)) + r.unit;
				g.text(font, r.label, r.x + 6, r.y + 4, Theme.argb(Theme.TEXT, 1f), false);
				g.text(font, value, r.x + r.w - 6 - font.width(value), r.y + 4, Theme.argb(accent, 1f), false);
				int tx = r.x + 6;
				int tw = r.w - 12;
				double t = Math.max(0, Math.min(1, (v - r.min) / (r.max - r.min)));
				int fillW = (int) (tw * t);
				g.fill(tx, r.y + 18, tx + tw, r.y + 22, 0xFF2A2A32);
				g.fill(tx, r.y + 18, tx + fillW, r.y + 22, Theme.argb(accent, 1f));
				g.fill(tx + fillW - 2, r.y + 15, tx + fillW + 2, r.y + 25, 0xFFFFFFFF);
			}
			case BUTTON -> {
				g.fill(r.x, r.y, r.x + r.w, r.y + 18, hover ? Theme.argb(accent, 1f) : Theme.argb(Theme.PANEL2, 1f));
				g.outline(r.x, r.y, r.w, 18, Theme.argb(accent, hover ? 1f : 0.6f));
				int color = hover ? Theme.argb(Theme.onAccent(), 1f) : Theme.argb(Theme.TEXT, 1f);
				g.text(font, r.label, r.x + (r.w - font.width(r.label)) / 2, r.y + 5, color, false);
			}
			case SWATCHES -> {
				int sel = Theme.index();
				for (int i = 0; i < Theme.NAMES.length; i++) {
					int sx = r.x + 6 + i * 28;
					int sy = r.y + 5;
					g.fill(sx, sy, sx + 22, sy + 22, Theme.argb(Theme.accentOf(i), 1f));
					if (i == Theme.NAMES.length - 1) {
						g.text(font, "C", sx + 8, sy + 7, 0xFFFFFFFF, true);
					}
					if (i == sel) {
						g.outline(sx - 2, sy - 2, 26, 26, 0xFFFFFFFF);
					}
				}
			}
			default -> g.text(font, r.info.get(), r.x + 4, r.y + 3, Theme.argb(Theme.DIM, 1f), false);
		}
	}

	private void applySlider(Row r, double mx) {
		double t = Math.max(0, Math.min(1, (mx - (r.x + 6)) / Math.max(1, r.w - 12)));
		double v = r.min + t * (r.max - r.min);
		if (r.whole) {
			v = Math.round(v);
		}
		r.setD.accept(v);
	}

	// ------------------------------------------------------------------------------------------
	// input
	// ------------------------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
		if (click.button() != 0) {
			return super.mouseClicked(click, doubled);
		}
		double mx = click.x();
		double my = click.y();
		mouseDown = true;

		// tabs
		for (int i = 0; i < TABS.length; i++) {
			int ty = wy + 57 + i * 25;
			if (mx >= wx + 7 && mx < wx + 109 && my >= ty && my < ty + 22) {
				tab = i;
				dragging = null;
				return true;
			}
		}

		// rows
		if (mx >= cx && mx < cx + cw && my >= cy && my < cy + ch) {
			for (Row r : pages.get(tab)) {
				if (mx < r.x || mx >= r.x + r.w || my < r.y || my >= r.y + r.height()) {
					continue;
				}
				switch (r.type) {
					case TOGGLE -> r.setB.accept(!r.getB.getAsBoolean());
					case SLIDER -> {
						dragging = r;
						applySlider(r, mx);
					}
					case BUTTON -> r.action.run();
					case SWATCHES -> {
						for (int i = 0; i < Theme.NAMES.length; i++) {
							int sx = r.x + 6 + i * 28;
							if (mx >= sx && mx < sx + 22 && my >= r.y + 5 && my < r.y + 27) {
								Config.get().themeName = Theme.NAMES[i];
							}
						}
					}
					default -> { }
				}
				return true;
			}
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent click) {
		mouseDown = false;
		dragging = null;
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
		scroll[tab] -= vertical * 16;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent input) {
		if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
			onClose();
			return true;
		}
		return super.keyPressed(input);
	}

	@Override
	public void onClose() {
		Config.save();
		super.onClose();
	}
}
