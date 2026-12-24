package inventorsapprentice.moon;

import inventorsapprentice.content.ModContent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;

/** Whatever is built on top of a launch pad: which blocks belong to it, and how it moves to another pad. */
public record Ship(BlockPos pad, Set<BlockPos> blocks, BlockPos seat, List<String> missing, String problem) {
	public static final int REACH = 4, TALL = 12;
	private static final int PLACE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE;
	private static final int ERASE = PLACE | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

	public boolean ready() {
		return problem.isEmpty() && missing.isEmpty();
	}

	private static boolean empty(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.isAir() || state.canBeReplaced();
	}

	private static boolean inside(BlockPos pad, BlockPos pos) {
		return Math.abs(pos.getX() - pad.getX()) <= REACH && Math.abs(pos.getZ() - pad.getZ()) <= REACH && pos.getY() > pad.getY() && pos.getY() <= pad.getY() + TALL;
	}

	/** Follows touching blocks, corners included, starting from the middle of the pad. */
	public static Ship scan(ServerLevel level, BlockPos pad) {
		Set<BlockPos> found = new LinkedHashSet<>();
		Deque<BlockPos> next = new ArrayDeque<>();
		BlockPos.betweenClosed(pad.offset(-1, 1, -1), pad.offset(1, 1, 1)).forEach(p -> {
			if (!empty(level, p) && found.add(p.immutable())) next.add(p.immutable());
		});
		while (!next.isEmpty()) {
			BlockPos at = next.poll();
			for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
				if (inside(pad, p) && !empty(level, p) && found.add(p.immutable())) next.add(p.immutable());
			}
		}
		String problem = found.isEmpty() ? "no_ship" : "";
		BlockPos seat = null;
		List<String> missing = new ArrayList<>(MoonContent.parts().keySet());
		missing.add("seat");
		for (BlockPos p : found) {
			BlockState state = level.getBlockState(p);
			if (state.getDestroySpeed(level, p) < 0) problem = "stuck";
			for (Direction side : Direction.values()) {
				BlockPos beside = p.relative(side);
				if (side != Direction.DOWN && !inside(pad, beside) && !empty(level, beside)) problem = "touching";
			}
			if (state.is(MoonContent.SEAT)) {
				if (seat == null) seat = p;
				missing.remove("seat");
			}
			for (Map.Entry<String, net.minecraft.world.item.Item> part : MoonContent.parts().entrySet()) {
				if (state.is(Block.byItem(part.getValue()))) missing.remove(part.getKey());
			}
		}
		return new Ship(pad, found, seat, List.copyOf(missing), problem);
	}

	public AABB box() {
		return new AABB(pad.getX() - REACH, pad.getY() + 1, pad.getZ() - REACH, pad.getX() + REACH + 1, pad.getY() + TALL + 1, pad.getZ() + REACH + 1);
	}

	public boolean fits(ServerLevel level, BlockPos newPad) {
		BlockPos by = newPad.subtract(pad);
		return blocks.stream().allMatch(p -> empty(level, p.offset(by)));
	}

	/** Copies the ship, checks the copy, and only then removes the original. If anything is off, the original stays. */
	public boolean move(ServerLevel from, ServerLevel to, BlockPos newPad) {
		if (!fits(to, newPad)) {
			org.slf4j.LoggerFactory.getLogger("ship").warn("[ship] does not fit at {}", newPad);
			return false;
		}
		BlockPos by = newPad.subtract(pad);
		List<BlockPos> order = new ArrayList<>(blocks);
		order.sort(Comparator.comparing((BlockPos p) -> !from.getBlockState(p).isCollisionShapeFullBlock(from, p)).thenComparing(BlockPos::getY));
		boolean good = true;
		for (BlockPos p : order) {
			BlockState state = from.getBlockState(p);
			BlockEntity old = from.getBlockEntity(p);
			to.setBlock(p.offset(by), state, PLACE);
			if (old != null) {
				CompoundTag saved = old.saveWithFullMetadata(from.registryAccess());
				BlockEntity copy = to.getBlockEntity(p.offset(by));
				if (copy == null) {
					good = false;
					org.slf4j.LoggerFactory.getLogger("ship").warn("[ship] nothing inside {} at {}", state, p.offset(by));
				}
				else {
					copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, to.registryAccess(), saved));
					copy.setChanged();
				}
			}
		}
		for (BlockPos p : order) {
			if (to.getBlockState(p.offset(by)) == from.getBlockState(p)) continue;
			good = false;
			org.slf4j.LoggerFactory.getLogger("ship").warn("[ship] {} became {} at {}", from.getBlockState(p), to.getBlockState(p.offset(by)), p.offset(by));
		}
		ServerLevel wipe = good ? from : to;
		for (BlockPos p : order.reversed()) {
			BlockPos at = good ? p : p.offset(by);
			wipe.removeBlockEntity(at);
			wipe.setBlock(at, Blocks.AIR.defaultBlockState(), ERASE);
		}
		return good;
	}

	/** A pad for this ship near a place: the wanted pad if it still works, otherwise a new one on flat, clear, dry ground. Never digs. */
	public BlockPos landing(ServerLevel to, BlockPos wanted, BlockPos near) {
		if (wanted != null && to.getBlockState(wanted).is(MoonContent.LAUNCH_PAD) && fits(to, wanted)) return wanted;
		BlockPos fallback = null;
		for (int bumps : new int[] {2, 5, 1000}) {
			for (int ring = 0; ring <= 6; ring++) {
				for (int dx = -ring; dx <= ring; dx++) {
					for (int dz = -ring; dz <= ring; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
						int x = near.getX() + dx * 12, z = near.getZ() + dz * 12, low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
						boolean dry = true;
						for (int i = -REACH; i <= REACH; i++) {
							for (int j = -REACH; j <= REACH; j++) {
								to.getChunk(x + i >> 4, z + j >> 4);
								int y = to.getHeight(Heightmap.Types.MOTION_BLOCKING, x + i, z + j);
								low = Math.min(low, y);
								high = Math.max(high, y);
								dry &= to.getFluidState(new BlockPos(x + i, y - 1, z + j)).isEmpty();
							}
						}
						BlockPos pad = new BlockPos(x, high, z);
						if (high + TALL + 1 >= to.getMaxY()) continue;
						if (fallback == null) fallback = pad;
						if (dry && high - low <= bumps && fits(to, pad)) return pad;
					}
				}
			}
			if (bumps == 5 && fallback != null && fits(to, fallback)) return fallback;
		}
		return fallback;
	}
}
