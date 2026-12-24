package inventorsapprentice.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import inventorsapprentice.InventorsApprentice;
import inventorsapprentice.rules.Profile;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Every invention in this world, saved with the world and shared by everyone in it. */
public class Journal extends SavedData {
	public static final int LONGEST_NAME = 24, MOST_RECIPES = 5;
	public static final Codec<Journal> CODEC = Codec.withAlternative(RecordCodecBuilder.create(i -> i.group(
			Entry.CODEC.listOf().fieldOf("entries").forGetter(journal -> List.copyOf(journal.entries.values())),
			Story.CODEC.optionalFieldOf("story", Story.START).forGetter(Journal::story),
			Codec.STRING.listOf().optionalFieldOf("welcomed", List.of()).forGetter(journal -> List.copyOf(journal.welcomed))).apply(i, Journal::new)),
			// Worlds from the first test version saved only the list.
			Entry.CODEC.listOf().xmap(list -> new Journal(list, Story.START, List.of()), journal -> List.copyOf(journal.entries.values())));
	private static final SavedDataType<Journal> TYPE = new SavedDataType<>(InventorsApprentice.id("journal"), Journal::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	/** Entries the client should add or replace. */
	public record News(boolean fresh, List<Entry> entries, Story story) implements CustomPacketPayload {
		public static final Type<News> TYPE = new Type<>(InventorsApprentice.id("journal"));
		static final StreamCodec<RegistryFriendlyByteBuf, News> CODEC = StreamCodec.composite(
				ByteBufCodecs.BOOL, News::fresh, Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), News::entries, Story.STREAM_CODEC, News::story, News::new);

		@Override
		public Type<News> type() {
			return TYPE;
		}
	}

	/** He typed a name or picked a color. */
	public record Rename(String key, String name, int color) implements CustomPacketPayload {
		public static final Type<Rename> TYPE = new Type<>(InventorsApprentice.id("rename"));
		static final StreamCodec<RegistryFriendlyByteBuf, Rename> CODEC = StreamCodec.composite(
				ByteBufCodecs.stringUtf8(256), Rename::key, ByteBufCodecs.stringUtf8(64), Rename::name, ByteBufCodecs.INT, Rename::color, Rename::new);

		@Override
		public Type<Rename> type() {
			return TYPE;
		}
	}

	private final Map<String, Entry> entries = new LinkedHashMap<>();
	private final Set<String> welcomed = new TreeSet<>();
	private Story story = Story.START;

	public Journal() {
	}

	private Journal(List<Entry> saved, Story story, List<String> welcomed) {
		this.story = story;
		this.welcomed.addAll(welcomed);
		saved.forEach(entry -> entries.put(entry.key(), entry));
	}

	public static Journal of(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public Collection<Entry> entries() {
		return entries.values();
	}

	/** True only the first time for each player in this world. */
	boolean welcome(String player) {
		if (!welcomed.add(player)) return false;
		setDirty();
		return true;
	}

	public Story story() {
		return story;
	}

	private void story(MinecraftServer server, Story now) {
		if (now.equals(story)) return;
		story = now;
		setDirty();
		Known.story(now);
		tell(server, List.of());
	}

	public void visitMoon(MinecraftServer server) {
		story(server, new Story(true, story.plans(), story.meteor()));
	}

	public void findPlans(MinecraftServer server) {
		story(server, new Story(story.moon(), true, story.meteor()));
	}

	public void meteorFell(MinecraftServer server, BlockPos pos) {
		story(server, new Story(story.moon(), story.plans(), Optional.of(pos)));
	}

	public Entry get(Profile profile) {
		return entries.get(profile.key());
	}

	/** Notes a mix. True if nobody in this world had made this material before. */
	public boolean record(MinecraftServer server, Profile profile, String inventor, String recipe) {
		Entry old = get(profile);
		if (old == null) {
			put(server, new Entry(profile.key(), "", -1, inventor, List.of(recipe)));
			return true;
		}
		if (!old.recipes().contains(recipe) && old.recipes().size() < MOST_RECIPES) {
			List<String> recipes = new ArrayList<>(old.recipes());
			recipes.add(recipe);
			put(server, new Entry(old.key(), old.name(), old.color(), old.inventor(), List.copyOf(recipes)));
		}
		return false;
	}

	/** False if the name is already used by a different invention. */
	public boolean rename(MinecraftServer server, String key, String wanted, int color) {
		Entry old = entries.get(key);
		if (old == null) return true;
		String name = wanted.replaceAll("[\\p{Cntrl}§]", "").strip();
		if (name.length() > LONGEST_NAME) name = name.substring(0, LONGEST_NAME).strip();
		String clean = name;
		boolean taken = !clean.isEmpty() && entries.values().stream().anyMatch(e -> !e.key().equals(key) && e.name().equalsIgnoreCase(clean));
		Entry changed = new Entry(key, taken ? old.name() : clean, color < 0 ? -1 : color & 0xFFFFFF, old.inventor(), old.recipes());
		if (!changed.equals(old)) put(server, changed);
		return !taken;
	}

	private void put(MinecraftServer server, Entry entry) {
		entries.put(entry.key(), entry);
		setDirty();
		Known.put(List.of(entry));
		tell(server, List.of(entry));
	}

	private void tell(MinecraftServer server, List<Entry> changed) {
		News news = new News(false, changed, story);
		server.getPlayerList().getPlayers().forEach(player -> {
			if (ServerPlayNetworking.canSend(player, News.TYPE)) ServerPlayNetworking.send(player, news);
		});
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().registerLarge(News.TYPE, News.CODEC, 8 * 1024 * 1024);
		PayloadTypeRegistry.serverboundPlay().register(Rename.TYPE, Rename.CODEC);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			Known.clear();
			Known.put(of(server).entries());
			Known.story(of(server).story());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Known.clear());
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (ServerPlayNetworking.canSend(handler.player, News.TYPE)) ServerPlayNetworking.send(handler.player, new News(true, List.copyOf(of(server).entries()), of(server).story()));
		});
		ServerPlayNetworking.registerGlobalReceiver(Rename.TYPE, (rename, context) -> {
			if (!of(context.server()).rename(context.server(), rename.key(), rename.name(), rename.color())) {
				context.player().sendOverlayMessage(Component.translatable("lab.inventors_apprentice.taken"));
			}
		});
	}
}
