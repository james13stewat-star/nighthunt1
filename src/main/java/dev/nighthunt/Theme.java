package dev.nighthunt;

/**
 * Colour theme. The neutrals are always near-black; only the accent changes, so every theme stays
 * black-and-something: Crimson (red), Ember (orange), Ghost (white), Ocean (blue), Toxic (green),
 * Violet, Gold, or Custom (your own RGB).
 */
final class Theme {
	private Theme() {}

	static final String[] NAMES = {"Crimson", "Ember", "Ghost", "Ocean", "Toxic", "Violet", "Gold", "Aurora", "Custom"};
	private static final int[] ACCENTS = {0xE01E37, 0xFF7A1A, 0xF2F2F2, 0x2E9BFF, 0x39FF6A, 0xA24BFF, 0xFFC83D, 0x55D9C4, 0};
	/** Minecraft chat colour code letter for each theme (used for the [NightHunt] prefix). */
	private static final String[] CHAT = {"c", "6", "f", "9", "a", "5", "e", "b", "c"};

	static final int BG = 0x0A0A0C;
	static final int PANEL = 0x111115;
	static final int PANEL2 = 0x1B1B21;
	static final int TEXT = 0xF2F2F2;
	static final int DIM = 0x8C8C96;

	static int index() {
		String n = Config.get().themeName;
		for (int i = 0; i < NAMES.length; i++) {
			if (NAMES[i].equalsIgnoreCase(n)) {
				return i;
			}
		}
		return 0;
	}

	/** The accent as 0xRRGGBB. */
	static int accent() {
		int i = index();
		return i == NAMES.length - 1 ? (Config.get().customAccent & 0xFFFFFF) : ACCENTS[i];
	}

	static int accentOf(int themeIndex) {
		return themeIndex == NAMES.length - 1 ? (Config.get().customAccent & 0xFFFFFF) : ACCENTS[themeIndex];
	}

	static int accentDim() {
		return mix(accent(), 0x000000, 0.55f);
	}

	static String chatCode() {
		return CHAT[index()];
	}

	/** 0xRRGGBB + alpha 0..1 -> 0xAARRGGBB. */
	static int argb(int rgb, float alpha) {
		int a = (int) (Math.max(0f, Math.min(1f, alpha)) * 255f);
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	static int mix(int a, int b, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
		int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
		int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
		return (r << 16) | (g << 8) | bl;
	}

	/** Text colour that stays readable on top of the accent (dark text on bright accents). */
	static int onAccent() {
		int c = accent();
		int lum = (((c >> 16) & 0xFF) * 299 + ((c >> 8) & 0xFF) * 587 + (c & 0xFF) * 114) / 1000;
		return lum > 150 ? 0x0A0A0C : 0xFFFFFF;
	}
}
