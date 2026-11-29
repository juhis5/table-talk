package app.tabletalk.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.ext.list.classes
import com.lemonappdev.konsist.api.ext.list.imports
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

// Module edges are checked by modules-graph-assert in the root build; these rules cover what a
// module graph can't see: naming, packages and which imports shared code may use.
class ArchitectureTest {
    private val root =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .first { File(it, "settings.gradle.kts").exists() }
            .path

    // Module sources only: the project scope also reaches design/node_modules and build output.
    private val sources =
        Konsist
            .scopeFromProject()
            .files
            .filter { "/src/" in it.path && "/build/" !in it.path && "/node_modules/" !in it.path }
    private val sharedSources = sources.filter { it.isInShared() }

    private fun KoFileDeclaration.isInShared() = path.removePrefix(root).startsWith("/shared/")

    @Test
    fun findsTheProjectSources() {
        assertTrue(sources.classes().any { it.name == "Roster" }, "Konsist did not read shared/roster")
        assertTrue(sources.classes().any { it.name == "TableScreenTest" }, "Konsist did not read the app tests")
    }

    @Test
    fun everyClassLivesUnderTheAppPackage() {
        sources.classes().assertTrue { it.resideInPackage("app.tabletalk..") }
    }

    @Test
    fun classesWithTestsEndInTest() {
        sources
            .classes(includeNested = false)
            .filter { cls -> cls.functions().any { fn -> fn.hasAnnotationWithName("Test") } }
            .assertTrue { it.name.endsWith("Test") }
    }

    @Test
    fun viewModelsEndInViewModelAndLiveInSharedCode() {
        val viewModels = sources.classes().filter { it.hasParentWithName("ViewModel") }

        viewModels.assertTrue { it.name.endsWith("ViewModel") && it.containingFile.isInShared() }
    }

    @Test
    fun sharedCodeHasNoImplClasses() {
        sharedSources.classes().assertFalse { it.name.endsWith("Impl") }
    }

    @Test
    fun sharedCodeImportsNoAndroidOrComposeApis() {
        sharedSources.imports.assertFalse { it.name.startsWith("android.") || it.name.startsWith("androidx.compose.") }
    }
}
