package inventorsapprentice.client;

import inventorsapprentice.InventorsApprentice;
import inventorsapprentice.content.InventionBlockEntity;
import inventorsapprentice.content.ModContent;
import com.mojang.blaze3d.platform.InputConstants;
import inventorsapprentice.journal.Entry;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.journal.Known;
import inventorsapprentice.moon.Launches;
import inventorsapprentice.content.InventionText;
import inventorsapprentice.content.InventionTool;
import inventorsapprentice.rules.Profile;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.world.level.block.state.BlockState;

public class InventorsApprenticeClient implements ClientModInitializer {
	/** The colors the world was last drawn with. Kept apart from Known, which the world's own thread also updates. */
	private static final Map<String, Integer> PAINTED = new HashMap<>();

	@Override
	@SuppressWarnings("unchecked")
	public void onInitializeClient() {
		MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN, ModContent.LAB_MENU, LabScreen::new);
		Registry.register(BuiltInClientRegistries.ITEM_TINT_SOURCE_TYPE, InventorsApprentice.id("invention"), InventionTint.MAP_CODEC);
		Registry.register(BuiltInClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE, InventorsApprentice.id("shape"), InventionShape.TYPE);
		Opening.register();
		KeyMapping journal = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.inventors_apprentice.journal", InputConstants.KEY_J,
				KeyMapping.Category.register(InventorsApprentice.id("main"))));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (journal.consumeClick()) if (client.player != null) client.gui.setScreen(Tips.first("help") ? new HelpScreen() : new JournalScreen());
			Tips.tick(client);
			// A falling meteorite turns night into day.
			if (client.level != null) for (var entity : client.level.entitiesForRendering()) if (entity instanceof net.minecraft.world.entity.Display.BlockDisplay && entity.isCurrentlyGlowing()) client.level.setSkyFlashTime(3);
		});
		ClientPlayNetworking.registerGlobalReceiver(Journal.News.TYPE, (news, context) -> {
			if (news.fresh()) {
				Known.clear();
				PAINTED.clear();
			}
			boolean repaint = false;
			for (Entry entry : news.entries()) {
				Integer before = PAINTED.put(entry.key(), entry.color());
				repaint |= !news.fresh() && (before == null ? -1 : before) != entry.color();
			}
			Known.put(news.entries());
			Known.story(news.story());
			if (repaint) context.client().levelExtractor.allChanged();
		});
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			Profile made = stack.get(ModContent.PROFILE);
			if (made != null && Minecraft.getInstance().player != null) {
				String form = stack.is(ModContent.INVENTION_BLOCK_ITEM) ? "block" : stack.is(ModContent.BOOTS) ? "boots" : stack.is(ModContent.SWORD) ? "sword" : stack.getItem() instanceof InventionTool ? "tool" : ModContent.GEAR.containsValue(stack.getItem()) ? "armor" : "";
				if (stack.is(ModContent.CLOAK)) lines.add(Component.translatable("moon.inventors_apprentice.cloak_use").withStyle(ChatFormatting.AQUA));
				if (stack.is(ModContent.MATERIAL)) lines.add(Component.translatable("lab.inventors_apprentice.make_hint").withStyle(ChatFormatting.DARK_GREEN));
				else if (!form.isEmpty()) InventionText.uses(made, form).forEach(use -> lines.add(use.withStyle(ChatFormatting.DARK_GREEN)));
			}
			Profile profile = ModContent.isInvention(stack) ? null : ModContent.ingredient(stack);
			if (profile == null || Minecraft.getInstance().player == null) return;
			MutableComponent text = Component.translatable("lab.inventors_apprentice.ingredient").withStyle(ChatFormatting.DARK_GREEN);
			if (Known.tried(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())) {
				profile.traits().keySet().forEach(t -> text.append(" ").append(InventionText.trait(t)).append(" " + profile.level(t)));
			} else text.append(" ???");
			lines.add(text);
		});
		BlockColorRegistry.register(List.of(new BlockTintSource() {
			@Override
			public int color(BlockState state) {
				return -1;
			}

			@Override
			public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
				return level.getBlockEntity(pos) instanceof InventionBlockEntity entity ? entity.tired() ? 0xFF8A8A8A : InventionTint.color(entity.profile()) : -1;
			}
		}), ModContent.INVENTION_BLOCK, ModContent.HULL, ModContent.ENGINE, ModContent.FUEL_TANK, ModContent.WINDOW, ModContent.SHELL);
		ClientPlayNetworking.registerGlobalReceiver(Launches.Status.TYPE, (status, context) -> context.client().gui.setScreen(new PadScreen(status)));
	}
}
