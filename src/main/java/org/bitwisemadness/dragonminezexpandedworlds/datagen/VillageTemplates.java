package org.bitwisemadness.dragonminezexpandedworlds.datagen;

import com.google.common.hash.Hashing;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.bitwisemadness.dragonminezexpandedworlds.DragonMineZExpandedWorlds;

/**
 * The vendored-town stage of the overworld sprawl (issue #18): Sparking's
 * city and town templates are monolithic - no jigsaw joints - so they cannot
 * grow streets. This provider reads the committed inputs under
 * {@code src/datagen/vendor/structures/}, injects a jigsaw block at every
 * door (the door itself becomes the joint's {@code final_state}, the vanilla
 * trick, so the doorway reappears after jigsaw processing), and writes the
 * result into our own namespace in both datapack layouts through the dual
 * layout cache.
 *
 * <p>The injected joint's fields follow the 1.20.1 contract decoded from
 * {@code JigsawPlacement}: {@code pool} is where the piece draws children
 * from (our streets pool), {@code target} must equal the child street's
 * {@code name}, and the front faces out through the doorway so a street can
 * attach. The original templates are never modified - their own spawns keep
 * working untouched.</p>
 */
public final class VillageTemplates implements DataProvider {

    /** Vendored towns, by template name - west_city is a tile system, not copied. */
    private static final List<String> TOWNS = List.of(
            "ginger_town", "aru_village", "central_city", "east_city", "satan_city");

    private static final String JOINT_POOL =
            DragonMineZExpandedWorlds.MOD_ID + ":sprawl/streets";
    private static final String JOINT_TARGET =
            DragonMineZExpandedWorlds.MOD_ID + ":sprawl_street";
    private static final String JOINT_NAME =
            DragonMineZExpandedWorlds.MOD_ID + ":sprawl_landmark";
    private static final String JOINT_JOINT = "rollable";

    // The sprawl's own pieces. House identity is vanilla's, so one street
    // draws our houses and vanilla houses alike, and vanilla streets can
    // draw ours once their pools gain the entries.
    private static final String ID_STREET = DragonMineZExpandedWorlds.MOD_ID + ":sprawl_street";
    private static final String ID_STREET_SIDE =
            DragonMineZExpandedWorlds.MOD_ID + ":sprawl_street_side";
    private static final String ID_HOUSE = "minecraft:building_entrance";
    private static final String ID_CENTER = DragonMineZExpandedWorlds.MOD_ID + ":sprawl_center";
    private static final String POOL_STREETS = DragonMineZExpandedWorlds.MOD_ID + ":sprawl/streets";
    private static final String POOL_HOUSES = DragonMineZExpandedWorlds.MOD_ID + ":sprawl/houses";

    private final PackOutput output;
    private final Path vendorRoot;

    public VillageTemplates(final PackOutput output) {
        this.output = output;
        this.vendorRoot = locateVendorRoot();
    }

    @Override
    public CompletableFuture<?> run(final CachedOutput cache) {
        try {
            for (final String town : TOWNS) {
                final Path source = this.vendorRoot.resolve(town + ".nbt");
                if (!Files.isRegularFile(source)) {
                    throw new IllegalStateException("vendored town missing: " + source);
                }
                try (InputStream in = Files.newInputStream(source)) {
                    final CompoundTag root = NbtIo.readCompressed(in);
                    final int joints = injectDoorJoints(root);
                    if (joints < 1) {
                        throw new IllegalStateException(
                                town + " has no door with a facing - nothing to joint");
                    }
                    writeTemplate(cache, "sprawl/" + town + ".nbt", root);
                }
            }
            writeTemplate(cache, "sprawl/street_straight.nbt", streetStraight().toTag());
            writeTemplate(cache, "sprawl/street_corner.nbt", streetCorner().toTag());
            writeTemplate(cache, "sprawl/house_oak.nbt", houseOak().toTag());
            writeTemplate(cache, "sprawl/center.nbt", centerPlaza().toTag());
        } catch (final IOException failure) {
            throw new IllegalStateException("cannot write sprawl templates", failure);
        }
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public String getName() {
        return "Sprawl town joints";
    }

    /** Serializes one template into both datapack layouts via the cache. */
    private void writeTemplate(final CachedOutput cache, final String relative,
                               final CompoundTag tag) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (OutputStream out = bytes) {
            NbtIo.writeCompressed(tag, out);
        }
        final byte[] content = bytes.toByteArray();
        final Path target = this.output.getOutputFolder().resolve(
                "data/" + DragonMineZExpandedWorlds.MOD_ID + "/structures/" + relative);
        cache.writeIfNeeded(target, content, Hashing.sha1().hashBytes(content));
    }

    /**
     * A straight street: three path blocks wide with grass verges, joints
     * at both ends for more street and on the verges for houses.
     */
    private static VillageScene streetStraight() {
        final VillageScene scene = new VillageScene();
        scene.box(1, 0, 0, 3, 0, 8, "minecraft:dirt_path");
        scene.box(0, 0, 0, 0, 0, 8, "minecraft:grass_block");
        scene.box(4, 0, 0, 4, 0, 8, "minecraft:grass_block");
        scene.joint(2, 0, VillageScene.Front.NORTH, ID_STREET, ID_STREET, POOL_STREETS,
                "minecraft:dirt_path");
        scene.joint(2, 8, VillageScene.Front.SOUTH, ID_STREET, ID_STREET, POOL_STREETS,
                "minecraft:dirt_path");
        scene.joint(0, 4, VillageScene.Front.WEST, ID_STREET_SIDE, ID_HOUSE, POOL_HOUSES,
                "minecraft:grass_block");
        scene.joint(4, 4, VillageScene.Front.EAST, ID_STREET_SIDE, ID_HOUSE, POOL_HOUSES,
                "minecraft:grass_block");
        return scene;
    }

    /**
     * An L corner joining the two street directions, with house joints on
     * the open verges.
     */
    private static VillageScene streetCorner() {
        final VillageScene scene = new VillageScene();
        scene.box(0, 0, 1, 8, 0, 3, "minecraft:dirt_path");
        scene.box(1, 0, 4, 3, 0, 8, "minecraft:dirt_path");
        scene.box(0, 0, 0, 8, 0, 0, "minecraft:grass_block");
        scene.box(0, 0, 4, 0, 0, 4, "minecraft:grass_block");
        scene.box(4, 0, 4, 8, 0, 4, "minecraft:grass_block");
        scene.box(0, 0, 5, 0, 0, 8, "minecraft:grass_block");
        scene.box(4, 0, 5, 4, 0, 8, "minecraft:grass_block");
        scene.joint(8, 2, VillageScene.Front.EAST, ID_STREET, ID_STREET, POOL_STREETS,
                "minecraft:dirt_path");
        scene.joint(2, 8, VillageScene.Front.SOUTH, ID_STREET, ID_STREET, POOL_STREETS,
                "minecraft:dirt_path");
        scene.joint(4, 0, VillageScene.Front.NORTH, ID_STREET_SIDE, ID_HOUSE, POOL_HOUSES,
                "minecraft:grass_block");
        scene.joint(6, 4, VillageScene.Front.SOUTH, ID_STREET_SIDE, ID_HOUSE, POOL_HOUSES,
                "minecraft:grass_block");
        scene.joint(0, 6, VillageScene.Front.WEST, ID_STREET_SIDE, ID_HOUSE, POOL_HOUSES,
                "minecraft:grass_block");
        scene.joint(4, 6, VillageScene.Front.EAST, ID_STREET_SIDE, ID_HOUSE, POOL_HOUSES,
                "minecraft:grass_block");
        return scene;
    }

    /**
     * An oak house on the ground plane: plank floor, three wall courses, a
     * flat slab roof and a north door whose threshold carries the joint.
     */
    private static VillageScene houseOak() {
        final VillageScene scene = new VillageScene();
        scene.box(0, 0, 0, 6, 0, 6, "minecraft:oak_planks");
        scene.box(0, 1, 1, 6, 3, 1, "minecraft:oak_planks");
        scene.box(0, 1, 5, 6, 3, 5, "minecraft:oak_planks");
        scene.box(0, 1, 2, 0, 3, 4, "minecraft:oak_planks");
        scene.box(6, 1, 2, 6, 3, 4, "minecraft:oak_planks");
        scene.box(0, 1, 0, 2, 3, 0, "minecraft:oak_planks");
        scene.box(4, 1, 0, 6, 3, 0, "minecraft:oak_planks");
        scene.box(0, 4, 0, 6, 4, 6, "minecraft:oak_slab");
        scene.block(3, 1, 0, "minecraft:oak_door", "facing=north", "half=lower",
                "hinge=left", "open=false");
        scene.block(3, 2, 0, "minecraft:oak_door", "facing=north", "half=upper",
                "hinge=left", "open=false");
        scene.joint(3, 0, VillageScene.Front.NORTH, ID_HOUSE, ID_HOUSE, "minecraft:empty",
                "minecraft:oak_planks");
        return scene;
    }

    /**
     * The sprawl's plaza: cobble square with a water pool, street joints on
     * all four sides so the village grows outward from here.
     */
    private static VillageScene centerPlaza() {
        final VillageScene scene = new VillageScene();
        scene.box(0, 0, 0, 12, 0, 12, "minecraft:cobblestone");
        scene.box(5, 0, 5, 7, 0, 7, "minecraft:water");
        scene.joint(6, 0, VillageScene.Front.NORTH, ID_CENTER, ID_STREET, POOL_STREETS,
                "minecraft:cobblestone");
        scene.joint(6, 12, VillageScene.Front.SOUTH, ID_CENTER, ID_STREET, POOL_STREETS,
                "minecraft:cobblestone");
        scene.joint(0, 6, VillageScene.Front.WEST, ID_CENTER, ID_STREET, POOL_STREETS,
                "minecraft:cobblestone");
        scene.joint(12, 6, VillageScene.Front.EAST, ID_CENTER, ID_STREET, POOL_STREETS,
                "minecraft:cobblestone");
        return scene;
    }

    /**
     * Swaps every door block for a jigsaw block carrying the door as its
     * final state. Returns how many joints were written.
     */
    private static int injectDoorJoints(final CompoundTag root) {
        final ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
        final ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);

        // One jigsaw palette entry per facing - orientation is a blockstate
        // property, so a shared entry would point every joint the first
        // door's way.
        final Map<String, Integer> jigsawStates = new HashMap<>();
        int joints = 0;
        for (int i = 0; i < blocks.size(); i++) {
            final CompoundTag block = blocks.getCompound(i);
            final int state = block.getInt("state");
            if (state < 0 || state >= palette.size()) {
                continue;
            }
            final CompoundTag entry = palette.getCompound(state);
            final String name = entry.getString("Name");
            if (!name.endsWith("_door")) {
                continue;
            }
            final CompoundTag properties = entry.contains("Properties")
                    ? entry.getCompound("Properties") : new CompoundTag();
            final String facing = properties.getString("facing");
            if (facing.isEmpty()) {
                continue;
            }
            final int jigsawState = jigsawStates.computeIfAbsent(facing,
                    key -> appendJigsawPalette(palette, key));
            final CompoundTag joint = new CompoundTag();
            joint.putString("name", JOINT_NAME);
            joint.putString("target", JOINT_TARGET);
            joint.putString("pool", JOINT_POOL);
            joint.putString("joint", JOINT_JOINT);
            joint.putString("final_state", blockStateString(entry));
            block.putInt("state", jigsawState);
            block.put("nbt", joint);
            blocks.set(i, block);
            joints++;
        }
        return joints;
    }

    /**
     * Appends the jigsaw palette entry oriented through the doorway and
     * returns its state index.
     */
    private static int appendJigsawPalette(final ListTag palette, final String facing) {
        final CompoundTag jigsaw = new CompoundTag();
        jigsaw.putString("Name", "minecraft:jigsaw");
        final CompoundTag properties = new CompoundTag();
        properties.putString("orientation", facing + "_up");
        jigsaw.put("Properties", properties);
        palette.add(jigsaw);
        return palette.size() - 1;
    }

    /** {@code minecraft:oak_door[facing=east,half=lower,...]} - the door as final state. */
    private static String blockStateString(final CompoundTag paletteEntry) {
        final StringBuilder text = new StringBuilder(paletteEntry.getString("Name"));
        if (paletteEntry.contains("Properties")) {
            final CompoundTag properties = paletteEntry.getCompound("Properties");
            final Map<String, String> sorted = new TreeMap<>();
            for (final String key : properties.getAllKeys()) {
                sorted.put(key, properties.getString(key));
            }
            text.append('[');
            boolean first = true;
            for (final Map.Entry<String, String> property : sorted.entrySet()) {
                if (!first) {
                    text.append(',');
                }
                first = false;
                text.append(property.getKey()).append('=').append(property.getValue());
            }
            text.append(']');
        }
        return text.toString();
    }

    /**
     * The vendor tree lives at the repository root, but the datagen JVM may
     * start in the root, a node directory or a run directory - walk up until
     * the committed inputs show up.
     */
    private static Path locateVendorRoot() {
        Path probe = Path.of("").toAbsolutePath();
        for (int depth = 0; depth < 8; depth++) {
            final Path candidate = probe.resolve(Path.of("src", "datagen", "vendor", "structures"));
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
            final Path parent = probe.getParent();
            if (parent == null) {
                break;
            }
            probe = parent;
        }
        throw new IllegalStateException(
                "vendored structures not found walking up from " + Path.of("").toAbsolutePath());
    }
}
