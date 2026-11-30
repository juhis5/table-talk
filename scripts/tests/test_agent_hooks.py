"""Tests for scripts/agent_hooks.py: the guards block tags, releases and config edits, and nothing else."""

import os
import subprocess
import tempfile
import unittest

from agent_hooks import bash_block_reason, edit_block_reason, has_unpushed_work


class GuardBashTest(unittest.TestCase):
    def test_blocks_pushing_tags(self):
        for command in [
            "git push --tags",
            "git push origin --tags",
            "git push --follow-tags origin main",
            "git push origin v1.2.0",
            "git push origin +v1.2.0",
            "git push origin refs/tags/v1.2.0",
            "git push origin HEAD:refs/tags/release",
            "git push origin tag v1.2.0",
            "git push origin :v1.2.0",
            "git -C /repo push origin v1.2.0",
            "git fetch && git push --tags",
            "FOO=1 git push --tags",
            "bash -c 'git push origin v1.2.0'",
        ]:
            with self.subTest(command=command):
                self.assertEqual(bash_block_reason(command), "pushing a tag")

    def test_blocks_creating_a_release(self):
        for command in ["gh release create v1.2.0", "gh -R juhis5/table-talk release create v1.2.0 --notes x"]:
            with self.subTest(command=command):
                self.assertEqual(bash_block_reason(command), "creating a GitHub release")

    def test_lets_feature_work_and_auto_merge_through(self):
        for command in [
            "gh pr merge --auto --squash 17",
            "gh pr merge 17 --auto --squash --repo juhis5/table-talk",
            "git push -u origin claude/project-thread-n954m5",
            "git push -u origin feature/tab-14-harness",
            "git push -o ci.skip origin main",
            "git tag --list",
            "gh release list",
            "git log --tags",
            "echo 'git push --tags'",
        ]:
            with self.subTest(command=command):
                self.assertIsNone(bash_block_reason(command))


class GuardEditTest(unittest.TestCase):
    root = "/repo"

    def test_blocks_lint_configs_baselines_and_generated_files(self):
        for path in [
            "config/detekt/detekt.yml",
            ".editorconfig",
            "ios/.swiftlint.yml",
            "ios/.swift-format",
            ".codacy.yaml",
            "android/app/lint-baseline.xml",
            "shared/table/detekt-baseline.xml",
            "design/generated/swift/Tokens.swift",
        ]:
            with self.subTest(path=path):
                self.assertIsNotNone(edit_block_reason(os.path.join(self.root, path), self.root))

    def test_lets_code_docs_and_ci_through(self):
        for path in [
            "shared/table/src/commonMain/kotlin/app/tabletalk/table/TableViewModel.kt",
            "design/tokens.json",
            ".github/workflows/ci.yml",
            "docs/workflow/running-the-loop.md",
            "/tmp/notes.md",
        ]:
            with self.subTest(path=path):
                self.assertIsNone(edit_block_reason(os.path.join(self.root, path), self.root))


class HasUnpushedWorkTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.remote = os.path.join(self.tmp.name, "remote.git")
        self.clone = os.path.join(self.tmp.name, "clone")
        self.run_git(self.tmp.name, "init", "-q", "--bare", "-b", "main", self.remote)
        self.run_git(self.tmp.name, "clone", "-q", self.remote, self.clone)
        self.commit("first")
        self.run_git(self.clone, "push", "-q", "-u", "origin", "main")

    def run_git(self, cwd, *args):
        env = dict(os.environ, GIT_AUTHOR_NAME="t", GIT_AUTHOR_EMAIL="t@example.com",
                   GIT_COMMITTER_NAME="t", GIT_COMMITTER_EMAIL="t@example.com")
        subprocess.run(["git", "-c", "core.hooksPath=/dev/null", "-c", "push.negotiate=false", *args], cwd=cwd, env=env, check=True, capture_output=True)

    def commit(self, name):
        with open(os.path.join(self.clone, name), "w", encoding="utf-8") as file:
            file.write(name)
        self.run_git(self.clone, "add", name)
        self.run_git(self.clone, "commit", "-q", "-m", name)

    def test_false_when_everything_is_pushed(self):
        self.assertFalse(has_unpushed_work(self.clone))

    def test_true_with_an_uncommitted_file(self):
        with open(os.path.join(self.clone, "draft"), "w", encoding="utf-8") as file:
            file.write("draft")

        self.assertTrue(has_unpushed_work(self.clone))

    def test_true_with_an_unpushed_commit(self):
        self.commit("second")

        self.assertTrue(has_unpushed_work(self.clone))


if __name__ == "__main__":
    unittest.main()
