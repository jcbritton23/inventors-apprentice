package inventorsapprentice.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How far this world has come: has anyone been to the moon, are the rocket plans found, and where the meteorite fell. */
public record Story(boolean moon, boolean plans, Optional<BlockPos> meteor) {
	public static final Story START = new Story(false, false, Optional.empty());
	static final Codec<Story> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.BOOL.optionalFieldOf("moon", false).forGetter(Story::moon),
			Codec.BOOL.optionalFieldOf("plans", false).forGetter(Story::plans), BlockPos.CODEC.optionalFieldOf("meteor").forGetter(Story::meteor)).apply(i, Story::new));
	static final StreamCodec<RegistryFriendlyByteBuf, Story> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Story::moon, ByteBufCodecs.BOOL, Story::plans,
			ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Story::meteor, Story::new);
}
