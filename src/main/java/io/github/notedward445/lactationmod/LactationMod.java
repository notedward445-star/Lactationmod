package io.github.notedward445.lactationmod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

public class LactationMod implements ModInitializer {
	private static final int EFFECT_TICKS = 20 * 60; // 1 minute
	private static final int EFFECTS_PER_PLAYER = 2;

	private static final List<Holder<MobEffect>> POOL = List.of(
			MobEffects.SPEED, MobEffects.SLOWNESS, MobEffects.HASTE, MobEffects.MINING_FATIGUE,
			MobEffects.STRENGTH, MobEffects.WEAKNESS, MobEffects.JUMP_BOOST, MobEffects.SLOW_FALLING,
			MobEffects.REGENERATION, MobEffects.RESISTANCE, MobEffects.ABSORPTION,
			MobEffects.FIRE_RESISTANCE, MobEffects.WATER_BREATHING, MobEffects.NIGHT_VISION,
			MobEffects.INVISIBILITY, MobEffects.GLOWING, MobEffects.LUCK,
			MobEffects.HUNGER, MobEffects.NAUSEA, MobEffects.POISON);

	// Saved with the player, and kept after death
	private static final AttachmentType<List<Holder<MobEffect>>> MILK_EFFECTS = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath("lactationmod", "milk_effects"),
			builder -> builder
					.persistent(BuiltInRegistries.MOB_EFFECT.holderByNameCodec().listOf())
					.copyOnDeath());

	@Override
	public void onInitialize() {
		// Some chests only roll set enchantments, so any chest book has a chance to become Lactation
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			boolean chest = table.unwrapKey()
					.map(key -> key.identifier().getPath().startsWith("chests/"))
					.orElse(false);
			if (!chest) {
				return;
			}
			for (ItemStack drop : drops) {
				if (drop.is(Items.ENCHANTED_BOOK) && context.getRandom().nextFloat() < BOOK_CHANCE) {
					ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
					enchantments.set(context.getLevel().registryAccess()
							.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(MilkAmmo.LACTATION), 1);
					drop.set(DataComponents.STORED_ENCHANTMENTS, enchantments.toImmutable());
				}
			}
		});

		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
				dispatcher.register(Commands.literal("selfmilk").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					ItemStack milk = playerMilk(player);
					if (!player.getInventory().add(milk)) {
						context.getSource().sendFailure(Component.literal("Your inventory is full."));
						return 0;
					}
					return 1;
				})));

		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			ItemStack held = player.getItemInHand(hand);
			if (!player.isSpectator() && entity instanceof Player target && MilkAmmo.isPlayerMilk(held)) {
				if (!level.isClientSide()) {
					feed(player, target, hand, level);
				}
				return InteractionResult.SUCCESS; // stops the feeder drinking it
			}
			if (player.isSpectator() || !held.is(Items.BUCKET)) {
				return InteractionResult.PASS;
			}

			// The server rolls and saves the effects, so it does the milking
			if (level.isClientSide()) {
				return entity instanceof Player || entity instanceof Villager v && !v.isBaby()
						? InteractionResult.SUCCESS : InteractionResult.PASS;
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

			level.playSound(null, entity.blockPosition(), SoundEvents.COW_MILK, SoundSource.PLAYERS, 1.0F, 1.0F);
			player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, milk));
			return InteractionResult.SUCCESS;
		});
	}

	private static final float BOOK_CHANCE = 0.1F;

	// Ticks of holding right-click needed, about the same as drinking
	private static final int FEED_TICKS = 32;
	private static final Map<UUID, Feeding> FEEDING = new HashMap<>();

	private record Feeding(UUID target, long start, long last) {
	}

	// Called repeatedly while right-click is held on a player
	private static void feed(Player feeder, Player target, InteractionHand hand, Level level) {
		long now = level.getGameTime();
		Feeding feeding = FEEDING.get(feeder.getUUID());
		// Start over if the button was released or the target changed
		if (feeding == null || !feeding.target().equals(target.getUUID()) || now - feeding.last() > 8) {
			feeding = new Feeding(target.getUUID(), now, now);
		}

		if (now - feeding.start() < FEED_TICKS) {
			FEEDING.put(feeder.getUUID(), new Feeding(feeding.target(), feeding.start(), now));
			return;
		}

		FEEDING.remove(feeder.getUUID());
		ItemStack held = feeder.getItemInHand(hand);
		held.get(DataComponents.CONSUMABLE).onConsume(level, target, held.copy());
		feeder.setItemInHand(hand, ItemUtils.createFilledResult(held, feeder, new ItemStack(Items.BUCKET)));
	}

	private static ItemStack playerMilk(Player source) {
		ItemStack milk = new ItemStack(Items.MILK_BUCKET);
		milk.set(DataComponents.ITEM_NAME,
				Component.literal(source.getName().getString() + "'s Milk"));
		// Replaces vanilla milk's "clear all effects" with this player's own effects
		milk.set(DataComponents.CONSUMABLE, Consumables.defaultDrink()
				.onConsume(new ApplyStatusEffectsConsumeEffect(effectsOf(source).stream()
						.map(effect -> new MobEffectInstance(effect, EFFECT_TICKS))
						.toList()))
				.build());
		return milk;
	}

	private static List<Holder<MobEffect>> effectsOf(Player player) {
		List<Holder<MobEffect>> effects = player.getAttached(MILK_EFFECTS);
		if (effects == null) {
			List<Holder<MobEffect>> shuffled = new ArrayList<>(POOL);
			Collections.shuffle(shuffled);
			effects = List.copyOf(shuffled.subList(0, EFFECTS_PER_PLAYER));
			player.setAttached(MILK_EFFECTS, effects);
		}
		return effects;
	}
}
