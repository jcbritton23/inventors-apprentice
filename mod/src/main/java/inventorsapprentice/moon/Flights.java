package inventorsapprentice.moon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import inventorsapprentice.InventorsApprentice;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Saved with the world: which pads go together, whose ship is where, and anyone caught mid-flight when the game closed. */
public class Flights extends SavedData {
	public record Link(BlockPos earth, BlockPos moon) {
		static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("earth").forGetter(Link::earth), BlockPos.CODEC.fieldOf("moon").forGetter(Link::moon)).apply(i, Link::new));
	}

	/** A player who left one world and has not reached the other yet, or the moon pad a player last landed on. */
	public record Spot(UUID player, boolean moon, BlockPos pos) {
		static final Codec<Spot> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("player").forGetter(Spot::player),
				Codec.BOOL.fieldOf("moon").forGetter(Spot::moon), BlockPos.CODEC.fieldOf("pos").forGetter(Spot::pos)).apply(i, Spot::new));
	}

	/** A pair of Moon Gates. Either end may still be missing. */
	private record Pair(Optional<BlockPos> earth, Optional<BlockPos> moon) {
		static final Codec<Pair> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.optionalFieldOf("earth").forGetter(Pair::earth),
				BlockPos.CODEC.optionalFieldOf("moon").forGetter(Pair::moon)).apply(i, Pair::new));

		Optional<BlockPos> end(boolean onMoon) {
			return onMoon ? moon : earth;
		}

		static Pair of(boolean onMoon, Optional<BlockPos> here, Optional<BlockPos> there) {
			return onMoon ? new Pair(there, here) : new Pair(here, there);
		}
	}

	private static final Codec<Flights> CODEC = RecordCodecBuilder.create(i -> i.group(
			Link.CODEC.listOf().optionalFieldOf("links", List.of()).forGetter(f -> f.links),
			Spot.CODEC.listOf().optionalFieldOf("flying", List.of()).forGetter(f -> f.flying),
			Spot.CODEC.listOf().optionalFieldOf("parked", List.of()).forGetter(f -> f.parked),
			Pair.CODEC.listOf().optionalFieldOf("gates", List.of()).forGetter(f -> f.gates)).apply(i, Flights::new));
	private static final SavedDataType<Flights> TYPE = new SavedDataType<>(InventorsApprentice.id("flights"), Flights::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
	private final List<Link> links;
	private final List<Spot> flying, parked;
	private final List<Pair> gates;

	public Flights() {
		this(List.of(), List.of(), List.of(), List.of());
	}

	private Flights(List<Link> links, List<Spot> flying, List<Spot> parked, List<Pair> gates) {
		this.gates = new ArrayList<>(gates);
		this.links = new ArrayList<>(links);
		this.flying = new ArrayList<>(flying);
		this.parked = new ArrayList<>(parked);
	}

	public static void register() {
	}

	public static Flights of(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** Where the Moon Gate at pos leads, or null. Pairs it with a waiting gate in the other world, and forgets gates that are gone. */
	public BlockPos gate(MinecraftServer server, boolean moon, BlockPos pos) {
		gates.replaceAll(g -> Pair.of(moon, g.end(moon), g.end(!moon).filter(p -> level(server, !moon).getBlockState(p).is(MoonContent.MOON_GATE))));
		gates.replaceAll(g -> Pair.of(moon, g.end(moon).filter(p -> p.equals(pos) || level(server, moon).getBlockState(p).is(MoonContent.MOON_GATE)), g.end(!moon)));
		gates.removeIf(g -> g.earth.isEmpty() && g.moon.isEmpty());
		setDirty();
		Optional<BlockPos> here = Optional.of(pos);
		Pair mine = gates.stream().filter(g -> g.end(moon).equals(here)).findFirst().orElse(null);
		if (mine != null && mine.end(!moon).isPresent()) return mine.end(!moon).get();
		Pair waiting = gates.stream().filter(g -> g.end(moon).isEmpty()).findFirst().orElse(null);
		if (waiting == null) {
			if (mine == null) gates.add(Pair.of(moon, here, Optional.empty()));
			return null;
		}
		gates.remove(mine);
		gates.set(gates.indexOf(waiting), Pair.of(moon, here, waiting.end(!moon)));
		return waiting.end(!moon).get();
	}

	/** The other end of a pad, or null. */
	public BlockPos other(boolean fromMoon, BlockPos pad) {
		return links.stream().filter(l -> (fromMoon ? l.moon : l.earth).equals(pad)).map(l -> fromMoon ? l.earth : l.moon).findFirst().orElse(null);
	}

	public void link(BlockPos earth, BlockPos moon) {
		links.removeIf(l -> l.earth.equals(earth) || l.moon.equals(moon));
		links.add(new Link(earth, moon));
		setDirty();
	}

	public Spot flying(UUID player) {
		return flying.stream().filter(s -> s.player.equals(player)).findFirst().orElse(null);
	}

	public void leave(UUID player, boolean toMoon, BlockPos seat) {
		flying.removeIf(s -> s.player.equals(player));
		flying.add(new Spot(player, toMoon, seat));
		setDirty();
	}

	public void arrive(UUID player) {
		flying.removeIf(s -> s.player.equals(player));
		setDirty();
	}

	public BlockPos parked(UUID player) {
		return parked.stream().filter(s -> s.player.equals(player)).map(Spot::pos).findFirst().orElse(null);
	}

	/** Remembers his ship on the moon. Null when it is home again. */
	public void park(UUID player, BlockPos moonPad) {
		parked.removeIf(s -> s.player.equals(player));
		if (moonPad != null) parked.add(new Spot(player, true, moonPad));
		setDirty();
	}

	public static ServerLevel level(MinecraftServer server, boolean moon) {
		return moon ? server.getLevel(MoonContent.MOON) : server.overworld();
	}
}
