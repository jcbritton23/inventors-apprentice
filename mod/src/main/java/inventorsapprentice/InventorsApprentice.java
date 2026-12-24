package inventorsapprentice;

import inventorsapprentice.content.ModContent;
import inventorsapprentice.rules.Rules;
import inventorsapprentice.content.WorldMaterials;
import inventorsapprentice.journal.Journal;
import inventorsapprentice.journal.Welcome;
import inventorsapprentice.moon.MoonContent;
import inventorsapprentice.power.Boots;
import inventorsapprentice.power.Armor;
import inventorsapprentice.power.Digging;
import inventorsapprentice.power.Later;
import inventorsapprentice.power.MoonPowers;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class InventorsApprentice implements ModInitializer {
	public static final String MOD_ID = "inventors_apprentice";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModContent.register();
		Later.register();
		Journal.register();
		Welcome.register();
		MoonContent.register();
		WorldMaterials.register();
		Boots.register();
		MoonPowers.register();
		Digging.register();
		Armor.register();
		Rules rules = Rules.get();
		LOGGER.info("Rules version {}: {} ingredients, {} reactions", rules.version(), rules.ingredients().size(), rules.reactions().size());
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
