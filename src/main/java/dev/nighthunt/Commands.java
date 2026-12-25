package dev.nighthunt;

import java.util.List;
import java.util.Locale;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

/** /nh and /nighthunt. Client-side only; nothing is sent to the server. */
final class Commands {
	private Commands() {}

	static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
			dispatcher.register(root("nh"));
			dispatcher.register(root("nighthunt"));
		});
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> root(String name) {
		return ClientCommands.literal(name)
			.executes(ctx -> help(ctx.getSource()))
			.then(ClientCommands.literal("gui").executes(ctx -> {
				NightHuntClient.pendingGui = true; // opened on the next tick, after the chat screen has closed
				return 1;
			}))
			.then(ClientCommands.literal("list").executes(ctx -> list(ctx.getSource())))
			.then(ClientCommands.literal("clear").executes(ctx -> {
				SusChunks.clearFound();
				Log.say("Cleared the found list.");
				return 1;
			}))
			.then(ClientCommands.literal("rescan").executes(ctx -> {
				SusChunks.rescanAll();
				Log.say("Rescanning every loaded chunk...");
				return 1;
			}))
			.then(ClientCommands.literal("threshold")
				.then(ClientCommands.argument("value", IntegerArgumentType.integer(10, 300))
					.executes(ctx -> {
						Config.get().susThreshold = IntegerArgumentType.getInteger(ctx, "value");
						Config.save();
						SusChunks.rescanAll();
						Log.say("Threshold set to " + Config.get().susThreshold);
						return 1;
					})))
			.then(ClientCommands.literal("theme")
				.then(ClientCommands.argument("name", StringArgumentType.word())
					.executes(ctx -> theme(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
			.then(ClientCommands.literal("staff")
				.then(ClientCommands.literal("add")
					.then(ClientCommands.argument("player", StringArgumentType.word())
						.executes(ctx -> watch(ctx.getSource(), true, StringArgumentType.getString(ctx, "player")))))
				.then(ClientCommands.literal("remove")
					.then(ClientCommands.argument("player", StringArgumentType.word())
						.executes(ctx -> watch(ctx.getSource(), false, StringArgumentType.getString(ctx, "player")))))
				.then(ClientCommands.literal("list").executes(ctx -> {
					List<String> watched = Config.get().staffWatch;
					Log.say(watched.isEmpty() ? "Player watchlist is empty." : "Watchlist: " + String.join(", ", watched));
					return 1;
				})))
			.then(ClientCommands.literal("friend")
				.then(ClientCommands.literal("add")
					.then(ClientCommands.argument("player", StringArgumentType.word())
						.executes(ctx -> friend(ctx.getSource(), true, StringArgumentType.getString(ctx, "player")))))
				.then(ClientCommands.literal("remove")
					.then(ClientCommands.argument("player", StringArgumentType.word())
						.executes(ctx -> friend(ctx.getSource(), false, StringArgumentType.getString(ctx, "player")))))
				.then(ClientCommands.literal("list").executes(ctx -> {
					List<String> f = Config.get().friends;
					Log.say(f.isEmpty() ? "No friends added." : "Friends: " + String.join(", ", f));
					return 1;
				})));
	}

	private static int help(FabricClientCommandSource s) {
		String[] lines = {
			"NightHunt - Right Shift opens the menu",
			"/nh list                      found sus chunks (nearest first)",
			"/nh clear | rescan            clear the list / scan everything again",
			"/nh threshold <10-300>        how sensitive the detector is",
			"/nh theme <name>              " + String.join(", ", Theme.NAMES),
			"/nh friend add|remove|list    friends are never alerted",
			"/nh staff add|remove|list     manual player watchlist alerts",
			"/nh gui                       open the menu"
		};
		for (String l : lines) {
			s.sendFeedback(Component.literal(l));
		}
		return 1;
	}

	private static int list(FabricClientCommandSource s) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return 0;
		}
		List<SusChunks.Found> found = SusChunks.foundHere(mc.player.getX(), mc.player.getZ());
		if (found.isEmpty()) {
			Log.say("Nothing flagged in this dimension yet.");
			return 1;
		}
		Log.say("Sus chunks here (" + found.size() + "), nearest first:");
		for (int i = 0; i < Math.min(12, found.size()); i++) {
			SusChunks.Found f = found.get(i);
			double dx = f.centerX() - mc.player.getX();
			double dz = f.centerZ() - mc.player.getZ();
			s.sendFeedback(Component.literal(" " + (i + 1) + ".  " + (int) f.centerX() + ", " + (int) f.centerZ()
				+ "   score " + f.score + "   " + (int) Math.sqrt(dx * dx + dz * dz) + " blocks   y " + f.minY + ".." + f.maxY
				+ (f.top == null || f.top.isEmpty() ? "" : "   " + f.top)));
		}
		return 1;
	}

	private static int theme(FabricClientCommandSource s, String name) {
		for (String n : Theme.NAMES) {
			if (n.equalsIgnoreCase(name)) {
				Config.get().themeName = n;
				Config.save();
				Log.say("Theme: " + n);
				return 1;
			}
		}
		s.sendError(Component.literal("Unknown theme. Options: " + String.join(", ", Theme.NAMES).toLowerCase(Locale.ROOT)));
		return 0;
	}

	private static int watch(FabricClientCommandSource s, boolean add, String player) {
		Config c = Config.get();
		if (add) {
			if (!c.isWatched(player)) c.staffWatch.add(player);
			Log.say("Added " + player + " to the manual watchlist.");
		} else {
			c.staffWatch.removeIf(name -> name.equalsIgnoreCase(player));
			Log.say("Removed " + player + " from the manual watchlist.");
		}
		Config.save();
		return 1;
	}

	private static int friend(FabricClientCommandSource s, boolean add, String player) {
		Config c = Config.get();
		if (add) {
			if (!c.isFriend(player)) {
				c.friends.add(player);
			}
			Log.say("Added " + player + " as a friend (no alerts, green ESP).");
		} else {
			c.friends.removeIf(f -> f.equalsIgnoreCase(player));
			Log.say("Removed " + player + ".");
		}
		Config.save();
		return 1;
	}
}
