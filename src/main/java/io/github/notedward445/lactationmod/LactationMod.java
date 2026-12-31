package io.github.notedward445.lactationmod;

import java.util.List;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

public class LactationMod implements ModInitializer {
	// Effect length in ticks (20 ticks = 1 second)
	private static final int STRENGTH_TICKS = 20 * 60;
	private static final int REGENERATION_TICKS = 20 * 15;
	private static final int ABSORPTION_TICKS = 20 * 120;

	@Override
	public void onInitialize() {
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			ItemStack held = player.getItemInHand(hand);
			if (player.isSpectator() || !held.is(Items.BUCKET)) {
				return InteractionResult.PASS;
			}

			ItemStack milk;
			if (entity instanceof Player target) {
				milk = playerMilk(target);
			} else if (entity instanceof Villager villager && !villager.isBaby()) {
				milk = new ItemStack(Items.MILK_BUCKET);
				milk.set(DataComponents.ITEM_NAME, Component.literal("Villager Milk"));
			} else {
				return InteractionResult.PASS;
			}

			player.playSound(SoundEvents.COW_MILK, 1.0F, 1.0F);
			player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, milk));
			return InteractionResult.SUCCESS;
		});
	}

	private static ItemStack playerMilk(Player source) {
		ItemStack milk = new ItemStack(Items.MILK_BUCKET);
		milk.set(DataComponents.ITEM_NAME,
				Component.literal(source.getName().getString() + "'s Milk"));
		// Replaces vanilla milk's "clear all effects" with the three buffs
		milk.set(DataComponents.CONSUMABLE, Consumables.defaultDrink()
				.onConsume(new ApplyStatusEffectsConsumeEffect(List.of(
						new MobEffectInstance(MobEffects.STRENGTH, STRENGTH_TICKS),
						new MobEffectInstance(MobEffects.REGENERATION, REGENERATION_TICKS),
						new MobEffectInstance(MobEffects.ABSORPTION, ABSORPTION_TICKS))))
				.build());
		return milk;
	}
}
