// The Stonecutter project controller (runs once, singleton). The active
// version decides the state of the versioned comments in the shared src/ -
// file-based so the IDE and ad-hoc builds can switch without editing this
// file. CI builds each node's generated sources explicitly.
plugins {
    id("dev.kikugie.stonecutter")
    // Pre-register the loader toolkits on the build classpath (apply false) so
    // the per-node scripts can apply them by id without a version.
    id("net.neoforged.moddev") version "2.0.148" apply false
    id("net.neoforged.moddev.legacyforge") version "2.0.148" apply false
    id("fabric-loom") version "1.13-SNAPSHOT" apply false
}

stonecutter active file(".sc_active_version")

stonecutter parameters {
    // Boolean constants from the node's loader suffix: versions/<node> names
    // end in -neoforge, -forge or -fabric, and the versioned comments in src/
    // branch on them (e.g. //? if neoforge { ... //?}). Feature-parity gates
    // use version predicates instead (//? if 1.21.1): an integration exists
    // per Minecraft version across loaders, not per loader.
    constants.match(current.project.substringAfterLast('-'), "neoforge", "forge", "fabric")
}
