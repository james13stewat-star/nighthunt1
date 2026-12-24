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

		// title
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(8, 9);
		pose.scale(2f, 2f);
		g.text(font, "NIGHTHUNT", 0, 0, Theme.argb(accent, 1f), true);
		pose.popMatrix();
		g.text(font, "base hunting client   |   Right Shift in-game opens the menu", 9, 28, Theme.argb(Theme.DIM, 1f), false);
	}
}
