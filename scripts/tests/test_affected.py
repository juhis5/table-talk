"""Table-driven tests for scripts/affected.py: changed paths in, checks to run out."""

import unittest

from pathlib import Path

from affected import ALL_AREAS, ModuleGraph, kotlin_modules, load_graph, parse_includes, parse_project_deps, select

NOTHING = {"docs": False, "kotlin": False, "kotlin_full": False, "ios": False, "tokens": False}


def expect(**areas):
    return {**NOTHING, **areas}


FULL_BUILD = expect(kotlin=True, kotlin_full=True, ios=True)

CASES = [
    ("no changes", [], expect()),
    ("readme only", ["README.md"], expect(docs=True)),
    ("docs folder", ["docs/workflow/ci.md", "docs/adr/0001-build-our-own-app.md"], expect(docs=True)),
    ("claude config is docs", [".claude/skills/tdd/SKILL.md"], expect(docs=True)),
    ("coderabbit config is docs", [".coderabbit.yaml"], expect(docs=True)),
    ("dependabot config is docs", [".github/dependabot.yml"], expect(docs=True)),
    (
        "shared common code runs kotlin and the ios build",
        ["shared/protocol/src/commonMain/kotlin/Frame.kt"],
        expect(kotlin=True, ios=True),
    ),
    (
        "shared ios source set runs kotlin and the ios build",
        ["shared/audio/src/iosMain/kotlin/AudioPort.ios.kt"],
        expect(kotlin=True, ios=True),
    ),
    ("design tokens run both apps", ["design/tokens.json"], expect(kotlin=True, ios=True, tokens=True)),
    ("token generator runs the token check", ["design/build.mjs"], expect(kotlin=True, ios=True, tokens=True)),
    ("generated tokens run the token check", ["design/generated/swift/Tokens.swift"], expect(kotlin=True, ios=True, tokens=True)),
    ("markdown in design is docs", ["design/README.md"], expect(docs=True)),
    ("android app code", ["android/app/src/main/kotlin/MainActivity.kt"], expect(kotlin=True)),
    ("architecture tests run only kotlin", ["architecture/src/test/kotlin/ArchitectureTest.kt"], expect(kotlin=True)),
    ("ios app code", ["ios/TableTalk/ContentView.swift"], expect(ios=True)),
    ("xcode project", ["ios/TableTalk.xcodeproj/project.pbxproj"], expect(ios=True)),
    ("swiftlint config runs only ios", ["ios/.swiftlint.yml"], expect(ios=True)),
    ("root gradle script falls back to the full build", ["build.gradle.kts"], FULL_BUILD),
    ("module gradle script falls back to the full build", ["shared/protocol/build.gradle.kts"], FULL_BUILD),
    (
        "android gradle script runs every kotlin module but not ios",
        ["android/app/build.gradle.kts"],
        expect(kotlin=True, kotlin_full=True),
    ),
    ("markdown in a platform folder is docs", ["android/README.md", "ios/NOTES.md"], expect(docs=True)),
    ("version catalog", ["gradle/libs.versions.toml"], FULL_BUILD),
    ("gradle wrapper", ["gradle/wrapper/gradle-wrapper.properties"], FULL_BUILD),
    ("build logic", ["build-logic/convention/src/main/kotlin/KmpLibrary.kt"], FULL_BUILD),
    ("detekt config", ["config/detekt/detekt.yml"], FULL_BUILD),
    (
        "test vectors run the protocol suites",
        ["docs/test-vectors/packet-header.json"],
        expect(docs=True, kotlin=True, ios=True),
    ),
    ("protocol spec", ["docs/PROTOCOL.md"], expect(docs=True, kotlin=True, ios=True)),
    (
        "file moved from android to the ios app lists both sides",
        ["android/app/src/main/kotlin/Mixer.kt", "ios/TableTalk/Mixer.swift"],
        expect(kotlin=True, ios=True),
    ),
    ("ci workflow runs everything", [".github/workflows/ci.yml"], dict.fromkeys(ALL_AREAS, True)),
    ("justfile runs everything", ["justfile"], dict.fromkeys(ALL_AREAS, True)),
    ("affected script runs everything", ["scripts/affected.py"], dict.fromkeys(ALL_AREAS, True)),
    ("cloud setup runs everything", ["scripts/cloud-setup.sh"], dict.fromkeys(ALL_AREAS, True)),
    ("editorconfig runs everything", [".editorconfig"], dict.fromkeys(ALL_AREAS, True)),
    ("unknown file runs everything", ["tools/new-thing.sh"], dict.fromkeys(ALL_AREAS, True)),
]


class SelectTest(unittest.TestCase):
    def test_cases(self):
        for name, paths, expected in CASES:
            with self.subTest(name):
                self.assertEqual(select(paths), expected)

    def test_all_flag_selects_everything(self):
        self.assertEqual(select(["README.md"], run_all=True), dict.fromkeys(ALL_AREAS, True))


GRAPH = ModuleGraph(
    dirs={
        ":shared:roster": "shared/roster",
        ":shared:table": "shared/table",
        ":android:app": "android/app",
        ":architecture": "architecture",
    },
    deps={
        ":shared:roster": set(),
        ":shared:table": {":shared:roster"},
        ":android:app": {":shared:table"},
        ":architecture": set(),
    },
)
ALL_MODULES = [":android:app", ":architecture", ":shared:roster", ":shared:table"]

# (name, changed paths, selected modules). The architecture module rides along with any module.
MODULE_CASES = [
    ("no changes", [], []),
    ("docs only", ["README.md", "docs/workflow/ci.md"], []),
    ("ios only", ["ios/TableTalk/ContentView.swift"], []),
    (
        "a shared leaf selects its dependents",
        ["shared/roster/src/commonMain/kotlin/app/tabletalk/roster/Roster.kt"],
        [":android:app", ":architecture", ":shared:roster", ":shared:table"],
    ),
    (
        "a middle module selects itself and the app",
        ["shared/table/src/commonTest/kotlin/app/tabletalk/table/TableViewModelTest.kt"],
        [":android:app", ":architecture", ":shared:table"],
    ),
    (
        "the app selects only itself",
        ["android/app/src/main/kotlin/app/tabletalk/android/TableScreen.kt"],
        [":android:app", ":architecture"],
    ),
    ("the architecture module selects only itself", ["architecture/src/test/kotlin/ArchitectureTest.kt"], [":architecture"]),
    (
        "changes in two modules select both and the dependents once",
        ["shared/table/src/commonMain/kotlin/Table.kt", "shared/roster/src/commonMain/kotlin/Roster.kt"],
        [":android:app", ":architecture", ":shared:roster", ":shared:table"],
    ),
    ("a file in an app folder takes the longest matching module", ["android/app/src/main/res/values/strings.xml"], [":android:app", ":architecture"]),
    ("markdown inside a module selects nothing", ["shared/roster/README.md"], []),
    ("design tokens select the app that compiles them", ["design/tokens.json"], [":android:app", ":architecture"]),
    ("test vectors select every module", ["docs/test-vectors/packet-header.json"], ALL_MODULES),
    ("a build config change selects every module", ["gradle/libs.versions.toml"], ALL_MODULES),
    ("a global change selects every module", ["justfile"], ALL_MODULES),
    ("an unknown file selects every module", ["tools/new-thing.sh"], ALL_MODULES),
    ("a folder that is no module selects every module", ["shared/new-module/src/Main.kt"], ALL_MODULES),
]


class KotlinModulesTest(unittest.TestCase):
    def test_cases(self):
        for name, paths, expected in MODULE_CASES:
            with self.subTest(name):
                self.assertEqual(kotlin_modules(paths, GRAPH), expected)

    def test_all_flag_selects_every_module(self):
        self.assertEqual(kotlin_modules([], GRAPH, run_all=True), ALL_MODULES)


class ParseTest(unittest.TestCase):
    def test_includes_from_settings(self):
        settings = 'rootProject.name = "x"\ninclude(":a:b")\ninclude(":c", ":d:e")\n// include(":gone")\n'

        self.assertEqual(parse_includes(settings), [":a:b", ":c", ":d:e"])

    def test_project_dependencies_from_a_build_script(self):
        script = 'dependencies {\n    implementation(project(":shared:roster"))\n    api(project(":x"))\n}\n'

        self.assertEqual(parse_project_deps(script), {":shared:roster", ":x"})

    def test_slashes_inside_a_string_are_not_a_comment(self):
        script = 'val docs = "https://example.com"; implementation(project(":after:url"))\n'

        self.assertEqual(parse_project_deps(script), {":after:url"})

    def test_commented_out_dependencies_are_ignored(self):
        self.assertEqual(parse_project_deps('// implementation(project(":gone"))\n'), set())

    def test_block_comments_are_ignored(self):
        script = 'implementation(project(":kept"))\n/* implementation(project(":gone"))\n */\n'

        self.assertEqual(parse_project_deps(script), {":kept"})


class RealBuildTest(unittest.TestCase):
    """Reads the repository's own settings and build scripts, so the parsers can't drift from them."""

    graph = load_graph(Path(__file__).resolve().parents[2])

    def test_every_module_directory_exists(self):
        for module, directory in self.graph.dirs.items():
            with self.subTest(module):
                self.assertTrue((Path(__file__).resolve().parents[2] / directory / "build.gradle.kts").is_file())

    def test_the_app_depends_on_the_table_which_depends_on_the_roster(self):
        self.assertIn(":shared:table", self.graph.deps[":android:app"])
        self.assertIn(":shared:roster", self.graph.deps[":shared:table"])

    def test_a_roster_change_selects_the_roster_and_everything_above_it(self):
        modules = kotlin_modules(["shared/roster/src/commonMain/kotlin/app/tabletalk/roster/Roster.kt"], self.graph)

        self.assertEqual(
            modules, [":android:app", ":architecture", ":shared:roster", ":shared:session", ":shared:table"]
        )
