"""Table-driven tests for scripts/affected.py: changed paths in, checks to run out."""

import unittest

from affected import ALL_AREAS, select

NOTHING = {"docs": False, "kotlin": False, "kotlin_full": False, "ios": False}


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
    ("design tokens run both apps", ["design/tokens.json"], expect(kotlin=True, ios=True)),
    ("android app code", ["android/app/src/main/kotlin/MainActivity.kt"], expect(kotlin=True)),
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
