package inventorsapprentice.content;

import net.minecraft.world.item.component.Tool;
import net.minecraft.tags.BlockTags;
import java.util.Optional;
import java.util.List;
import java.util.ArrayList;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import inventorsapprentice.InventorsApprentice;
import inventorsapprentice.lab.LabBlock;
import inventorsapprentice.lab.LabMenu;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.moon.RocketPartBlock;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import inventorsapprentice.journal.Known;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Every item and block the mod adds. */
public final class ModContent {
	private static final Codec<Profile> PROFILE_CODEC = Codec.STRING.comapFlatMap(text -> {
		try {
			return DataResult.success(Profile.parse(text));
		} catch (RuntimeException e) {
			return DataResult.error(() -> "Not a material: " + text);
		}
	}, Profile::key);

	public static final DataComponentType<Profile> PROFILE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, InventorsApprentice.id("profile"),
			DataComponentType.<Profile>builder().persistent(PROFILE_CODEC).networkSynchronized(ByteBufCodecs.STRING_UTF8.map(Profile::parse, Profile::key)).build());

	public static final Block LAB = block("lab", p -> new LabBlock(p, false), BlockBehaviour.Properties.of().strength(2.5F));
	public static final Block INVENTION_BLOCK = block("invention_block", InventionBlock::new,
			BlockBehaviour.Properties.of().strength(1.5F, 6.0F).noOcclusion().dynamicShape().lightLevel(state -> state.getValue(InventionBlock.LIGHT)));
	public static final Block FIZZSTONE = block("fizzstone", p -> new SparkleBlock(p, ParticleTypes.ELECTRIC_SPARK, SoundEvents.FIRE_AMBIENT, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.6F), BlockBehaviour.Properties.of().strength(1.5F, 6.0F).lightLevel(state -> 4));
	public static final Block CLOUDWOOL = block("cloudwool", p -> new SparkleBlock(p, ParticleTypes.CLOUD, SoundEvents.BREEZE_JUMP, SoundEvents.BREEZE_JUMP, 1.7F), BlockBehaviour.Properties.of().strength(0.5F));
	public static final Block CHIMESTONE = block("chimestone", p -> new SparkleBlock(p, ParticleTypes.NOTE, SoundEvents.AMETHYST_BLOCK_CHIME, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F), BlockBehaviour.Properties.of().strength(1.5F, 6.0F).lightLevel(state -> 3));
	public static final Block EMBERGLASS = block("emberglass", p -> new SparkleBlock(p, ParticleTypes.FLAME, SoundEvents.FIRE_AMBIENT, SoundEvents.FIRE_EXTINGUISH, 1.2F), BlockBehaviour.Properties.of().strength(0.6F).noOcclusion().lightLevel(state -> 7));

	public static final Block HULL = part("rocket_hull");
	public static final Block ENGINE = part("rocket_engine");
	public static final Block FUEL_TANK = part("rocket_fuel_tank");
	public static final Block WINDOW = part("rocket_window");
	public static final Block SHELL = part("rocket_shell");
	public static final Item HULL_ITEM = partItem("rocket_hull", HULL, "Hull");
	public static final Item ENGINE_ITEM = partItem("rocket_engine", ENGINE, "Engine");
	public static final Item FUEL_TANK_ITEM = partItem("rocket_fuel_tank", FUEL_TANK, "Fuel Tank");
	public static final Item WINDOW_ITEM = partItem("rocket_window", WINDOW, "Window");
	public static final Item SHELL_ITEM = partItem("rocket_shell", SHELL, "Shell");

	public static final Item LAB_ITEM = blockItem("lab", LAB);
	public static final Item FIZZSTONE_ITEM = blockItem("fizzstone", FIZZSTONE);
	public static final Item CLOUDWOOL_ITEM = blockItem("cloudwool", CLOUDWOOL);
	public static final Item CHIMESTONE_ITEM = blockItem("chimestone", CHIMESTONE);
	public static final Item EMBERGLASS_ITEM = blockItem("emberglass", EMBERGLASS);

	public static final Item MATERIAL = item("material", p -> new InventionItem(p, "Material"), new Item.Properties());
	public static final Item INVENTION_BLOCK_ITEM = item("invention_block", p -> new InventionBlockItem(INVENTION_BLOCK, p, "Block"), new Item.Properties());
	public static final Item BOOTS = item("invention_boots", p -> new InventionItem(p, "Boots"), new Item.Properties().durability(100)
			.component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.FEET)
					.setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, InventorsApprentice.id("invention"))).build()));
	public static final Item SWORD = item("invention_sword", InventionSword::new, new Item.Properties().sword(ToolMaterial.STONE, 3.0F, -2.4F));

	public static final Item PICKAXE = item("invention_pickaxe", p -> new InventionTool(p, "Pickaxe"), new Item.Properties().pickaxe(ToolMaterial.IRON, 1.0F, -2.8F));
	public static final Item AXE = item("invention_axe", p -> new InventionTool(p, "Axe"), new Item.Properties().axe(ToolMaterial.IRON, 6.0F, -3.1F));
	public static final Item SHOVEL = item("invention_shovel", p -> new InventionTool(p, "Shovel"), new Item.Properties().shovel(ToolMaterial.IRON, 1.5F, -3.0F));
	public static final Item HELMET = armor("invention_helmet", "Helmet", EquipmentSlot.HEAD);
	public static final Item CHESTPLATE = armor("invention_chestplate", "Chestplate", EquipmentSlot.CHEST);
	public static final Item LEGGINGS = armor("invention_leggings", "Leggings", EquipmentSlot.LEGS);
	/** Moon gravity to wear. A chestplate shape with a Flipstone in the gap. */
	public static final Item CLOAK = item("moon_cloak", p -> new InventionItem(p, "Moon Cloak"), new Item.Properties().durability(100).component(DataComponents.EQUIPPABLE,
			Equippable.builder(EquipmentSlot.CHEST).setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, InventorsApprentice.id("moon_cloak"))).setDamageOnHurt(false).build()));
	/** Everything with the iron shapes, and the cloak, by recipe name. */
	public static final Map<String, Item> GEAR = Map.of("pickaxe", PICKAXE, "axe", AXE, "axe_left", AXE, "shovel", SHOVEL, "helmet", HELMET, "chestplate", CHESTPLATE, "leggings", LEGGINGS, "cloak", CLOAK);

	public static final BlockEntityType<InventionBlockEntity> INVENTION_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			InventorsApprentice.id("invention_block"), FabricBlockEntityTypeBuilder.create(InventionBlockEntity::new, INVENTION_BLOCK, HULL, ENGINE, FUEL_TANK, WINDOW, SHELL).build());

	public static final MenuType<LabMenu> LAB_MENU = Registry.register(BuiltInRegistries.MENU, InventorsApprentice.id("lab"),
			new MenuType<>(LabMenu::new, FeatureFlags.VANILLA_SET));

	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, InventorsApprentice.id("main"),
			FabricCreativeModeTab.builder().title(Component.translatable("itemGroup.inventors_apprentice")).icon(() -> new ItemStack(LAB_ITEM))
					.displayItems((parameters, output) -> {
						output.accept(LAB_ITEM);
						output.accept(FIZZSTONE_ITEM);
						output.accept(CLOUDWOOL_ITEM);
						output.accept(CHIMESTONE_ITEM);
						output.accept(EMBERGLASS_ITEM);
						output.accept(MoonContent.LAUNCH_PAD_ITEM);
						output.accept(MoonContent.SEAT_ITEM);
						MoonContent.found().forEach(output::accept);
						output.accept(MoonContent.MOON_DUST_ITEM);
						output.accept(MoonContent.MOON_ROCK_ITEM);
					}).build());

	private ModContent() {
	}

	/** Loading this class registers everything above. */
	public static void register() {
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, InventorsApprentice.id("invention"), InventionRecipe.SERIALIZER);
	}

	/** Turns a plain stack of one of our items into one made of this material. */
	public static ItemStack make(Item item, Profile profile, int count) {
		ItemStack stack = new ItemStack(item, count);
		stack.set(PROFILE, profile);
		if (stack.has(DataComponents.MAX_DAMAGE)) {
			stack.set(DataComponents.MAX_DAMAGE, profile.uses());
			stack.set(DataComponents.DYED_COLOR, new DyedItemColor(Known.color(profile)));
			stack.set(DataComponents.ATTRIBUTE_MODIFIERS, attributes(item, profile));
			if (item instanceof InventionTool) stack.set(DataComponents.TOOL, tool(stack.get(DataComponents.TOOL), profile));
		}
		return stack;
	}

	/** Speedy and slippery tools dig faster, and very tough ones can dig anything a diamond one can. */
	private static Tool tool(Tool iron, Profile profile) {
		float faster = 1 + profile.level("speedy") * 0.5F + profile.level("slippery") * 0.2F;
		List<Tool.Rule> rules = new ArrayList<>();
		for (Tool.Rule rule : iron.rules()) {
			if (rule.correctForDrops().equals(Optional.of(false))) {
				rules.add(profile.level("tough") >= 3 ? Tool.Rule.deniesDrops(BuiltInRegistries.BLOCK.getOrThrow(BlockTags.INCORRECT_FOR_DIAMOND_TOOL)) : rule);
			} else rules.add(new Tool.Rule(rule.blocks(), rule.speed().map(s -> s * faster), rule.correctForDrops()));
		}
		return new Tool(rules, iron.defaultMiningSpeed(), iron.damagePerBlock(), iron.canDestroyBlocksInCreative());
	}

	/** Tough boots shrug off knocks, tough swords hit harder, and speedy swords swing faster. */
	private static ItemAttributeModifiers attributes(Item item, Profile profile) {
		int tough = profile.level("tough");
		ItemAttributeModifiers.Builder list = ItemAttributeModifiers.builder();
		if (item == BOOTS) {
			return list.add(Attributes.ARMOR, new AttributeModifier(InventorsApprentice.id("boots"), 1 + tough, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.FEET)
					.add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(InventorsApprentice.id("boots"), tough * 0.1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.FEET).build();
		}
		if (item instanceof InventionTool) {
			if (profile.level("phasing") > 0) list.add(Attributes.BLOCK_INTERACTION_RANGE, new AttributeModifier(InventorsApprentice.id("reach"), profile.level("phasing") * 2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
			return list.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, (item == AXE ? 8 : 3) + tough, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, item == AXE ? -3.1 : -2.9, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build();
		}
		if (item != SWORD) {
			int armor = item == HELMET || item == CLOAK ? 2 : item == CHESTPLATE ? 5 : 4;
			EquipmentSlotGroup slot = item == HELMET ? EquipmentSlotGroup.HEAD : item == CHESTPLATE || item == CLOAK ? EquipmentSlotGroup.CHEST : EquipmentSlotGroup.LEGS;
			return list.add(Attributes.ARMOR, new AttributeModifier(InventorsApprentice.id(slot.getSerializedName()), armor + tough, AttributeModifier.Operation.ADD_VALUE), slot).build();
		}
		return list.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 4 + tough, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.4 + profile.level("speedy") * 0.6, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build();
	}

	public static boolean isInvention(ItemStack stack) {
		return (stack.is(MATERIAL) || stack.is(INVENTION_BLOCK_ITEM)) && stack.has(PROFILE);
	}

	/** What the Lab sees when this goes in, or null if it is not an ingredient. */
	public static Profile ingredient(ItemStack stack) {
		if (stack.isEmpty()) return null;
		if (isInvention(stack)) return stack.get(PROFILE);
		Map<String, Integer> traits = Rules.get().ingredients().get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
		if (traits == null) {
			for (Map.Entry<String, String> also : Rules.get().alsoAccept().entrySet()) {
				if (stack.is(TagKey.create(Registries.ITEM, Identifier.parse(also.getKey())))) traits = Rules.get().ingredients().get(also.getValue());
			}
		}
		return traits == null ? null : new Profile(traits);
	}

	/** Our own powers wear it out, one use for each hit, so the normal wear is off. */
	private static Item armor(String name, String kind, EquipmentSlot slot) {
		return item(name, p -> new InventionItem(p, kind), new Item.Properties().durability(100).component(DataComponents.EQUIPPABLE, Equippable.builder(slot)
				.setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, InventorsApprentice.id("invention"))).setDamageOnHurt(false).build()));
	}

	private static Block part(String name) {
		return block(name, RocketPartBlock::new, BlockBehaviour.Properties.of().strength(1.5F, 6.0F).noOcclusion());
	}

	private static Item partItem(String name, Block block, String kind) {
		return item(name, p -> new InventionBlockItem(block, p, kind), new Item.Properties());
	}

	public static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, InventorsApprentice.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, InventorsApprentice.id(name));
		Item item = factory.apply(properties.setId(key));
		if (item instanceof net.minecraft.world.item.BlockItem blockItem) blockItem.registerBlocks(Item.BY_BLOCK, item);
		return Registry.register(BuiltInRegistries.ITEM, key, item);
	}

	public static Item blockItem(String name, Block block) {
		return item(name, p -> new net.minecraft.world.item.BlockItem(block, p), new Item.Properties().useBlockDescriptionPrefix());
	}
}
