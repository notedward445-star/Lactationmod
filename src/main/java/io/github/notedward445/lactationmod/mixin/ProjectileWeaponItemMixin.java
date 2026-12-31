package io.github.notedward445.lactationmod.mixin;

import io.github.notedward445.lactationmod.MilkAmmo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProjectileWeaponItem.class)
public class ProjectileWeaponItemMixin {
	@Inject(method = "useAmmo", at = @At("RETURN"))
	private static void lactationmod$spendMilk(ItemStack weapon, ItemStack ammo, LivingEntity holder,
			boolean forceInfinite, CallbackInfoReturnable<ItemStack> cir) {
		ItemStack used = cir.getReturnValue();
		if (!MilkAmmo.isPlayerMilk(used)) {
			return;
		}
		// Stops the shot milk being picked back up off the ground
		used.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
		// Hand back the empty bucket
		if (!forceInfinite && holder instanceof Player player && !player.level().isClientSide()
				&& !player.hasInfiniteMaterials()) {
			player.getInventory().add(new ItemStack(Items.BUCKET));
		}
	}
}
