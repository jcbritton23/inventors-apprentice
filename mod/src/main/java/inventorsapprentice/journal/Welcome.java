package inventorsapprentice.journal;

import inventorsapprentice.content.ModContent;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/** Everyone starts each world with a Lab and enough for a few mixes. Two gunpowder and one torch make a secret, so the first mix is a good one. */
public final class Welcome {
	private Welcome() {
	}

	public static List<ItemStack> kit() {
		return List.of(new ItemStack(ModContent.LAB_ITEM), new ItemStack(Items.CRAFTING_TABLE), new ItemStack(Items.GUNPOWDER, 2), new ItemStack(Items.TORCH),
				new ItemStack(Items.REDSTONE, 2), new ItemStack(Items.WOOL.asList().getFirst()), new ItemStack(Items.FEATHER), new ItemStack(Items.COBBLESTONE));
	}

	/** Gives the kit the first time this player joins this world. */
	public static boolean greet(ServerPlayer player, Journal journal) {
		if (!journal.welcome(player.getStringUUID())) return false;
		for (ItemStack stack : kit()) if (!player.getInventory().add(stack)) Block.popResource(player.level(), player.blockPosition(), stack);
		return true;
	}

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> greet(handler.player, Journal.of(server)));
	}
}
