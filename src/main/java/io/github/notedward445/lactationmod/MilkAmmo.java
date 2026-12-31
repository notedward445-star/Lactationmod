package io.github.notedward445.lactationmod;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.enchantment.Enchantment;

public final class MilkAmmo {
	public static final ResourceKey<Enchantment> LACTATION = ResourceKey.create(
			Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("lactationmod", "lactation"));

	private MilkAmmo() {
	}

	public static boolean hasLactation(ItemStack weapon) {
		return weapon.getEnchantments().keySet().stream().anyMatch(holder -> holder.is(LACTATION));
	}

	// Player milk is a milk bucket whose drink effect we replaced with status effects
	public static boolean isPlayerMilk(ItemStack stack) {
		return stack.is(Items.MILK_BUCKET) && !effects(stack).isEmpty();
	}

	private static List<MobEffectInstance> effects(ItemStack stack) {
		List<MobEffectInstance> result = new ArrayList<>();
		Consumable consumable = stack.get(DataComponents.CONSUMABLE);
		if (consumable != null) {
			consumable.onConsumeEffects().forEach(effect -> {
				if (effect instanceof ApplyStatusEffectsConsumeEffect apply) {
					result.addAll(apply.effects());
				}
			});
		}
		return result;
	}

	// Arrows take their effects from the potion contents of the ammo they were made from
	public static void loadEffects(ItemStack milk) {
		milk.set(DataComponents.POTION_CONTENTS,
				new PotionContents(Optional.empty(), Optional.empty(), effects(milk), Optional.empty()));
	}
}
