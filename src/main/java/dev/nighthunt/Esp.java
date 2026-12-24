package dev.nighthunt;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * All the 3D drawing. Uses vanilla "gizmos" with setAlwaysOnTop(), which is how the game itself draws debug
 * boxes and lines through walls, so no custom shaders or render pipelines are needed.
 * Gizmo coordinates are plain world coordinates.
 */
final class Esp {
	private Esp() {}

	private static final int FRIEND = 0x39FF6A;
	private static final int[] STORAGE_COLORS = {0, 0xFFA726, 0xEF5350, 0xAB47BC, 0xEC407A, 0xFFCA28, 0x26C6DA};

	/** Called every frame from LevelRenderEvents.BEFORE_GIZMOS. */
	static void emit() {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		LocalPlayer player = mc.player;
		if (level == null || player == null) {
			return;
		}
		Config c = Config.get();
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Vec3 tracerStart = player.getEyePosition().add(player.getLookAngle().scale(1.5));
		int accent = Theme.accent();

		if (c.susChunks && c.susBoxes) {
			susBoxes(c, player, tracerStart, accent);
		}
		if (c.playerEsp) {
			players(c, level, player, partial, tracerStart, accent);
		}
		if (c.storageEsp) {
			storage(c, player);
		}
	}

	private static void susBoxes(Config c, LocalPlayer player, Vec3 tracerStart, int accent) {
		List<SusChunks.Found> found = SusChunks.foundHere(player.getX(), player.getZ());
		int drawn = 0;
		for (SusChunks.Found f : found) {
			if (drawn >= c.susMaxBoxes) {
				break;
			}
			double x0 = f.cx * 16;
			double z0 = f.cz * 16;
			double y0 = f.minY;
			double y1 = Math.max(f.maxY + 1, f.minY + 3);
			float ratio = f.score / (float) Math.max(1, c.susThreshold);
			float strokeA = ratio >= 2.5f ? 1.0f : ratio >= 1.5f ? 0.9f : 0.7f;
			float fillA = (c.boxFill / 100f) * (ratio >= 2.5f ? 1.6f : 1.0f);
			Gizmos.cuboid(new AABB(x0, y0, z0, x0 + 16, y1, z0 + 16),
				GizmoStyle.strokeAndFill(Theme.argb(accent, strokeA), 2.0f, Theme.argb(accent, fillA))).setAlwaysOnTop();
			Gizmos.billboardText("SUS " + f.score, new Vec3(x0 + 8, y1 + 1.0, z0 + 8),
				TextGizmo.Style.forColorAndCentered(Theme.argb(accent, 1f))).setAlwaysOnTop();
			if (drawn == 0 && c.susTracer) {
				Vec3 target = new Vec3(f.centerX(), (f.minY + f.maxY) / 2.0, f.centerZ());
				Gizmos.line(tracerStart, target, Theme.argb(accent, 0.9f)).setAlwaysOnTop();
			}
			drawn++;
		}
	}

	private static void players(Config c, ClientLevel level, LocalPlayer self, float partial, Vec3 tracerStart, int accent) {
		for (Entity e : level.entitiesForRendering()) {
			if (!(e instanceof Player p) || p == self) {
				continue;
			}
			String name = p.getName().getString();
			boolean friend = c.isFriend(name);
			int rgb = friend ? FRIEND : accent;

			// smooth the 20 Hz position updates so the box does not jitter
			double ix = Mth.lerp(partial, p.xo, p.getX());
			double iy = Mth.lerp(partial, p.yo, p.getY());
			double iz = Mth.lerp(partial, p.zo, p.getZ());
			AABB box = p.getBoundingBox().move(ix - p.getX(), iy - p.getY(), iz - p.getZ());

			Gizmos.cuboid(box, GizmoStyle.strokeAndFill(Theme.argb(rgb, 1f), 2.0f, Theme.argb(rgb, c.boxFill / 100f)))
				.setAlwaysOnTop();
			if (c.playerNames) {
				int dist = (int) self.distanceTo(p);
				Gizmos.billboardText(name + "  " + dist + "m", new Vec3((box.minX + box.maxX) / 2, box.maxY + 0.6, (box.minZ + box.maxZ) / 2),
					TextGizmo.Style.forColorAndCentered(Theme.argb(rgb, 1f))).setAlwaysOnTop();
			}
			if (c.playerTracers) {
				Gizmos.line(tracerStart, box.getCenter(), Theme.argb(rgb, 0.8f)).setAlwaysOnTop();
			}
		}
	}

	private static void storage(Config c, LocalPlayer player) {
		double range = c.storageRange;
		double rangeSq = range * range;
		double px = player.getX();
		double py = player.getY();
		double pz = player.getZ();
		int[] budget = {600};
		SusChunks.forEachLoaded(chunk -> {
			var cp = chunk.getPos();
			double cdx = cp.x() * 16 + 8 - px;
			double cdz = cp.z() * 16 + 8 - pz;
			double reach = range + 16;
			if (cdx * cdx + cdz * cdz > reach * reach) {
				return;
			}
			for (BlockEntity be : chunk.getBlockEntities().values()) {
				if (budget[0] <= 0) {
					return;
				}
				int kind = BlockClassifier.storageKind(SusChunks.pathOf(be.getBlockState().getBlock()));
				if (kind == 0 || (kind == 6 && !c.storageOthers)) {
					continue;
				}
				BlockPos pos = be.getBlockPos();
				double dx = pos.getX() + 0.5 - px;
				double dy = pos.getY() + 0.5 - py;
				double dz = pos.getZ() + 0.5 - pz;
				if (dx * dx + dy * dy + dz * dz > rangeSq) {
					continue;
				}
				int rgb = STORAGE_COLORS[kind];
				Gizmos.cuboid(new AABB(pos).inflate(0.01),
					GizmoStyle.strokeAndFill(Theme.argb(rgb, 1f), 2.0f, Theme.argb(rgb, c.boxFill / 100f))).setAlwaysOnTop();
				budget[0]--;
			}
		});
	}
}
