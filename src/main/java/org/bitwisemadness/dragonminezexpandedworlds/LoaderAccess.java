package org.bitwisemadness.dragonminezexpandedworlds;

//? if neoforge {
/*import net.neoforged.fml.ModList;
*///?} elif forge {
import net.minecraftforge.fml.ModList;
 //?} else {
/*import net.fabricmc.loader.api.FabricLoader;
 *///?}

/**
 * The one loader-shaped seam in the mod: whether a foreign mod is installed.
 * Gate every block that touches a foreign mod's classes on this check - the
 * lazy-resolution pattern means a class that is never loaded never resolves
 * its foreign types - and the three loaders' answers live here so the rest of
 * the code reads loader-neutral. On forge and NeoForge the answer comes from
 * {@code ModList}; on Fabric, from {@code FabricLoader}.
 */
public final class LoaderAccess {

    private LoaderAccess() {
    }

    /**
     * Whether the mod with the given id is installed in this environment.
     *
     * @param modId the foreign mod's id
     * @return whether that mod is present
     */
    public static boolean isLoaded(String modId) {
        //? if neoforge {
        /*return ModList.get().isLoaded(modId);
        *///?} elif forge {
        return ModList.get().isLoaded(modId);
         //?} else {
        /*return FabricLoader.getInstance().isModLoaded(modId);
         *///?}
    }
}
