package app.tabletalk.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.ext.list.classes
import com.lemonappdev.konsist.api.ext.list.imports
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Module edges are checked by modules-graph-assert in the root build; these rules cover what a
// module graph can't see: naming, packages and which imports shared code may use.
class ArchitectureTest {
    private val root =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .first { File(it, "settings.gradle.kts").exists() }
            .path

    private val sources = Konsist.scopeFromProject().files.filter { isModuleSource(it.relativePath()) }
    private val sharedSources = sources.filter { it.isInShared() }

    private fun KoFileDeclaration.relativePath() = path.removePrefix(root)

    private fun KoFileDeclaration.isInShared() = relativePath().startsWith("/shared/")

    @Test
    fun skipsSourcesInAgentWorktrees() {
        assertFalse(isModuleSource("/.claude/worktrees/agent-1/shared/table/src/commonMain/kotlin/A.kt"))
        assertTrue(isModuleSource("/shared/table/src/commonMain/kotlin/A.kt"))
    }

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
            .classes(includeNested = true)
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
    fun sharedCodeImportsNoPlatformApis() {
        val platformPrefixes = listOf("android.", "androidx.compose.", "platform.", "java.", "javax.")
        sharedSources.imports.assertFalse { import -> platformPrefixes.any { import.name.startsWith(it) } }
    }
}

// The project scope also reaches design/node_modules, build output and the repo copies in agent
// worktrees. The path is relative to the root, so a run inside a worktree still finds its sources.
internal fun isModuleSource(relativePath: String) =
    "/src/" in relativePath &&
        "/build/" !in relativePath &&
        "/node_modules/" !in relativePath &&
        !relativePath.startsWith("/.claude/")
