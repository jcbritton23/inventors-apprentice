package inventorsapprentice.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import inventorsapprentice.rules.Profile;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** One invention. An empty name means he has not named it, and a color of -1 means he has not picked one. */
public record Entry(String key, String name, int color, String inventor, List<String> recipes) {
	public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("key").forGetter(Entry::key),
			Codec.STRING.optionalFieldOf("name", "").forGetter(Entry::name),
			Codec.INT.optionalFieldOf("color", -1).forGetter(Entry::color),
			Codec.STRING.optionalFieldOf("inventor", "").forGetter(Entry::inventor),
			Codec.STRING.listOf().optionalFieldOf("recipes", List.of()).forGetter(Entry::recipes)).apply(i, Entry::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, Entry::key, ByteBufCodecs.STRING_UTF8, Entry::name, ByteBufCodecs.INT, Entry::color,
			ByteBufCodecs.STRING_UTF8, Entry::inventor, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Entry::recipes, Entry::new);

	public Profile profile() {
		return Profile.parse(key);
	}
}
