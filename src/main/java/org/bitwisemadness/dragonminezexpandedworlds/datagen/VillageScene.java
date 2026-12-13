package org.bitwisemadness.dragonminezexpandedworlds.datagen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * A tiny scene builder that turns block placements into the structure
 * template NBT format (issue #18): a deduplicated palette, a block list and
 * jigsaw joints carried as ordinary blocks with block-entity data.
 *
 * <p>Joint house style, matching the 1.20.1 contract decoded from
 * {@code JigsawPlacement}: every attachment joint sits on the ground plane
 * (y = 0 of the template), its {@code final_state} is the ground block that
 * belongs there, and the front faces out through the opening. The builders
 * in {@link VillageTemplates} keep every piece of one village system on the
 * same ground plane so the jigsaw alignment maths lines up.</p>
 */
final class VillageScene {

    /** Front directions, mapped to the jigsaw {@code orientation} property. */
    enum Front {
        NORTH("north_up"),
        SOUTH("south_up"),
        WEST("west_up"),
        EAST("east_up");

        private final String orientation;

        Front(final String orientation) {
            this.orientation = orientation;
        }

        String orientation() {
            return this.orientation;
        }
    }

    private record Joint(int x, int y, int z, int state, String name, String target,
                         String pool, String joint, String finalState) {
    }

    private final Map<String, Integer> palette = new LinkedHashMap<>();
    // Position-keyed so later placements overwrite earlier ones (a window
    // band through a wall) and a joint clears its ground cell - the joint's
    // final_state puts that block back in the world after placement.
    private final Map<Pos, Integer> blocks = new LinkedHashMap<>();
    // Block-entity payloads keyed like the blocks they ride on: a trader's
    // saved data attaches to its cell and is emitted with it below.
    private final Map<Pos, CompoundTag> data = new LinkedHashMap<>();
    private final List<Joint> joints = new ArrayList<>();
    private int sizeX;
    private int sizeY;
    private int sizeZ;

    private record Pos(int x, int y, int z) {
    }

    /** A plain block with optional {@code key=value} properties. */
    void block(final int x, final int y, final int z, final String name, final String... properties) {
        this.blocks.put(new Pos(x, y, z), state(name, properties));
        grow(x, y, z);
    }

    /**
     * A block carrying block-entity data - a pre-configured Lightman's
     * Currency trader (issue #18): the state goes in the palette like any
     * other block and the NBT rides on the block entry, exactly as jigsaw
     * joints do. When Lightman's is absent the palette name resolves to air
     * at template load and the data is dropped with it, which is the lazy
     * degradation the issue asks for.
     */
    void blockEntity(final int x, final int y, final int z, final String name,
                     final CompoundTag nbt, final String... properties) {
        this.blocks.put(new Pos(x, y, z), state(name, properties));
        this.data.put(new Pos(x, y, z), nbt);
        grow(x, y, z);
    }

    /**
     * A jigsaw joint on the ground plane: the front points out of the piece,
     * and the joint's final state keeps the ground block in place after the
     * template is placed.
     */
    void joint(final int x, final int z, final Front front, final String name,
               final String target, final String pool, final String finalState) {
        final int state = state("minecraft:jigsaw", "orientation=" + front.orientation());
        this.blocks.remove(new Pos(x, 0, z));
        this.joints.add(new Joint(x, 0, z, state, name, target, pool, "rollable", finalState));
        grow(x, 0, z);
    }

    /** A filled box, inclusive on all corners. */
    void box(final int x0, final int y0, final int z0, final int x1, final int y1, final int z1,
             final String name, final String... properties) {
        final int state = state(name, properties);
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                    this.blocks.put(new Pos(x, y, z), state);
                    grow(x, y, z);
                }
            }
        }
    }

    /** The structure template tag: size, no entities, blocks and palette. */
    CompoundTag toTag() {
        final ListTag blockList = new ListTag();
        for (final Map.Entry<Pos, Integer> entry : this.blocks.entrySet()) {
            final CompoundTag block = new CompoundTag();
            block.put("pos", pos(entry.getKey().x(), entry.getKey().y(), entry.getKey().z()));
            block.put("state", IntTag.valueOf(entry.getValue()));
            final CompoundTag nbt = this.data.get(entry.getKey());
            if (nbt != null) {
                block.put("nbt", nbt);
            }
            blockList.add(block);
        }
        // Joints join the block list with their block-entity data attached.
        for (final Joint joint : this.joints) {
            final CompoundTag data = new CompoundTag();
            data.put("name", StringTag.valueOf(joint.name()));
            data.put("target", StringTag.valueOf(joint.target()));
            data.put("pool", StringTag.valueOf(joint.pool()));
            data.put("joint", StringTag.valueOf(joint.joint()));
            data.put("final_state", StringTag.valueOf(joint.finalState()));
            final CompoundTag block = new CompoundTag();
            block.put("pos", pos(joint.x(), joint.y(), joint.z()));
            block.put("state", IntTag.valueOf(joint.state()));
            block.put("nbt", data);
            blockList.add(block);
        }

        final CompoundTag root = new CompoundTag();
        root.put("size", pos(this.sizeX, this.sizeY, this.sizeZ));
        root.put("entities", new ListTag());
        root.put("blocks", blockList);
        final ListTag paletteTag = new ListTag();
        for (final String key : this.palette.keySet()) {
            paletteTag.add(paletteEntry(key));
        }
        root.put("palette", paletteTag);
        return root;
    }

    private void grow(final int x, final int y, final int z) {
        this.sizeX = Math.max(this.sizeX, x + 1);
        this.sizeY = Math.max(this.sizeY, y + 1);
        this.sizeZ = Math.max(this.sizeZ, z + 1);
    }

    /**
     * The palette key doubles as the palette identity: {@code name} alone, or
     * {@code name[prop=value,...]} with sorted properties.
     */
    private int state(final String name, final String... properties) {
        final String key;
        if (properties.length == 0) {
            key = name;
        } else {
            final Map<String, String> sorted = new TreeMap<>();
            for (final String property : properties) {
                final int split = property.indexOf('=');
                sorted.put(property.substring(0, split), property.substring(split + 1));
            }
            final StringBuilder text = new StringBuilder(name).append('[');
            boolean first = true;
            for (final Map.Entry<String, String> entry : sorted.entrySet()) {
                if (!first) {
                    text.append(',');
                }
                first = false;
                text.append(entry.getKey()).append('=').append(entry.getValue());
            }
            key = text.append(']').toString();
        }
        final Integer existing = this.palette.get(key);
        if (existing != null) {
            return existing;
        }
        final int index = this.palette.size();
        this.palette.put(key, index);
        return index;
    }

    private static Tag pos(final int x, final int y, final int z) {
        final ListTag pos = new ListTag();
        pos.add(IntTag.valueOf(x));
        pos.add(IntTag.valueOf(y));
        pos.add(IntTag.valueOf(z));
        return pos;
    }

    /** {@code minecraft:stone[foo=bar]} back into palette Name + Properties. */
    private static CompoundTag paletteEntry(final String key) {
        final CompoundTag entry = new CompoundTag();
        final int open = key.indexOf('[');
        if (open < 0) {
            entry.putString("Name", key);
            return entry;
        }
        entry.putString("Name", key.substring(0, open));
        final CompoundTag properties = new CompoundTag();
        final String body = key.substring(open + 1, key.length() - 1);
        for (final String property : body.split(",")) {
            final int split = property.indexOf('=');
            properties.putString(property.substring(0, split), property.substring(split + 1));
        }
        entry.put("Properties", properties);
        return entry;
    }
}
