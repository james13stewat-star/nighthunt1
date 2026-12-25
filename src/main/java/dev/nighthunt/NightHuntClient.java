package dev.nighthunt;

import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;

/**
 * NightHunt - a client-side base hunting toolkit for anarchy servers.
 * It only reads what the server already sends your client (loaded chunks, nearby entities) and draws on your screen.
 */
public final class NightHuntClient implements ClientModInitializer {
	public static final String MOD_ID = "nighthunt";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** Set by /nh gui; handled on the next tick so the chat screen can finish closing first. */
	static volatile boolean pendingGui;

	private static KeyMapping guiKey;

	@Override
	public void onInitializeClient() {
		Config.load();

		guiKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
			"key.nighthunt.gui", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			boolean open = pendingGui;
			pendingGui = false;
			while (guiKey.consumeClick()) {
				open = true;
			}
			if (open && client.player != null && client.gui.screen() == null) {
				client.gui.setScreen(new ClickGuiScreen());
			}
			SusChunks.tick(client);
			Tracker.tick(client);
			UtilityModules.tick(client);
		});

		ClientChunkEvents.CHUNK_LOAD.register(SusChunks::onLoad);
		ClientChunkEvents.CHUNK_UNLOAD.register(SusChunks::onUnload);

		// through-wall boxes, lines and labels (vanilla gizmos)
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> Esp.emit());

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "hud"), (graphics, deltaTracker) -> Hud.render(graphics));

		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (screen instanceof TitleScreen) {
				ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, tickProgress) -> MenuOverlay.draw(graphics));
			} else {
				String name = screen.getClass().getSimpleName().toLowerCase(java.util.Locale.ROOT);
				if (name.contains("loading") || name.contains("progress")) {
					ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, tickProgress) -> MenuOverlay.drawLoading(graphics));
				}
			}
		});

		Commands.register();
		LOGGER.info("NightHunt loaded. Right Shift opens the menu, /nh for commands.");
	}
}
