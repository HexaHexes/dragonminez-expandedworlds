package org.bitwisemadness.dragonminezexpandedworlds;

//? if forge {
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.resource.ResourcePackLoader;
import net.minecraftforge.forgespi.language.IModFileInfo;
//?}


//? if forge {
/**
 * Datapack priority hook (issue #18).
 *
 * <p>Our village work ships same-path copies of other mods' files - the
 * widened {@code vegeta_orte} tag, the densified DMZ structure sets, the
 * three flat-dimension allowlists, the extended vanilla village pools - and
 * a same-path file only applies if its pack wins the resource contest.
 * Measured on the running server: pack order follows mod discovery order,
 * and Forge's dependency {@code ordering} does <b>not</b> reorder datapacks
 * (MinecraftForge issue #9067 territory), so declarations alone cannot make
 * our copies the ones that load.</p>
 *
 * <p>The fix is a second pack over this mod's own resources, created as
 * {@code required} with {@link Pack.Position.BOTTOM}: required packs are
 * re-inserted at their default position on every selection rebuild, and
 * BOTTOM is the end of the list - where resource lookup starts, so the last
 * pack wins every same-path contest (vanilla first, then mods in discovery
 * order, then this one). A distinct pack id keeps it out of the stored
 * world configs, which is what makes the re-insertion unconditional; and
 * because it is required, {@code /datapack} cannot disable it.</p>
 *
 * <p>Forge-only by construction: the rivals exist on the 1.20.1 forge node,
 * and the neoforge node's files never overlap a foreign pack (their ids
 * bind empty where the dependency is absent).</p>
 */
@Mod.EventBusSubscriber(modid = DragonMineZExpandedWorlds.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class DatapackPriority {

    private static final String PRIORITY_PACK_ID =
            "mod:" + DragonMineZExpandedWorlds.MOD_ID + "_priority";

    private DatapackPriority() {
    }

    @SubscribeEvent
    public static void addPackFinders(final AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) {
            return;
        }
        event.addRepositorySource(consumer -> {
            final IModFileInfo own = ownModFile();
            if (own == null) {
                return;
            }
            final Pack pack = Pack.readMetaAndCreate(
                    PRIORITY_PACK_ID,
                    Component.literal("DragonMine Z: Expanded Worlds (priority)"),
                    true,
                    id -> ResourcePackLoader.createPackForMod(own),
                    PackType.SERVER_DATA,
                    Pack.Position.BOTTOM,
                    PackSource.DEFAULT);
            if (pack != null) {
                consumer.accept(pack);
            }
        });
    }

    /** Resolves this mod's own mod file, or null while it is not loaded. */
    private static IModFileInfo ownModFile() {
        return ModList.get()
                .getModContainerById(DragonMineZExpandedWorlds.MOD_ID)
                .map(container -> container.getModInfo().getOwningFile())
                .orElse(null);
    }
}
//?}
