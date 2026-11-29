package de.flugzeugmod;

import de.flugzeugmod.block.ModBlocks;
import de.flugzeugmod.daylength.DayLength;
import de.flugzeugmod.entity.ModEntities;
import de.flugzeugmod.item.ModItems;
import de.flugzeugmod.network.ModNetworking;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FlugzeugMod implements ModInitializer {
    public static final String MOD_ID = "flugzeugmod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.init();
        ModEntities.init();
        ModBlocks.init();
        ModItems.init();
        ModNetworking.init();
        DayLength.init();
        LOGGER.info("Flugzeug-Mod geladen – guten Flug!");
    }
}
