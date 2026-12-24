package inventorsapprentice.power;

import inventorsapprentice.content.ModContent;
import inventorsapprentice.rules.Profile;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Armor uses the sword's powers on whatever hits him. */
public final class Armor {
	private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS);
	private static final Map<UUID, Integer> LAST = new HashMap<>();

	private Armor() {
	}

	private static Profile worn(LivingEntity who, EquipmentSlot slot) {
		ItemStack stack = who.getItemBySlot(slot);
		return ModContent.GEAR.containsValue(stack.getItem()) ? stack.get(ModContent.PROFILE) : null;
	}

	public static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer && source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypes.LAVA)
				&& SLOTS.stream().map(s -> worn(entity, s)).anyMatch(p -> p != null && p.level("heat_proof") > 0)));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (!(entity instanceof ServerPlayer player) || !player.isAlive() || !(source.getEntity() instanceof LivingEntity attacker) || attacker instanceof Player) return;
			int now = player.level().getServer().getTickCount();
			if (now - LAST.getOrDefault(player.getUUID(), -1000) < 10) return;
			LAST.put(player.getUUID(), now);
			SLOTS.forEach(slot -> hitBack(player, attacker, slot));
		});
	}

	public static void hitBack(ServerPlayer player, LivingEntity attacker, EquipmentSlot slot) {
		Profile profile = worn(player, slot);
		if (profile == null) return;
		Powers.hit(player.level(), attacker, player, profile);
		if (profile.level("speedy") > 0) Powers.effect(player, MobEffects.SPEED, 80, profile.level("speedy"));
		if (profile.level("see_through") > 0) Powers.effect(player, MobEffects.INVISIBILITY, 60 * profile.level("see_through"), 0);
		ItemStack stack = player.getItemBySlot(slot);
		boolean last = !player.hasInfiniteMaterials() && stack.getDamageValue() + 1 >= stack.getMaxDamage();
		stack.hurtAndBreak(1, player, slot);
		if (last) Powers.finale(player.level(), player.position(), player, profile);
	}
}
