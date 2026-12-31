package io.github.notedward445.lactationmod.mixin;

import io.github.notedward445.lactationmod.MilkAmmo;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class PlayerMixin {
	// A Lactation bow or crossbow loads player milk before any arrows
	@Inject(method = "getProjectile", at = @At("HEAD"), cancellable = true)
	private void lactationmod$useMilk(ItemStack weapon, CallbackInfoReturnable<ItemStack> cir) {
		if (!MilkAmmo.hasLactation(weapon)) {
			return;
		}
		Player player = (Player) (Object) this;
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (MilkAmmo.isPlayerMilk(stack)) {
				MilkAmmo.loadEffects(stack);
				cir.setReturnValue(stack);
				return;
			}
		}
	}
}
