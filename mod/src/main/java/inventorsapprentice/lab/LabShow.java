package inventorsapprentice.lab;

import inventorsapprentice.power.Later;
import inventorsapprentice.rules.Mixer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The show above the Lab: ingredients spin, close in, and flash. Secret reactions get more. */
public final class LabShow {
	public static final int TICKS = 24;

	private LabShow() {
	}

	static void play(ServerLevel level, BlockPos pos, ItemStack a, ItemStack b, Mixer.Result result) {
		double x = pos.getX() + 0.5, y = pos.getY() + 1.4, z = pos.getZ() + 0.5;
		Item[] items = {a.getItem(), b.getItem()};
		boolean secret = !result.reaction().isEmpty();
		for (int t = 1; t < TICKS; t++) {
			int tick = t;
			Later.in(t, () -> {
				double turn = tick * 0.55, wide = 0.8 * (1 - (double) tick / TICKS);
				for (int i = 0; i < 2; i++) {
					double angle = turn + i * Math.PI;
					level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, items[i]), x + Math.cos(angle) * wide, y, z + Math.sin(angle) * wide, 2, 0.02, 0.02, 0.02, 0);
				}
				if (tick % 4 == 0) level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.8F, 0.6F + tick * 0.05F);
			});
		}
		Later.in(TICKS, () -> {
			if (result.meltdown()) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 40, 0.3, 0.3, 0.3, 0.05);
				level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.7F, 1.4F);
				return;
			}
			level.sendParticles(ParticleTypes.END_ROD, x, y, z, secret ? 60 : 15, 0.1, 0.1, 0.1, secret ? 0.25 : 0.1);
			if (secret) level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, x, y, z, 80, 0.1, 0.1, 0.1, 0.5);
			level.playSound(null, pos, secret ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1, secret ? 1.6F : 1);
		});
	}
}
