import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType

// Precompiled script plugins get no generated `libs` accessors (gradle/gradle#15383), so the
// convention plugins look the catalog up by name.
private val Project.catalog: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun Project.library(alias: String): Provider<MinimalExternalModuleDependency> =
    catalog.findLibrary(alias).get()

internal fun Project.version(alias: String): String =
    catalog.findVersion(alias).get().requiredVersion
