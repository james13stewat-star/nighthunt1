package dev.nighthunt;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Optional convenience modules. All actions are disabled by default. */
final class UtilityModules {
	private static int xpTicks;
	private UtilityModules() {}

	static void tick(Minecraft mc) {
		Config c = Config.get();
		if (mc.player == null || mc.level == null || mc.gameMode == null) {
			xpTicks = 0;
			return;
		}
		if (c.autoTotem) replenishOffhand(mc);
		if (c.fastXp) throwExperience(mc, c);
		else xpTicks = 0;
		if (c.killAura && mc.gui.screen() == null) attackNearestPlayer(mc, c);
	}

	private static void replenishOffhand(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (mc.gui.screen() != null || player.containerMenu != player.inventoryMenu) return;
		if (player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;
		for (int slot = 0; slot < 36; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.is(Items.TOTEM_OF_UNDYING)) {
				int menuSlot = slot < 9 ? slot + 36 : slot;
				mc.gameMode.handleContainerInput(player.containerMenu.containerId, menuSlot, 40, ContainerInput.SWAP, player);
				return;
			}
		}
	}

	private static void throwExperience(Minecraft mc, Config c) {
		if (mc.gui.screen() != null || !mc.player.getMainHandItem().is(Items.EXPERIENCE_BOTTLE)) {
			xpTicks = 0;
			return;
		}
		if (++xpTicks >= c.fastXpDelay) {
			xpTicks = 0;
			mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
		}
	}

	private static void attackNearestPlayer(Minecraft mc, Config c) {
		LocalPlayer self = mc.player;
		Player target = null;
		double bestDistance = c.killAuraRange * c.killAuraRange;
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (!(entity instanceof Player player) || player == self || !player.isAlive()
				|| c.isFriend(player.getName().getString())) continue;
			double distance = self.distanceToSqr(player);
			if (distance < bestDistance) {
				bestDistance = distance;
				target = player;
			}
		}
		if (target != null && self.getAttackStrengthScale(0.5f) >= 0.92f) {
			mc.gameMode.attack(self, target);
			self.swing(InteractionHand.MAIN_HAND);
		}
	}
}
