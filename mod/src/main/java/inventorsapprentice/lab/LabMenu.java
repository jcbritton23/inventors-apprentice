package inventorsapprentice.lab;

import inventorsapprentice.content.ModContent;
import inventorsapprentice.rules.Mixer;
import inventorsapprentice.rules.Profile;
import inventorsapprentice.rules.Rules;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.power.Later;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The Lab: two ingredients in, one invention out. The server decides every result. */
public class LabMenu extends AbstractContainerMenu {
	public static final int MIX_BUTTON = 0;
	/** Marks a recipe in the Journal that only works in the Moon Lab. */
	public static final String MOON_RECIPE = "moon!";
	public static final int EMPTY = 0, READY = 1, TOO_MUCH = 2, NOT_AN_INGREDIENT = 3, OUTPUT_FULL = 4;
	public static final int NOTHING = 0, MADE = 1, BONUS = 2, MELTDOWN = 4;
	public static final int OUTPUT = 2;
	private static final int INPUTS = 2, INVENTORY_START = 3;

	private final ContainerLevelAccess access;
	private final DataSlot status = DataSlot.standalone();
	private final DataSlot power = DataSlot.standalone();
	private final DataSlot lastResult = DataSlot.standalone();
	private final DataSlot busy = DataSlot.standalone();
	private final DataSlot isNew = DataSlot.standalone();
	private final DataSlot moon = DataSlot.standalone();
	private final DataSlot bonus = DataSlot.standalone();
	private final Player player;
	private boolean closed;
	private final Container inputs = new SimpleContainer(INPUTS) {
		@Override
		public void setChanged() {
			super.setChanged();
			LabMenu.this.slotsChanged(this);
		}
	};
	private final Container output = new SimpleContainer(1) {
		@Override
		public void setChanged() {
			super.setChanged();
			LabMenu.this.slotsChanged(this);
		}
	};

	public LabMenu(int id, Inventory inventory) {
		this(id, inventory, ContainerLevelAccess.NULL);
	}

	public LabMenu(int id, Inventory inventory, ContainerLevelAccess access) {
		super(ModContent.LAB_MENU, id);
		this.access = access;
		this.player = inventory.player;
		addSlot(new IngredientSlot(inputs, 0, 26, 30));
		addSlot(new IngredientSlot(inputs, 1, 62, 30));
		addSlot(new Slot(output, 0, 134, 30, Slot.Section.RESULT) {
			@Override
			public boolean mayPickup(Player player) {
				return !busy();
			}

			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}
		});
		addStandardInventorySlots(inventory, 8, 84);
		addDataSlot(status);
		addDataSlot(power);
		addDataSlot(lastResult);
		addDataSlot(busy);
		addDataSlot(isNew);
		addDataSlot(moon);
		addDataSlot(bonus);
		access.execute((level, pos) -> moon.set(level.getBlockState(pos).is(MoonContent.MOON_LAB) ? 1 : 0));
	}

	public int status() {
		return status.get();
	}

	/** The Moon Lab gives moon powers. */
	public boolean moon() {
		return moon.get() != 0;
	}

	/** The random extra power from the last mix, when lastResult is BONUS. */
	public String bonus() {
		return Rules.get().traitOrder().get(bonus.get());
	}

	public int power() {
		return power.get();
	}

	public int lastResult() {
		return lastResult.get();
	}

	public boolean busy() {
		return busy.get() != 0;
	}

	/** True when the last mix was a material nobody here had made before. */
	public boolean isNew() {
		return isNew.get() != 0;
	}

	public ItemStack input(int index) {
		return inputs.getItem(index);
	}

	public ItemStack made() {
		return output.getItem(0);
	}

	private Mixer.Result preview() {
		Profile a = ModContent.ingredient(inputs.getItem(0));
		Profile b = ModContent.ingredient(inputs.getItem(1));
		return a == null || b == null ? null : Mixer.mix(a, inputs.getItem(0).getCount(), b, inputs.getItem(1).getCount(), moon());
	}

	private int batch() {
		Rules rules = Rules.get();
		int total = 0;
		for (int i = 0; i < INPUTS; i++) {
			ItemStack stack = inputs.getItem(i);
			total += stack.getCount() * (ModContent.isInvention(stack) ? rules.perInvention() : rules.perRawItem());
		}
		return total;
	}

	private boolean fits(ItemStack made) {
		ItemStack there = output.getItem(0);
		return there.isEmpty() || ItemStack.isSameItemSameComponents(there, made) && there.getCount() + made.getCount() <= there.getMaxStackSize();
	}

	@Override
	public void slotsChanged(Container container) {
		super.slotsChanged(container);
		access.execute((level, pos) -> update());
	}

	private void update() {
		Mixer.Result result = preview();
		power.set(result == null ? 0 : result.power());
		if (inputs.getItem(0).isEmpty() || inputs.getItem(1).isEmpty()) status.set(EMPTY);
		else if (result == null) status.set(NOT_AN_INGREDIENT);
		else if (result.meltdown()) status.set(TOO_MUCH);
		else status.set(fits(ModContent.make(ModContent.MATERIAL, result.profile(), batch())) ? READY : OUTPUT_FULL);
	}

	@Override
	public boolean clickMenuButton(Player player, int button) {
		if (button != MIX_BUTTON || busy()) return false;
		access.execute((level, pos) -> {
			Mixer.Result result = preview();
			if (result == null || !result.meltdown() && !fits(ModContent.make(ModContent.MATERIAL, result.profile(), batch()))) return;
			busy.set(1);
			if (level instanceof ServerLevel server) LabShow.play(server, pos, inputs.getItem(0), inputs.getItem(1), result);
			Later.in(LabShow.TICKS, () -> {
				busy.set(0);
				if (!closed) finish(level, pos);
			});
		});
		return true;
	}

	private void finish(Level level, BlockPos pos) {
		Mixer.Result result = preview();
		if (result == null) return;
		isNew.set(0);
		if (result.meltdown()) {
			inputs.removeItem(0, 1);
			inputs.removeItem(1, 1);
			lastResult.set(MELTDOWN);
			if (level instanceof ServerLevel server) EntityTypes.CHICKEN.spawn(server, pos.above(), EntitySpawnReason.TRIGGERED);
			level.playSound(null, pos, SoundEvents.CHICKEN_EGG, SoundSource.BLOCKS, 1.0F, 0.6F);
		} else {
			ItemStack made = ModContent.make(ModContent.MATERIAL, result.profile(), batch());
			if (!fits(made)) return;
			String recipe = (moon() ? MOON_RECIPE : "") + part(inputs.getItem(0)) + "+" + part(inputs.getItem(1));
			if (Journal.of(level.getServer()).record(level.getServer(), result.profile(), player.getName().getString(), recipe)) isNew.set(1);
			made.grow(output.getItem(0).getCount());
			inputs.clearContent();
			output.setItem(0, made);
			if (!result.bonus().isEmpty()) bonus.set(Rules.get().traitOrder().indexOf(result.bonus()));
			lastResult.set(result.bonus().isEmpty() ? MADE : BONUS);
		}
		update();
	}

	/** One side of a recipe for the Journal: a count, then an item id, or @ and the material for an invention. */
	private static String part(ItemStack stack) {
		return stack.getCount() + "*" + (ModContent.isInvention(stack) ? "@" + stack.get(ModContent.PROFILE).key() : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		if (busy()) return ItemStack.EMPTY;
		Slot slot = slots.get(index);
		if (!slot.hasItem()) return ItemStack.EMPTY;
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		boolean moved = index < INVENTORY_START
				? moveItemStackTo(stack, INVENTORY_START, slots.size(), true)
				: moveItemStackTo(stack, 0, INPUTS, false);
		if (!moved) return ItemStack.EMPTY;
		if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
		else slot.setChanged();
		if (stack.getCount() == before.getCount()) return ItemStack.EMPTY;
		slot.onTake(player, stack);
		return before;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, ModContent.LAB) || stillValid(access, player, MoonContent.MOON_LAB);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		closed = true;
		access.execute((level, pos) -> {
			clearContainer(player, inputs);
			clearContainer(player, output);
		});
	}

	private class IngredientSlot extends Slot {
		IngredientSlot(Container container, int index, int x, int y) {
			super(container, index, x, y, Slot.Section.INPUT);
		}

		@Override
		public boolean mayPickup(Player player) {
			return !busy();
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return !busy();
		}

		@Override
		public int getMaxStackSize() {
			return Rules.get().maxAmount();
		}
	}
}
