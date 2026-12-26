package inventorsapprentice.moon;

import net.minecraft.world.entity.EquipmentSlot;
import inventorsapprentice.InventorsApprentice;
import inventorsapprentice.content.ModContent;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import inventorsapprentice.content.SparkleBlock;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.lab.LabBlock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The moon's blocks, the rocket parts, and low gravity. */
public final class MoonContent {
	public static final ResourceKey<Level> MOON = ResourceKey.create(Registries.DIMENSION, InventorsApprentice.id("moon"));

	public static final Block MOON_DUST = ModContent.block("moon_dust", Block::new, BlockBehaviour.Properties.of().strength(0.6F));
	public static final Block MOON_ROCK = ModContent.block("moon_rock", Block::new, BlockBehaviour.Properties.of().strength(1.5F, 6.0F));
	public static final Block LAUNCH_PAD = ModContent.block("launch_pad", LaunchPadBlock::new, BlockBehaviour.Properties.of().strength(2.5F, 30.0F));
	public static final Block SEAT = ModContent.block("seat", SeatBlock::new, BlockBehaviour.Properties.of().strength(0.8F).noOcclusion());
	public static final Block FLIPSTONE = ModContent.block("flipstone", p -> new SparkleBlock(p, ParticleTypes.REVERSE_PORTAL, SoundEvents.BEACON_AMBIENT, SoundEvents.BEACON_DEACTIVATE, 1.8F), BlockBehaviour.Properties.of().strength(1.5F, 6.0F).lightLevel(state -> 5));
	public static final Block BLINKSTONE = ModContent.block("blinkstone", p -> new SparkleBlock(p, ParticleTypes.PORTAL, SoundEvents.PORTAL_AMBIENT, SoundEvents.PLAYER_TELEPORT, 1.6F), BlockBehaviour.Properties.of().strength(1.5F, 6.0F).lightLevel(state -> 5));
	public static final Block SNOOZESTONE = ModContent.block("snoozestone", p -> new SparkleBlock(p, ParticleTypes.END_ROD, SoundEvents.WARDEN_HEARTBEAT, SoundEvents.WARDEN_HEARTBEAT, 0.7F), BlockBehaviour.Properties.of().strength(1.5F, 6.0F).lightLevel(state -> 5));
	public static final Block STARMETAL = ModContent.block("starmetal", p -> new SparkleBlock(p, ParticleTypes.WAX_OFF, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5F), BlockBehaviour.Properties.of().strength(2.0F, 1200.0F).lightLevel(state -> 6));
	public static final Block CAPSULE = ModContent.block("space_capsule", CapsuleBlock::new, BlockBehaviour.Properties.of().strength(1.0F, 1200.0F).lightLevel(state -> 10));
	public static final Block MOON_LAB = ModContent.block("moon_lab", p -> new LabBlock(p, true), BlockBehaviour.Properties.of().strength(2.5F).lightLevel(state -> 7));
	public static final Block MOON_GATE = ModContent.block("moon_gate", MoonGateBlock::new, BlockBehaviour.Properties.of().strength(2.0F, 1200.0F).lightLevel(state -> 12).noOcclusion());
	private static final List<Item> FOUND = Stream.of(CAPSULE, STARMETAL, FLIPSTONE, BLINKSTONE, SNOOZESTONE, MOON_LAB, MOON_GATE)
			.map(b -> ModContent.blockItem(BuiltInRegistries.BLOCK.getKey(b).getPath(), b)).toList();
	public static final Item MOON_DUST_ITEM = ModContent.blockItem("moon_dust", MOON_DUST);
	public static final Item MOON_ROCK_ITEM = ModContent.blockItem("moon_rock", MOON_ROCK);
	public static final Item LAUNCH_PAD_ITEM = ModContent.blockItem("launch_pad", LAUNCH_PAD);
	public static final Item SEAT_ITEM = ModContent.blockItem("seat", SEAT);

	private static final AttributeModifier LIGHT = new AttributeModifier(InventorsApprentice.id("moon"), -0.7, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

	private MoonContent() {
	}

	/** The moon's special blocks, for the creative menu. */
	public static List<Item> found() {
		return FOUND;
	}

	/** Part name, such as "hull", to its item. In the order they are listed on screen. */
	public static Map<String, Item> parts() {
		Map<String, Item> parts = new LinkedHashMap<>();
		parts.put("hull", ModContent.HULL_ITEM);
		parts.put("engine", ModContent.ENGINE_ITEM);
		parts.put("fuel_tank", ModContent.FUEL_TANK_ITEM);
		parts.put("window", ModContent.WINDOW_ITEM);
		return parts;
	}

	public static boolean qualifies(Profile profile, String part) {
		return shortBy(profile, part) == 0;
	}

	/** How many levels away a material is from being good enough for a part. */
	public static int shortBy(Profile profile, String part) {
		int gap = 0;
		for (Map.Entry<String, Integer> need : Rules.get().rocket().get(part).entrySet()) gap += Math.max(0, need.getValue() - profile.level(need.getKey()));
		return gap;
	}

	public static boolean onMoon(LivingEntity entity) {
		return entity.level().dimension() == MOON;
	}

	/** A Moon Cloak brings the moon's gravity along. */
	public static boolean cloaked(LivingEntity entity) {
		return entity.getItemBySlot(EquipmentSlot.CHEST).is(ModContent.CLOAK);
	}

	private static void gravity(LivingEntity entity) {
		AttributeInstance gravity = entity.getAttribute(Attributes.GRAVITY);
		if (gravity == null) return;
		if (onMoon(entity) || cloaked(entity)) gravity.addOrUpdateTransientModifier(LIGHT);
		else gravity.removeModifier(LIGHT.id());
	}

	public static void register() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, InventorsApprentice.id("moon"), MoonGenerator.CODEC);
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof LivingEntity living) gravity(living);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 10 == 0) server.getPlayerList().getPlayers().forEach(MoonContent::gravity);
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !((onMoon(entity) || cloaked(entity)) && source.is(DamageTypeTags.IS_FALL)));
		Flights.register();
		Launches.register();
		Meteors.register();
		Gates.register();
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			if (to.dimension() == MOON) Journal.of(to.getServer()).visitMoon(to.getServer());
		});
	}
}
