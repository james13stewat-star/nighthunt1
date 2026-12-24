package dev.nighthunt;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import net.fabricmc.loader.api.FabricLoader;

/** Chat messages and log files. Log files live in .minecraft/nighthunt/. */
final class Log {
	private Log() {}

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

	static void append(String file, String line) {
		try {
			Path dir = FabricLoader.getInstance().getGameDir().resolve("nighthunt");
			Files.createDirectories(dir);
			String text = LocalDateTime.now().format(TIME) + "  " + line + System.lineSeparator();
			Files.writeString(dir.resolve(file), text, StandardCharsets.UTF_8, StandardOpenOption.CREATE,
				StandardOpenOption.APPEND);
		} catch (IOException | RuntimeException e) {
			// logging must never break the game
		}
	}

	/** Prints a line in your own chat (only you see it). */
	static void say(String message) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.sendSystemMessage(Component.literal("\u00A78[\u00A7" + Theme.chatCode() + "NightHunt\u00A78] \u00A7f" + message));
		}
	}

	static String dimName(int dim) {
		return dim == 1 ? "Nether" : dim == 2 ? "End" : "Overworld";
	}
}
