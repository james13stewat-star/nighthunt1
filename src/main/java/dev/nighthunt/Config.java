package dev.nighthunt;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

/** Every setting. Saved to .minecraft/config/nighthunt.json whenever you close the menu. */
public final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static Config instance = new Config();

	// ---- theme ----
	/** One of: Crimson, Ember, Ghost, Ocean, Toxic, Violet, Gold, Custom. */
	public String themeName = "Crimson";
	/** Used when themeName is "Custom" (0xRRGGBB). */
	public int customAccent = 0xE01E37;
	public double menuOpacity = 0.94;
	public boolean titleOverlay = true;

	// ---- sus chunks ----
	public boolean susChunks = true;
	/** A chunk is flagged when its score reaches this. Lower = more sensitive (and more false positives). */
	public int susThreshold = 35;
	/** When on, villages / mineshafts / strongholds are much less likely to be flagged. */
	public boolean ignoreNatural = true;
	public boolean susChat = true;
	public boolean susSound = true;
	public boolean susLog = true;

	// ---- players ----
	public boolean playerDetect = true;
	public boolean playerChat = true;
	public boolean playerSound = true;
	public boolean playerLog = true;
	public boolean playerLeave = false;

	// ---- ESP (all through walls) ----
	public boolean susBoxes = true;
	public boolean susTracer = true;
	public int susMaxBoxes = 60;
	public boolean playerEsp = true;
	public boolean playerTracers = true;
	public boolean playerNames = true;
	public boolean storageEsp = true;
	public boolean storageOthers = false;
	public int storageRange = 96;
	/** Fill opacity of ESP boxes, percent. */
	public int boxFill = 12;

	// ---- HUD ----
	public boolean hud = true;
	public boolean hudWatermark = true;
	public boolean hudCoords = true;
	public boolean hudSusList = true;
	public boolean hudPlayers = true;
	public boolean hudRadar = true;
	public int radarRadius = 7;

	// ---- utility modules ----
	public boolean autoTotem = false;
	public boolean fastXp = false;
	public int fastXpDelay = 4;
	public boolean killAura = false;
	public double killAuraRange = 3.2;
	public boolean staffAlerts = true;
	public List<String> staffWatch = new ArrayList<>();

	// ---- misc ----
	public boolean sounds = true;
	public List<String> friends = new ArrayList<>();

	public static Config get() {
		return instance;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("nighthunt.json");
	}

	public static void load() {
		Config loaded = null;
		Path p = path();
		if (Files.exists(p)) {
			try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
				loaded = GSON.fromJson(r, Config.class);
			} catch (Exception e) {
				NightHuntClient.LOGGER.warn("Could not read {} - using defaults. ({})", p, e.toString());
			}
		}
		instance = loaded != null ? loaded : new Config();
		instance.sanitize();
		save();
	}

	public static void save() {
		Path p = path();
		try {
			Files.createDirectories(p.getParent());
			try (Writer w = Files.newBufferedWriter(p, StandardCharsets.UTF_8)) {
				GSON.toJson(instance, w);
			}
		} catch (IOException e) {
			NightHuntClient.LOGGER.warn("Could not write {} ({})", p, e.toString());
		}
	}

	private void sanitize() {
		if (friends == null) {
			friends = new ArrayList<>();
		}
		if (staffWatch == null) {
			staffWatch = new ArrayList<>();
		}
		fastXpDelay = Math.max(2, Math.min(20, fastXpDelay));
		killAuraRange = Math.max(2.5, Math.min(4.5, killAuraRange));
		susThreshold = Math.max(10, Math.min(300, susThreshold));
		susMaxBoxes = Math.max(1, Math.min(300, susMaxBoxes));
		storageRange = Math.max(8, Math.min(512, storageRange));
		radarRadius = Math.max(3, Math.min(16, radarRadius));
		boxFill = Math.max(0, Math.min(80, boxFill));
		menuOpacity = Math.max(0.4, Math.min(1.0, menuOpacity));
		if (themeName == null) {
			themeName = "Crimson";
		}
	}

	/** Scanning only runs while the sus chunk detector is on. */
	public boolean enabledSus() {
		return susChunks;
	}

	public boolean isFriend(String name) {
		for (String f : friends) {
			if (f.equalsIgnoreCase(name)) {
				return true;
			}
		}
		return false;
	}

	public boolean isWatched(String name) {
		for (String watched : staffWatch) {
			if (watched.equalsIgnoreCase(name)) {
				return true;
			}
		}
		return false;
	}
}
