package inventorsapprentice.power;

import com.mojang.math.Transformation;
import inventorsapprentice.InventorsApprentice;
import inventorsapprentice.content.InventionTool;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.moon.Launches;
import inventorsapprentice.rules.Profile;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Brightness;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What each trait does to a pickaxe, axe, or shovel. Extra blocks are only ever ones the tool is meant for, never chests or inventions, and sneaking turns extras off. */
public final class Digging {
	private static final TagKey<Block> SHOWN = TagKey.create(Registries.BLOCK, InventorsApprentice.id("shows_through_walls"));
	private static final Map<UUID, Integer> LOOKED = new HashMap<>();
	private static boolean extra;

	private Digging() {
	}

	/** True while a power is digging, so those blocks cost nothing and do not set off more powers. */
	public static boolean extra() {
		return extra;
	}

	public static void register() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
			ItemStack tool = player.getMainHandItem();
			if (extra || !(player instanceof ServerPlayer digger) || !(tool.getItem() instanceof InventionTool) || !tool.has(ModContent.PROFILE)) return;
			Profile profile = tool.get(ModContent.PROFILE);
			BlockPos at = pos.immutable();
			boolean suits = tool.isCorrectToolForDrops(state);
			// A moment later, so what he dug is already lying there.
			Later.in(1, () -> {
				if (!digger.isRemoved()) dig(digger.level(), digger, at, state, suits, profile);
			});
		});
	}

	public static void dig(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState dug, boolean suits, Profile profile) {
		Set<BlockPos> more = new LinkedHashSet<>();
		Direction way = Direction.getApproximateNearest(player.getLookAngle());
		if (suits && !player.isShiftKeyDown()) {
			int wide = Math.max(profile.level("explosive") > 0 ? 1 : 0, profile.level("giant") > 0 ? profile.level("giant") > 2 ? 2 : 1 : 0);
			if (wide > 0) {
				for (BlockPos p : BlockPos.betweenClosed(pos.offset(-wide, -wide, -wide), pos.offset(wide, wide, wide))) {
					if (p.get(way.getAxis()) == pos.get(way.getAxis())) more.add(p.immutable());
				}
			}
			for (int i = 1; i <= profile.level("echo"); i++) more.add(pos.relative(way, i));
			if (profile.level("electric") > 0) vein(level, pos, dug.getBlock(), profile.level("electric") * 6, more);
		}
		more.remove(pos);
		digMore(level, player, more);
		Vec3 at = Vec3.atCenterOf(pos);
		profile.traits().keySet().forEach(trait -> after(level, player, pos, at, trait, profile.level(trait)));
	}

	/** Touching blocks of the same kind. */
	private static void vein(ServerLevel level, BlockPos from, Block kind, int most, Set<BlockPos> found) {
		Deque<BlockPos> next = new ArrayDeque<>(List.of(from));
		int count = 0;
		while (!next.isEmpty() && count < most) {
			BlockPos at = next.poll();
			for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
				if (count >= most || !level.getBlockState(p).is(kind) || !found.add(p.immutable())) continue;
				next.add(p.immutable());
				count++;
			}
		}
	}

	private static void digMore(ServerLevel level, ServerPlayer player, Set<BlockPos> blocks) {
		extra = true;
		try {
			for (BlockPos p : blocks) {
				BlockState state = level.getBlockState(p);
				float hard = state.getDestroySpeed(level, p);
				if (state.isAir() || hard < 0 || hard > 10 || level.getBlockEntity(p) != null || !player.getMainHandItem().isCorrectToolForDrops(state)) continue;
				if (player.gameMode.destroyBlock(p)) Powers.burst(level, ParticleTypes.POOF, Vec3.atCenterOf(p), 2, 0.2, 0.02);
			}
		} finally {
			extra = false;
		}
	}

	private static List<ItemEntity> dropped(ServerLevel level, Vec3 at) {
		return level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(3), e -> e.tickCount < 5);
	}

	private static void after(ServerLevel level, ServerPlayer player, BlockPos pos, Vec3 at, String trait, int strength) {
		switch (trait) {
			case "bouncy" -> {
				dropped(level, at).forEach(item -> Powers.fling(item, 0, 0.35, 0));
				Powers.sound(level, at, SoundEvents.SLIME_JUMP, 1.6F);
			}
			case "flippy" -> dropped(level, at).forEach(item -> Powers.fling(item, 0, 0.7, 0));
			case "magnetic" -> {
				// After any extra blocks have dropped their things too.
				for (int t = 2; t <= 30; t += 4) {
					Later.in(t, () -> {
						if (!player.isRemoved() && player.level() == level) Powers.pullItems(level, player.position().add(0, 0.5, 0), 6 + strength);
					});
				}
			}
			case "heat_proof" -> Later.in(1, () -> cook(level, at));
			case "glowing" -> Powers.effect(player, MobEffects.NIGHT_VISION, 300, 0);
			case "floaty" -> Powers.effect(player, MobEffects.SLOW_FALLING, 60, 0);
			case "see_through" -> showOres(level, player, pos, 4 + 2 * strength);
			case "explosive" -> {
				Powers.burst(level, ParticleTypes.EXPLOSION, at, strength, 0.5, 0);
				Powers.sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.6F);
			}
			case "disco" -> Powers.party(level, at.add(0, -1, 0), 1);
			case "firework" -> Powers.burst(level, ParticleTypes.FIREWORK, at, 12 * strength, 0.2, 0.12);
			case "stormy" -> Powers.shove(level, player.position(), 3 + strength, 0.5 + strength * 0.2, 0);
			case "thumpy" -> Powers.stomp(level, at, strength);
			case "frosty" -> freeze(level, pos, 1 + strength);
			case "ghostly" -> Powers.effect(player, MobEffects.INVISIBILITY, 60 * strength, 0);
			case "slow_mo" -> MoonPowers.slowDown(level, player.position(), 4 + 2 * strength, player, 60, strength);
			case "shrinky" -> MoonPowers.size(player, 1 - strength * 0.25, 100);
			case "clucky" -> {
				if (level.getRandom().nextInt(12) >= strength) return;
				Block.popResource(level, pos, new ItemStack(Items.EGG));
				MoonPowers.cluck(level, at, 4);
			}
			default -> {
			}
		}
	}

	private static void cook(ServerLevel level, Vec3 at) {
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(4), e -> e.tickCount < 8)) {
			SingleRecipeInput raw = new SingleRecipeInput(item.getItem());
			level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING, raw, level).ifPresent(recipe -> {
				ItemStack cooked = recipe.value().assemble(raw);
				if (cooked.isEmpty()) return;
				cooked.setCount(cooked.getCount() * item.getItem().getCount());
				if (cooked.getCount() > cooked.getMaxStackSize()) return;
				item.setItem(cooked);
				Powers.burst(level, ParticleTypes.FLAME, item.position(), 5, 0.15, 0.02);
			});
		}
	}

	/** Keeps lava and water from pouring into his tunnel. */
	private static void freeze(ServerLevel level, BlockPos pos, int reach) {
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-reach, -reach, -reach), pos.offset(reach, reach, reach))) {
			BlockState state = level.getBlockState(p);
			BlockState cold = state.is(Blocks.LAVA) ? (state.getFluidState().isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState() : state.is(Blocks.WATER) ? Blocks.ICE.defaultBlockState() : null;
			if (cold == null) continue;
			level.setBlockAndUpdate(p, cold);
			Powers.burst(level, ParticleTypes.SNOWFLAKE, Vec3.atCenterOf(p), 4, 0.3, 0.02);
		}
	}

	/** Ores nearby glow through the stone for a few seconds. */
	private static void showOres(ServerLevel level, ServerPlayer player, BlockPos pos, int reach) {
		int now = level.getServer().getTickCount();
		if (now - LOOKED.getOrDefault(player.getUUID(), -1000) < 60) return;
		LOOKED.put(player.getUUID(), now);
		int shown = 0;
		for (BlockPos p : BlockPos.withinManhattan(pos, reach)) {
			BlockState state = level.getBlockState(p);
			if (!state.is(SHOWN)) continue;
			Display.BlockDisplay glow = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
			glow.setBlockState(state);
			glow.setTransformation(new Transformation(new Vector3f(-0.4F), null, new Vector3f(0.8F), null));
			glow.setBrightnessOverride(Brightness.FULL_BRIGHT);
			glow.setGlowingTag(true);
			glow.setPos(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
			Launches.keepTemporary(glow);
			level.addFreshEntity(glow);
			Later.in(70, () -> Launches.dropTemporary(glow));
			if (++shown >= 24) return;
		}
	}
}
