package dev.nighthunt;

import org.joml.Matrix3x2fStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A dark, accent-coloured finish drawn over the title screen. */
final class MenuOverlay {
	private MenuOverlay() {}

	static void draw(GuiGraphicsExtractor g) {
		if (!Config.get().titleOverlay) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		int accent = Theme.accent();
		Font font = Minecraft.getInstance().font;

		// darker edges
		int depth = 22;
		for (int i = 0; i < depth; i++) {
			float f = 1f - i / (float) depth;
			int c = Theme.argb(0x000000, 0.45f * f * f);
			g.fill(0, i * 2, w, i * 2 + 2, c);
			g.fill(0, h - i * 2 - 2, w, h - i * 2, c);
			g.fill(i * 2, 0, i * 2 + 2, h, c);
			g.fill(w - i * 2 - 2, 0, w - i * 2, h, c);
		}
		// accent glow from the bottom, line along the top
		for (int i = 0; i < 26; i++) {
			float f = 1f - i / 26f;
			g.fill(0, h - (i + 1) * 2, w, h - i * 2, Theme.argb(accent, 0.22f * f * f));
		}
		g.fill(0, 0, w, 2, Theme.argb(accent, 1f));

		// Cinematic banner strip with a gentle aurora ribbon.
		g.fill(0, 0, w, 54, Theme.argb(Theme.BG, 0.72f));
		for (int x = 0; x < w; x += 5) {
			int ridge = (int) (7 * Math.sin(x * 0.011) + 4 * Math.sin(x * 0.027));
			g.fill(x, 42 + Math.floorMod(ridge, 9), x + 5, 54, Theme.argb(0x0A1427, 0.94f));
			int aurora = (int) (14 + 3 * Math.sin(x * 0.014 + System.currentTimeMillis() / 2100.0));
			g.fill(x, aurora, x + 5, aurora + 1, Theme.argb(0x48C7B8, 0.22f));
		}
		g.fill(0, 53, w, 55, Theme.argb(accent, 0.85f));
		// title
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(8, 9);
		pose.scale(2f, 2f);
		g.text(font, "NIGHTHUNT", 0, 0, Theme.argb(accent, 1f), true);
		pose.popMatrix();
		g.text(font, "base hunting client   |   Right Shift in-game opens the menu", 9, 28, Theme.argb(Theme.DIM, 1f), false);
	}

	static void drawLoading(GuiGraphicsExtractor g) {
		int w = g.guiWidth();
		int h = g.guiHeight();
		int panelW = Math.min(310, w - 24);
		int panelH = 76;
		int x = (w - panelW) / 2;
		int y = (h - panelH) / 2;
		long time = System.currentTimeMillis();
		g.fill(0, 0, w, h, Theme.argb(0x07101F, 0.34f));
		g.fill(x + 3, y + 3, x + panelW + 3, y + panelH + 3, 0x66000000);
		g.fill(x, y, x + panelW, y + panelH, Theme.argb(Theme.PANEL, 0.94f));
		g.outline(x, y, panelW, panelH, Theme.argb(Theme.accent(), 0.9f));
		Font f = Minecraft.getInstance().font;
		g.text(f, "NIGHTHUNT", x + 13, y + 13, Theme.argb(Theme.accent(), 1f), true);
		g.text(f, "Preparing your world...", x + 13, y + 31, Theme.argb(Theme.TEXT, 1f), false);
		int bx = x + 13;
		int by = y + 53;
		int bw = panelW - 26;
		g.fill(bx, by, bx + bw, by + 5, Theme.argb(Theme.PANEL2, 1f));
		int moving = (int) ((time / 9L) % Math.max(1, bw - 42));
		g.fill(bx + moving, by, bx + moving + 42, by + 5, Theme.argb(Theme.accent(), 1f));
	}
}
