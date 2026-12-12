package org.bitwisemadness.dragonminezexpandedworlds.datagen;

/**
 * Datagen-time presence checks for the optional dependencies (issue #18).
 *
 * <p>The forge node puts DragonMine Z and DMZ Sparking on the datagen
 * classpath (modRuntimeOnly), the neoforge node does not - so "is the
 * dependency on the classpath" is exactly "may this provider write files
 * that reference it". Everything gated here would fail datapack load on the
 * 1.21.1 node: foreign block states in tree configs, foreign biome ids in
 * flat dimension files. Files written behind these checks are forge-only by
 * construction, and datagen never deletes stale output, so the drift gate
 * stays green whichever node runs.</p>
 */
public final class DatagenSupport {

    private static Boolean dmz;
    private static Boolean sparking;

    private DatagenSupport() {
    }

    /** Whether DragonMine Z classes are on this JVM's classpath. */
    public static boolean dmzPresent() {
        if (dmz == null) {
            dmz = present("com.dragonminez.common.init.entities.worldboss.WorldBossEntity");
        }
        return dmz;
    }

    /** Whether DMZ Sparking classes are on this JVM's classpath. */
    public static boolean sparkingPresent() {
        if (sparking == null) {
            sparking = present("com.yami.dmzsparking.DMZSparking");
        }
        return sparking;
    }

    private static boolean present(final String className) {
        try {
            Class.forName(className, false, DatagenSupport.class.getClassLoader());
            return true;
        } catch (final ClassNotFoundException absent) {
            return false;
        }
    }
}
