package inventorsapprentice.power;

import inventorsapprentice.rules.Profile;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What every trait does. Built from a few shared actions. Area effects only ever touch monsters, and nothing here can change blocks except frosty ice. */
public final class Powers {
	private Powers() {
	}

	// Shared actions

	/** Moves something, and makes sure a player's own screen agrees. */
	static void fling(Entity entity, double x, double y, double z) {
		entity.setDeltaMovement(entity.getDeltaMovement().add(x, y, z));
		entity.needsSync = true;
		if (y > 0) entity.resetFallDistance();
		if (entity instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
	}

	static void lift(Entity entity, double speed) {
		Vec3 now = entity.getDeltaMovement();
		fling(entity, 0, speed - now.y, 0);
		if (entity instanceof ServerPlayer player) Boots.softLanding(player);
	}

	static void burst(ServerLevel level, SimpleParticleType particle, Vec3 at, int count, double spread, double speed) {
		level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, speed);
	}

	static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, 0.7F, pitch);
	}

	static void effect(LivingEntity entity, Holder<MobEffect> effect, int ticks, int strength) {
		entity.addEffect(new MobEffectInstance(effect, ticks, strength, true, false));
	}

	static List<LivingEntity> monsters(ServerLevel level, Vec3 at, double range, Entity except) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range), e -> e instanceof Enemy && e != except && e.isAlive());
	}

	static void shove(ServerLevel level, Vec3 at, double range, double power, float damage) {
		for (LivingEntity mob : monsters(level, at, range, null)) {
			Vec3 away = mob.position().subtract(at).multiply(1, 0, 1).normalize().scale(power);
			fling(mob, away.x, 0.35, away.z);
			if (damage > 0) mob.hurtServer(level, level.damageSources().magic(), damage);
		}
	}

	static void zap(ServerLevel level, Vec3 at, int strength, Entity except, int targets) {
		monsters(level, at, 3 + strength, except).stream().limit(targets).forEach(mob -> {
			Vec3 to = mob.position().add(0, 1, 0);
			for (int i = 0; i <= 8; i++) burst(level, ParticleTypes.ELECTRIC_SPARK, at.lerp(to, i / 8.0), 2, 0.05, 0.02);
			mob.hurtServer(level, level.damageSources().magic(), strength * 2);
		});
	}

	static void pullItems(ServerLevel level, Vec3 at, double range) {
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(range))) {
			Vec3 pull = at.subtract(item.position());
			if (pull.lengthSqr() > 1) fling(item, pull.x * 0.12, pull.y * 0.12 + 0.05, pull.z * 0.12);
		}
	}

	static void party(ServerLevel level, Vec3 at, int beats) {
		float[] tune = {1.0F, 1.26F, 1.5F, 1.26F, 1.68F, 1.5F, 1.26F, 1.0F};
		for (int i = 0; i < beats; i++) {
			int beat = i;
			Later.in(1 + i * 4, () -> {
				sound(level, at, SoundEvents.NOTE_BLOCK_PLING.value(), tune[beat % tune.length]);
				burst(level, ParticleTypes.NOTE, at.add(0, 1.5, 0), 4, 0.8, 1);
			});
		}
	}

	private static double forward(Entity entity, boolean x) {
		double turn = Math.toRadians(entity.getYRot());
		return x ? -Math.sin(turn) : Math.cos(turn);
	}

	// Blocks: something stepped on it

	public static void block(ServerLevel level, BlockPos pos, LivingEntity who, Profile profile) {
		Vec3 top = Vec3.atCenterOf(pos).add(0, 0.7, 0);
		profile.traits().keySet().forEach(trait -> block(level, top, who, trait, profile.level(trait)));
		echo(level, top, profile, trait -> block(level, top, who, trait, 1));
		Map<String, Touching.Extra> extras = Touching.extras(level, pos, profile);
		extras.forEach((trait, extra) -> block(level, top, who, trait, extra.strength()));
		if (!extras.isEmpty() && who instanceof ServerPlayer player) player.sendOverlayMessage(Touching.message(level, extras));
		quirk(level, top, profile);
	}

	private static void block(ServerLevel level, Vec3 top, LivingEntity who, String trait, int strength) {
		switch (trait) {
			case "bouncy" -> {
				lift(who, 0.5 + strength * 0.3);
				burst(level, ParticleTypes.ITEM_SLIME, top, 8, 0.3, 0.1);
				sound(level, top, SoundEvents.SLIME_JUMP, 1.2F);
			}
			case "electric" -> {
				burst(level, ParticleTypes.ELECTRIC_SPARK, top, 12 * strength, 0.5, 0.2);
				zap(level, top, strength, who, 2 * strength);
			}
			case "floaty" -> {
				effect(who, MobEffects.LEVITATION, 10 + 10 * strength, 1);
				Later.in(12 + 10 * strength, () -> effect(who, MobEffects.SLOW_FALLING, 80, 0));
				burst(level, ParticleTypes.CLOUD, top, 6, 0.4, 0.02);
			}
			case "slippery" -> fling(who, forward(who, true) * strength * 0.35, 0.05, forward(who, false) * strength * 0.35);
			case "explosive" -> {
				boom(level, top, strength);
				lift(who, 0.3 + strength * 0.2);
			}
			case "heat_proof" -> burst(level, ParticleTypes.FLAME, top, 4, 0.3, 0.01);
			case "magnetic" -> pullItems(level, top, 4 + 3 * strength);
			case "speedy" -> effect(who, MobEffects.SPEED, 60, strength);
			case "disco" -> party(level, top, 4);
			case "firework" -> {
				burst(level, ParticleTypes.FIREWORK, top, 20 * strength, 0.2, 0.3);
				sound(level, top, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1);
				Later.in(15, () -> fireworks(level, top.add(0, 6, 0), strength));
			}
			case "stormy" -> {
				burst(level, ParticleTypes.CLOUD, top.add(0, 3, 0), 20, 0.7, 0.01);
				burst(level, ParticleTypes.FALLING_WATER, top.add(0, 2.8, 0), 15 * strength, 0.6, 0);
			}
			case "frosty" -> {
				burst(level, ParticleTypes.SNOWFLAKE, top, 15 * strength, 1, 0.05);
				monsters(level, top, 2 + strength, who).forEach(mob -> effect(mob, MobEffects.SLOWNESS, 80, strength));
			}
			case "ghostly" -> burst(level, ParticleTypes.SOUL, top, 3, 0.3, 0.02);
			case "thumpy" -> stomp(level, top, strength);
			case "flippy" -> MoonPowers.flip(who, 20 + 10 * strength);
			case "phasing" -> MoonPowers.nextBlock(level, BlockPos.containing(top).below(), who, strength);
			case "slow_mo" -> {
				MoonPowers.slowDown(level, top, 4 + 2 * strength, who, 80, strength);
				burst(level, ParticleTypes.END_ROD, top, 6, 0.6, 0);
				sound(level, top, SoundEvents.WARDEN_HEARTBEAT, 0.7F);
			}
			case "giant" -> MoonPowers.size(who, 1 + strength * 0.35, 200);
			case "shrinky" -> MoonPowers.size(who, 1 - strength * 0.25, 200);
			case "clucky" -> {
				MoonPowers.cluck(level, top, 8 * strength);
				lift(who, 0.4);
			}
			default -> {
			}
		}
	}

	// Boots: he jumped, he landed, or he is just wearing them

	public static void jump(ServerLevel level, ServerPlayer player, Profile profile) {
		profile.traits().keySet().forEach(trait -> jump(level, player, trait, profile.level(trait)));
		echo(level, player.position(), profile, trait -> jump(level, player, trait, 1));
		quirk(level, player.position(), profile);
	}

	private static void jump(ServerLevel level, ServerPlayer player, String trait, int strength) {
		Vec3 feet = player.position();
		switch (trait) {
			case "bouncy" -> {
				lift(player, 0.45 + strength * 0.2);
				burst(level, ParticleTypes.ITEM_SLIME, feet, 8, 0.3, 0.1);
				sound(level, feet, SoundEvents.SLIME_JUMP, 1.3F);
			}
			case "electric" -> burst(level, ParticleTypes.ELECTRIC_SPARK, feet, 10 * strength, 0.4, 0.2);
			case "explosive" -> {
				lift(player, 0.5 + strength * 0.2);
				boom(level, feet, strength);
			}
			case "firework" -> {
				lift(player, 0.6 + strength * 0.25);
				burst(level, ParticleTypes.FIREWORK, feet, 20 * strength, 0.2, 0.15);
				sound(level, feet, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1);
			}
			case "stormy" -> {
				lift(player, 0.5 + strength * 0.15);
				burst(level, ParticleTypes.CLOUD, feet, 12, 0.4, 0.03);
				sound(level, feet, SoundEvents.BREEZE_JUMP, 1);
			}
			case "disco" -> party(level, feet, 2);
			case "flippy" -> MoonPowers.flip(player, 10 + 8 * strength);
			case "phasing" -> {
				if (player.isShiftKeyDown()) MoonPowers.throughWall(level, player, strength);
			}
			case "clucky" -> {
				lift(player, 0.45 + strength * 0.1);
				MoonPowers.cluck(level, feet, 6 * strength);
			}
			default -> {
			}
		}
	}

	public static void land(ServerLevel level, ServerPlayer player, Profile profile, double fell) {
		int strength = profile.level("thumpy");
		if (strength > 0 && fell > 1) stomp(level, player.position(), strength);
	}

	/** Runs four times a second while worn. */
	public static void wearing(ServerLevel level, ServerPlayer player, Profile profile) {
		Vec3 feet = player.position();
		boolean moving = player.isSprinting();
		for (Map.Entry<String, Integer> entry : profile.traits().entrySet()) {
			int strength = profile.level(entry.getKey());
			switch (entry.getKey()) {
				case "floaty" -> effect(player, MobEffects.SLOW_FALLING, 15, 0);
				case "speedy" -> effect(player, MobEffects.SPEED, 15, strength - 1);
				case "see_through" -> effect(player, MobEffects.NIGHT_VISION, 260, 0);
				case "slippery" -> {
					if (moving && player.onGround()) fling(player, forward(player, true) * 0.12 * strength, 0, forward(player, false) * 0.12 * strength);
				}
				case "glowing" -> burst(level, ParticleTypes.WAX_ON, feet, 1, 0.1, 0);
				case "electric" -> {
					if (moving) burst(level, ParticleTypes.ELECTRIC_SPARK, feet, 3, 0.2, 0.05);
				}
				case "disco" -> {
					if (moving) burst(level, ParticleTypes.NOTE, feet, 1, 0.2, 1);
				}
				case "magnetic" -> pullItems(level, feet, 2 + 2 * strength);
				case "ghostly" -> {
					if (player.isShiftKeyDown()) effect(player, MobEffects.INVISIBILITY, 15, 0);
				}
				case "frosty" -> freezeWater(level, player.blockPosition().below(), strength);
				case "clucky" -> effect(player, MobEffects.SLOW_FALLING, 15, 0);
				case "giant" -> MoonPowers.size(player, 1 + strength * 0.35, 15);
				case "shrinky" -> MoonPowers.size(player, 1 - strength * 0.25, 15);
				case "slow_mo" -> {
					if (player.isShiftKeyDown()) {
						MoonPowers.slowDown(level, feet, 4 + 2 * strength, player, 15, strength);
						effect(player, MobEffects.SLOW_FALLING, 15, 0);
						burst(level, ParticleTypes.END_ROD, feet.add(0, 1, 0), 1, 0.8, 0);
					}
				}
				default -> {
				}
			}
		}
	}

	private static void freezeWater(ServerLevel level, BlockPos under, int reach) {
		for (BlockPos pos : BlockPos.betweenClosed(under.offset(-reach, 0, -reach), under.offset(reach, 0, reach))) {
			if (level.getBlockState(pos) == Blocks.WATER.defaultBlockState() && level.isEmptyBlock(pos.above())) {
				level.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
				level.scheduleTick(pos.immutable(), Blocks.FROSTED_ICE, 60 + level.getRandom().nextInt(60));
			}
		}
	}

	// Sword: he hit something

	public static void hit(ServerLevel level, LivingEntity target, LivingEntity attacker, Profile profile) {
		profile.traits().keySet().forEach(trait -> hit(level, target, attacker, trait, profile.level(trait)));
		if (profile.level("echo") > 0) {
			Later.in(12, () -> {
				if (!target.isAlive()) return;
				target.hurtServer(level, level.damageSources().magic(), profile.level("echo"));
				sound(level, target.position(), SoundEvents.NOTE_BLOCK_BELL.value(), 0.8F);
			});
		}
		quirk(level, target.position(), profile);
	}

	private static void hit(ServerLevel level, LivingEntity target, LivingEntity attacker, String trait, int strength) {
		Vec3 at = target.position().add(0, target.getBbHeight() / 2, 0);
		Vec3 away = target.position().subtract(attacker.position()).multiply(1, 0, 1).normalize();
		switch (trait) {
			case "bouncy" -> {
				lift(target, 0.4 + strength * 0.25);
				sound(level, at, SoundEvents.SLIME_JUMP, 0.9F);
			}
			case "glowing" -> effect(target, MobEffects.GLOWING, 100 * strength, 0);
			case "electric" -> zap(level, at, strength, target, 1);
			case "floaty" -> effect(target, MobEffects.LEVITATION, 20 * strength, 1);
			case "slippery" -> fling(target, away.x * strength * 0.5, 0.1, away.z * strength * 0.5);
			case "see_through" -> monsters(level, at, 8 * strength, null).forEach(mob -> effect(mob, MobEffects.GLOWING, 100, 0));
			case "explosive" -> boom(level, at, strength);
			case "magnetic" -> fling(target, away.x * -0.4 * strength, 0.2, away.z * -0.4 * strength);
			case "disco" -> {
				effect(target, MobEffects.SLOWNESS, 60, 6);
				party(level, at, 8);
				for (int i = 0; i < 8; i++) {
					int step = i;
					Later.in(2 + i * 4, () -> {
						if (target.isAlive()) fling(target, 0, target.onGround() ? 0.25 : 0, 0);
						target.setYBodyRot(step * 90);
						target.setYHeadRot(step * 90);
					});
				}
			}
			case "firework" -> fireworks(level, at, strength);
			case "stormy" -> {
				fling(target, away.x * strength * 0.35, 0.3, away.z * strength * 0.35);
				burst(level, ParticleTypes.CLOUD, at, 10 * strength, 0.4, 0.1);
				sound(level, at, SoundEvents.BREEZE_JUMP, 0.8F);
			}
			case "frosty" -> {
				effect(target, MobEffects.SLOWNESS, 60 * strength, strength);
				burst(level, ParticleTypes.SNOWFLAKE, at, 15, 0.4, 0.05);
			}
			case "ghostly" -> Later.in(11, () -> {
				if (target.isAlive()) target.hurtServer(level, level.damageSources().magic(), strength);
				burst(level, ParticleTypes.SOUL, at, 4, 0.3, 0.03);
			});
			case "thumpy" -> stomp(level, at, strength);
			case "flippy" -> MoonPowers.flip(target, 20 + 10 * strength);
			case "phasing" -> MoonPowers.swap(level, target, attacker);
			case "slow_mo" -> {
				effect(target, MobEffects.SLOWNESS, 40 * strength, 5);
				effect(target, MobEffects.SLOW_FALLING, 40 * strength, 0);
				sound(level, at, SoundEvents.WARDEN_HEARTBEAT, 0.6F);
			}
			case "giant" -> {
				MoonPowers.size(target, 1 + strength * 0.4, 30);
				Later.in(30, () -> shove(level, target.position(), 2 + strength, 0.5, strength));
			}
			case "shrinky" -> {
				MoonPowers.size(target, 1 - strength * 0.25, 200);
				effect(target, MobEffects.WEAKNESS, 200, strength - 1);
			}
			case "clucky" -> {
				MoonPowers.cluck(level, target.position(), 10);
				MoonPowers.chickenOut(level, target);
			}
			default -> {
			}
		}
	}

	// Going out in style

	public static void finale(ServerLevel level, Vec3 at, LivingEntity who, Profile profile) {
		String trait = profile.traits().entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("tough");
		switch (trait) {
			case "bouncy" -> {
				lift(who, 1.8);
				effect(who, MobEffects.SLOW_FALLING, 200, 0);
				burst(level, ParticleTypes.ITEM_SLIME, at, 60, 0.6, 0.3);
				sound(level, at, SoundEvents.SLIME_JUMP, 0.5F);
			}
			case "glowing" -> burst(level, ParticleTypes.END_ROD, at, 120, 0.3, 0.3);
			case "electric" -> {
				burst(level, ParticleTypes.ELECTRIC_SPARK, at, 150, 1.5, 0.5);
				sound(level, at, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4F);
			}
			case "floaty", "ghostly" -> {
				SimpleParticleType puff = trait.equals("floaty") ? ParticleTypes.CLOUD : ParticleTypes.SOUL;
				for (int i = 0; i < 20; i++) {
					double up = i * 0.6;
					Later.in(1 + i * 2, () -> burst(level, puff, at.add(0, up, 0), 4, 0.2, 0.01));
				}
				sound(level, at, trait.equals("floaty") ? SoundEvents.BREEZE_JUMP : SoundEvents.VEX_AMBIENT, 0.8F);
			}
			case "slippery" -> burst(level, ParticleTypes.SPLASH, at, 120, 0.7, 0.2);
			case "heat_proof" -> {
				burst(level, ParticleTypes.CLOUD, at, 80, 0.5, 0.2);
				sound(level, at, SoundEvents.FIRE_EXTINGUISH, 0.6F);
			}
			case "see_through" -> {
				burst(level, ParticleTypes.END_ROD, at, 15, 0.4, 0.02);
				sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F);
			}
			case "explosive" -> {
				boom(level, at, 3);
				Later.in(6, () -> boom(level, at.add(0, 1, 0), 3));
			}
			case "echo" -> {
				for (int i = 0; i < 3; i++) {
					float pitch = 1.2F - i * 0.3F;
					Later.in(1 + i * 12, () -> sound(level, at, SoundEvents.NOTE_BLOCK_BELL.value(), pitch));
				}
			}
			case "magnetic" -> {
				pullItems(level, at, 16);
				Later.in(20, () -> {
					burst(level, ParticleTypes.POOF, at, 40, 0.3, 0.2);
					sound(level, at, SoundEvents.CHICKEN_EGG, 0.5F);
				});
			}
			case "speedy" -> effect(who, MobEffects.SPEED, 100, 6);
			case "disco" -> party(level, at, 24);
			case "firework" -> {
				for (int i = 0; i < 5; i++) {
					Vec3 sky = at.add((i % 3 - 1) * 3, 5 + i, (i % 2) * 3 - 1.5);
					Later.in(1 + i * 8, () -> fireworks(level, sky, 3));
				}
			}
			case "stormy" -> {
				burst(level, ParticleTypes.CLOUD, at.add(0, 3, 0), 60, 1.2, 0.01);
				burst(level, ParticleTypes.FALLING_WATER, at.add(0, 2.8, 0), 80, 1, 0);
				sound(level, at, SoundEvents.LIGHTNING_BOLT_THUNDER, 2.0F);
			}
			case "frosty" -> burst(level, ParticleTypes.SNOWFLAKE, at.add(0, 2, 0), 200, 2, 0.05);
			case "thumpy" -> stomp(level, at, 4);
			case "flippy" -> {
				MoonPowers.flip(who, 60);
				monsters(level, at, 10, who).forEach(mob -> MoonPowers.flip(mob, 60));
			}
			case "phasing" -> {
				burst(level, ParticleTypes.PORTAL, at.add(0, 1, 0), 200, 1, 0.6);
				sound(level, at, SoundEvents.CHORUS_FRUIT_TELEPORT, 0.6F);
			}
			case "slow_mo" -> {
				MoonPowers.slowDown(level, at, 16, who, 120, 3);
				for (int i = 0; i < 5; i++) Later.in(1 + i * 12, () -> sound(level, at, SoundEvents.WARDEN_HEARTBEAT, 0.6F));
			}
			case "giant" -> MoonPowers.size(who, 2.5, 100);
			case "shrinky" -> MoonPowers.size(who, 0.2, 100);
			case "clucky" -> {
				MoonPowers.cluck(level, at, 60);
				for (int i = 0; i < 3; i++) net.minecraft.world.entity.EntityTypes.CHICKEN.spawn(level, BlockPos.containing(at.add(0, 0.5, 0)), net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
			}
			default -> {
				burst(level, ParticleTypes.POOF, at, 40, 0.3, 0.05);
				sound(level, at, SoundEvents.ANVIL_LAND, 0.6F);
			}
		}
	}

	private static void boom(ServerLevel level, Vec3 at, int strength) {
		burst(level, ParticleTypes.EXPLOSION, at, strength, 0.4, 0);
		sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.5F - strength * 0.2F);
		shove(level, at, 2 + strength, 0.4 + strength * 0.2, strength);
	}

	static void stomp(ServerLevel level, Vec3 at, int strength) {
		burst(level, ParticleTypes.POOF, at, 20 * strength, 0.4 * strength, 0.05);
		sound(level, at, SoundEvents.MACE_SMASH_GROUND, 1.1F - strength * 0.1F);
		shove(level, at, 2 + strength, 0.3 * strength, strength);
	}

	private static void fireworks(ServerLevel level, Vec3 at, int strength) {
		burst(level, ParticleTypes.FIREWORK, at, 40 * strength, 0.1, 0.3);
		burst(level, ParticleTypes.TOTEM_OF_UNDYING, at, 30 * strength, 0.1, 0.5);
		sound(level, at, SoundEvents.FIREWORK_ROCKET_BLAST, 1);
	}

	private static void echo(ServerLevel level, Vec3 at, Profile profile, java.util.function.Consumer<String> again) {
		if (profile.level("echo") == 0) return;
		sound(level, at, SoundEvents.NOTE_BLOCK_BELL.value(), 1.2F);
		Later.in(12, () -> {
			sound(level, at, SoundEvents.NOTE_BLOCK_BELL.value(), 0.9F);
			profile.traits().keySet().stream().filter(t -> !t.equals("echo")).forEach(again);
		});
	}

	private static void quirk(ServerLevel level, Vec3 at, Profile profile) {
		if (profile.quirk().isEmpty() || level.getRandom().nextBoolean()) return;
		switch (profile.quirk()) {
			case "moos when used" -> level.playSound(null, at.x, at.y, at.z, net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getValue(
					net.minecraft.resources.Identifier.withDefaultNamespace("entity.cow.ambient")), SoundSource.PLAYERS, 1, 1);
			case "hiccups bubbles" -> burst(level, ParticleTypes.BUBBLE_POP, at.add(0, 1, 0), 15, 0.3, 0.05);
			case "smells like cake" -> burst(level, ParticleTypes.HEART, at.add(0, 1, 0), 3, 0.4, 0);
			case "leaves flower petals" -> burst(level, ParticleTypes.CHERRY_LEAVES, at.add(0, 1.5, 0), 15, 0.6, 0);
			case "squeaks" -> sound(level, at, SoundEvents.DOLPHIN_PLAY, 2);
			case "tiny confetti pop" -> burst(level, ParticleTypes.TOTEM_OF_UNDYING, at.add(0, 1, 0), 15, 0.1, 0.2);
			case "sneezes" -> sound(level, at, SoundEvents.PANDA_SNEEZE, 1);
			case "hums a tune" -> party(level, at, 3);
			default -> {
			}
		}
	}
}
