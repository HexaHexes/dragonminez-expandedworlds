package org.bitwisemadness.dragonminezexpandedworlds;

import com.mojang.logging.LogUtils;
//? if neoforge {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
*///?} elif forge {
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
 //?} else {
/*import net.fabricmc.api.ModInitializer;
 *///?}
import org.slf4j.Logger;

/**
 * Mod entry point.
 *
 * <p>The loader differences live in the versioned comments above and below:
 * NeoForge injects the mod event bus into the constructor, Forge takes none,
 * and Fabric uses a {@code ModInitializer} entrypoint declared in
 * {@code fabric.mod.json} (the per-loader templates in
 * {@code src/main/templates/<loader>} carry each loader's metadata file).
 * The content itself is data - ore blocks registered here, worldgen shipped
 * from {@code src/generated/resources} - so the entry point stays thin.</p>
 */
//? if neoforge {
/*@Mod(DragonMineZExpandedWorlds.MOD_ID)
public final class DragonMineZExpandedWorlds {
*///?} elif forge {
@Mod(DragonMineZExpandedWorlds.MOD_ID)
public final class DragonMineZExpandedWorlds {
//?} else {
/*public final class DragonMineZExpandedWorlds implements ModInitializer {
 *///?}

    public static final String MOD_ID = "dragonminez_expandedworlds";
    public static final Logger LOGGER = LogUtils.getLogger();

    //? if neoforge {
    /*public DragonMineZExpandedWorlds(IEventBus modBus) {
        LOGGER.info("DragonMine Z: Expanded Worlds initialized");
        OreVariants.register(modBus);
    }
    *///?} elif forge {
    public DragonMineZExpandedWorlds() {
        LOGGER.info("DragonMine Z: Expanded Worlds initialized");
        OreVariants.register(FMLJavaModLoadingContext.get().getModEventBus());
    }
     //?} else {
    /*@Override
    public void onInitialize() {
        LOGGER.info("DragonMine Z: Expanded Worlds initialized");
        OreVariants.registerAll();
    }
     *///?}
}
