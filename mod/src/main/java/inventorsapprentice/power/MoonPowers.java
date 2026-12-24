package inventorsapprentice.power;

import inventorsapprentice.InventorsApprentice;
import inventorsapprentice.content.InventionBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The six powers that come from the moon. */
public final class MoonPowers {
	private static final AttributeModifier FLIPPED = new AttributeModifier(InventorsApprentice.id("flipped"), -1.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

	private static final class Size {
		double scale;
		int until;
	}

	private static final Map<LivingEntity, Integer> FLIPS = new WeakHashMap<>();
	private static final Map<LivingEntity, Size> SIZES = new WeakHashMap<>();
	/** The Phasing block each player last popped out of, so standing still does not send him straight back. */
	private static final Map<UUID, BlockPos> ARRIVED = new HashMap<>();
	private static int now;

	private MoonPowers() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			now++;
			for (Iterator<Map.Entry<LivingEntity, Integer>> all = FLIPS.entrySet().iterator(); all.hasNext();) {
				Map.Entry<LivingEntity, Integer> flip = all.next();
				if (now < flip.getValue() && !flip.getKey().isRemoved()) continue;
				unmodify(flip.getKey(), Attributes.GRAVITY, FLIPPED);
				if (flip.getKey() instanceof ServerPlayer player) Boots.softLanding(player);
				all.remove();
			}
			if (now % 4 == 0) SIZES.entrySet().removeIf(e -> e.getKey().isRemoved() || resize(e.getKey(), e.getValue()));
			ARRIVED.entrySet().removeIf(e -> {
				ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
				return player == null || player.distanceToSqr(Vec3.atCenterOf(e.getValue())) > 4;
			});
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			FLIPS.clear();
			SIZES.clear();
			ARRIVED.clear();
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(SIZES.containsKey(entity) && source.is(DamageTypes.IN_WALL)));
	}

	private static void unmodify(LivingEntity who, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, AttributeModifier modifier) {
		AttributeInstance value = who.getAttribute(what);
		if (value != null) value.removeModifier(modifier.id());
	}

	// Flippy

	/** He falls up for a moment, then lands softly. Monsters do not land softly. */
	static void flip(LivingEntity who, int ticks) {
		AttributeInstance gravity = who.getAttribute(Attributes.GRAVITY);
		if (gravity == null) return;
		gravity.addOrUpdateTransientModifier(FLIPPED);
		FLIPS.merge(who, now + ticks, Math::max);
		Powers.fling(who, 0, 0.25, 0);
		if (who instanceof ServerPlayer player) Boots.softLanding(player);
		if (who.level() instanceof ServerLevel level) {
			Powers.burst(level, ParticleTypes.REVERSE_PORTAL, who.position(), 25, 0.4, 0.1);
			Powers.sound(level, who.position(), SoundEvents.BEACON_DEACTIVATE, 1.9F);
		}
	}

	// Giant and Shrinky

	/** Changes size for a while. He only grows when there is room, so he never ends up inside a wall. */
	public static void size(LivingEntity who, double scale, int ticks) {
		Size size = SIZES.computeIfAbsent(who, w -> new Size());
		size.scale = scale;
		size.until = now + ticks;
		resize(who, size);
	}

	/** True when he is back to normal and can be forgotten. */
	private static boolean resize(LivingEntity who, Size size) {
		AttributeInstance scale = who.getAttribute(Attributes.SCALE);
		if (scale == null) return true;
		double wanted = now < size.until ? size.scale : 1, current = who.getScale();
		if (Math.abs(wanted - current) > 0.01) {
			if (wanted > current) {
				var body = who.getDimensions(who.getPose());
				double wide = body.width() / current * wanted / 2 - 0.01, tall = body.height() / current * wanted;
				Vec3 at = who.position();
				if (!who.level().noCollision(who, new AABB(at.x - wide, at.y + 0.02, at.z - wide, at.x + wide, at.y + tall, at.z + wide))) return false;
			}
			if (wanted == 1) scale.removeModifier(InventorsApprentice.id("size"));
			else scale.addOrUpdateTransientModifier(new AttributeModifier(InventorsApprentice.id("size"), wanted - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
			if (who.level() instanceof ServerLevel level) {
				Powers.burst(level, ParticleTypes.POOF, who.position().add(0, 0.5, 0), 12, 0.4, 0.03);
				Powers.sound(level, who.position(), SoundEvents.CHICKEN_EGG, wanted > current ? 0.5F : 1.8F);
			}
		}
		return now >= size.until;
	}

	// Phasing

	/** Sneak and jump at a wall to pop out the other side. */
	static void throughWall(ServerLevel level, ServerPlayer player, int strength) {
		Direction way = player.getDirection();
		boolean wall = false;
		for (double far = 0.5; far <= 3 + strength * 3; far += 0.5) {
			AABB body = player.getBoundingBox().move(way.getStepX() * far, 0.05, way.getStepZ() * far);
			boolean free = level.noCollision(player, body);
			if (free && !wall && far > 1.5) return;
			if (!free) {
				wall = true;
				for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(body.getMinPosition()), BlockPos.containing(body.getMaxPosition()))) {
					if (level.getBlockState(pos).getDestroySpeed(level, pos) < 0) return;
				}
			} else if (wall) {
				Vec3 to = player.position().add(way.getStepX() * far, 0.05, way.getStepZ() * far);
				pop(level, player.position());
				player.teleportTo(to.x, to.y, to.z);
				pop(level, to);
				return;
			}
		}
	}

	private static void pop(ServerLevel level, Vec3 at) {
		Powers.burst(level, ParticleTypes.PORTAL, at.add(0, 1, 0), 30, 0.3, 0.3);
		Powers.sound(level, at, SoundEvents.PLAYER_TELEPORT, 1.4F);
	}

	/** Phasing blocks near each other are connected: step on one, pop out of the next. */
	static void nextBlock(ServerLevel level, BlockPos from, LivingEntity who, int strength) {
		if (!(who instanceof ServerPlayer player) || from.equals(ARRIVED.get(player.getUUID()))) return;
		double reach = 8 + strength * 8;
		List<BlockPos> others = new ArrayList<>();
		int chunks = (int) reach / 16 + 1;
		for (int x = -chunks; x <= chunks; x++) {
			for (int z = -chunks; z <= chunks; z++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow((from.getX() >> 4) + x, (from.getZ() >> 4) + z);
				if (chunk == null) continue;
				for (BlockEntity entity : chunk.getBlockEntities().values()) {
					BlockPos pos = entity.getBlockPos();
					if (entity instanceof InventionBlockEntity block && !block.tired() && block.profile().level("phasing") > 0 && !pos.equals(from) && pos.closerThan(from, reach)
							&& level.noCollision(player.getDimensions(player.getPose()).makeBoundingBox(Vec3.atBottomCenterOf(pos.above()).add(0, 0.01, 0)))) others.add(pos);
				}
			}
		}
		if (others.isEmpty()) return;
		others.sort(Comparator.comparingLong(BlockPos::asLong));
		BlockPos next = others.stream().filter(p -> p.asLong() > from.asLong()).findFirst().orElse(others.getFirst());
		ARRIVED.put(player.getUUID(), next);
		pop(level, player.position());
		Vec3 to = Vec3.atBottomCenterOf(next.above());
		player.teleportTo(to.x, to.y, to.z);
		pop(level, to);
	}

	static void swap(ServerLevel level, LivingEntity target, LivingEntity attacker) {
		Vec3 a = attacker.position(), b = target.position();
		if (!level.noCollision(attacker, attacker.getBoundingBox().move(b.subtract(a)).deflate(0.01)) || !level.noCollision(target, target.getBoundingBox().move(a.subtract(b)).deflate(0.01))) return;
		attacker.teleportTo(b.x, b.y, b.z);
		target.teleportTo(a.x, a.y, a.z);
		pop(level, a);
		pop(level, b);
	}

	// Slow-Mo

	static void slowDown(ServerLevel level, Vec3 at, double range, Entity me, int ticks, int strength) {
		for (LivingEntity mob : Powers.monsters(level, at, range, me)) {
			Powers.effect(mob, MobEffects.SLOWNESS, ticks, 1 + strength);
			Powers.effect(mob, MobEffects.SLOW_FALLING, ticks, 0);
		}
		for (Projectile shot : level.getEntitiesOfClass(Projectile.class, new AABB(at, at).inflate(range), p -> p.getOwner() != me)) {
			shot.setDeltaMovement(shot.getDeltaMovement().scale(0.5));
			shot.needsSync = true;
		}
	}

	// Clucky

	static void cluck(ServerLevel level, Vec3 at, int feathers) {
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.FEATHER), at.x, at.y + 0.5, at.z, feathers, 0.4, 0.3, 0.4, 0.05);
		level.playSound(null, at.x, at.y, at.z, net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("entity.chicken.ambient")),
				net.minecraft.sounds.SoundSource.PLAYERS, 1, 0.9F + level.getRandom().nextFloat() * 0.4F);
	}

	/** A small monster under half health gives up and becomes a chicken. */
	static void chickenOut(ServerLevel level, LivingEntity target) {
		Later.in(1, () -> {
			if (!target.isAlive() || !(target instanceof Enemy) || target.getMaxHealth() > 40 || target.getHealth() > target.getMaxHealth() / 2) return;
			cluck(level, target.position(), 30);
			EntityTypes.CHICKEN.spawn(level, target.blockPosition(), EntitySpawnReason.CONVERSION);
			target.discard();
		});
	}
}
