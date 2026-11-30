"""Tests for scripts/agent_hooks.py: the guards block tags, releases and config edits, and nothing else."""

import json
import os
import subprocess
import sys
import tempfile
import unittest

from agent_hooks import (
    bash_block_reason,
    pushes_a_tag,
    edit_block_reason,
    has_unpushed_work,
    is_read_only,
    repo_root,
    should_check_on_stop,
)

HOOKS = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "agent_hooks.py")


def run_git(cwd, *args):
    env = dict(os.environ, GIT_AUTHOR_NAME="t", GIT_AUTHOR_EMAIL="t@example.com",
               GIT_COMMITTER_NAME="t", GIT_COMMITTER_EMAIL="t@example.com")
    subprocess.run(["git", "-c", "core.hooksPath=/dev/null", "-c", "push.negotiate=false", *args],
                   cwd=cwd, env=env, check=True, capture_output=True)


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
            "git fetch\ngit push --tags",
            "env git push --tags",
            "time git push origin v1.2.0",
            "echo `git push --tags`",
            "echo $(git push origin v1.2.0)",
            "echo `` && git push --tags",
            "env -u UNUSED git push --tags",
            "env -S 'git push --tags'",
            "env --split-string='git push origin v1.2.0'",
            "env -S 'git push' origin --tags",
            "env -S'git push --tags'",
            "env -iS 'git push --tags'",
            "env --split='git push --tags'",
            "env -uSHELL git push --tags",
            "git push --repo=origin refs/tags/v1.2.0",
            "git push --repo origin v1.2.0",
        ]:
            with self.subTest(command=command):
                self.assertEqual(bash_block_reason(command), "pushing a tag")

    def test_blocks_creating_a_release(self):
        for command in ["gh release create v1.2.0", "env -u UNUSED gh release create v1.2.0", "gh -R juhis5/table-talk release create v1.2.0 --notes x",
                        "env -S 'gh release' create v1", "env --split-str 'gh release create v1'"]:
            with self.subTest(command=command):
                self.assertEqual(bash_block_reason(command), "creating a GitHub release")

    def test_lets_feature_work_and_auto_merge_through(self):
        for command in [
            "gh pr merge --auto --squash 17",
            "gh pr merge 17 --auto --squash --repo juhis5/table-talk",
            "git push -u origin claude/project-thread-n954m5",
            "git push -u origin feature/tab-14-harness",
            "git push --repo=origin feature/tab-14-harness",
            "env -u UNUSED gh pr merge --auto --squash 18",
            "git push -o ci.skip origin main",
            "git tag --list",
            "gh release list",
            "git log --tags",
            "echo 'git push --tags'",
            "git commit -m 'Release notes\n\ngit push --tags is the owner\'s job'",
        ]:
            with self.subTest(command=command):
                self.assertIsNone(bash_block_reason(command))


class LocalTagTest(unittest.TestCase):
    def test_blocks_a_short_name_that_is_a_local_tag(self):
        self.assertTrue(pushes_a_tag(["origin", "release-foo"], is_tag=lambda name: name == "release-foo"))

    def test_lets_a_branch_through(self):
        self.assertFalse(pushes_a_tag(["-u", "origin", "feature/x"], is_tag=lambda name: False))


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
            "/elsewhere/notes.md",
        ]:
            with self.subTest(path=path):
                self.assertIsNone(edit_block_reason(os.path.join(self.root, path), self.root))


class HasUnpushedWorkTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.remote = os.path.join(self.tmp.name, "remote.git")
        self.clone = os.path.join(self.tmp.name, "clone")
        run_git(self.tmp.name, "init", "-q", "--bare", "-b", "main", self.remote)
        run_git(self.tmp.name, "clone", "-q", self.remote, self.clone)
        self.commit("first")
        run_git(self.clone, "push", "-q", "-u", "origin", "main")

    def commit(self, name):
        with open(os.path.join(self.clone, name), "w", encoding="utf-8") as file:
            file.write(name)
        run_git(self.clone, "add", name)
        run_git(self.clone, "commit", "-q", "-m", name)

    def test_false_when_everything_is_pushed(self):
        self.assertFalse(has_unpushed_work(self.clone))

    def test_true_with_an_uncommitted_file(self):
        with open(os.path.join(self.clone, "draft"), "w", encoding="utf-8") as file:
            file.write("draft")

        self.assertTrue(has_unpushed_work(self.clone))

    def test_true_with_an_unpushed_commit(self):
        self.commit("second")

        self.assertTrue(has_unpushed_work(self.clone))


class ReviewerBashTest(unittest.TestCase):
    def test_lets_reading_through(self):
        for command in ["git diff origin/main...HEAD", "git -C /repo log --oneline -5",
                        "cat docs/REVIEW-CHECKLIST.md | head -40", "rg -n agent_hooks scripts"]:
            with self.subTest(command=command):
                self.assertTrue(is_read_only(command))

    def test_blocks_anything_that_writes(self):
        for command in ["git commit -am x", "git push", "just fix", "echo x > ios/.swiftlint.yml",
                        "sed -i s/a/b/ README.md", "git diff && rm -rf build", "gh pr comment 18 -b x", "",
                        "just check", "git diff &> notes", "git diff --output=notes", "cat README.md `touch x`",
                        "cat $(touch x)", "git -c diff.external='touch x' diff --ext-diff HEAD~1 HEAD",
                        "GIT_EXTERNAL_DIFF=x git diff", "git --namespace diff -c diff.external=x diff --ext-diff",
                        "git --config-env=diff.external=X diff",
                        "env -S 'git diff' --output=notes", "env -S'touch reviewer-wrote' cat README.md",
                        "env --split='touch reviewer-wrote' cat README.md", "env -uScat touch reviewer-wrote"]:
            with self.subTest(command=command):
                self.assertFalse(is_read_only(command))


class StopTest(unittest.TestCase):
    root = os.getcwd()

    def test_skips_when_already_continuing_because_of_this_hook(self):
        self.assertFalse(should_check_on_stop({"hook_event_name": "Stop", "stop_hook_active": True}, self.root))

    def test_skips_subagents_other_than_implementers(self):
        for agent_type in ["reviewer", "researcher", ""]:
            with self.subTest(agent_type=agent_type):
                payload = {"hook_event_name": "SubagentStop", "agent_type": agent_type}
                self.assertFalse(should_check_on_stop(payload, self.root))


class WorktreeTest(unittest.TestCase):
    """Implementers edit in their own worktree, so the guard finds the repo from the edited file."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.repo = os.path.join(self.tmp.name, "repo")
        os.makedirs(os.path.join(self.repo, "config", "detekt"))
        with open(os.path.join(self.repo, "config", "detekt", "detekt.yml"), "w", encoding="utf-8") as file:
            file.write("rules")
        run_git(self.tmp.name, "init", "-q", "-b", "main", self.repo)
        run_git(self.repo, "add", ".")
        run_git(self.repo, "commit", "-q", "-m", "first")
        self.worktree = os.path.join(self.repo, ".claude", "worktrees", "tab-1")
        run_git(self.repo, "worktree", "add", "-q", "-b", "tab-1", self.worktree)

    def test_finds_the_worktree_as_the_root(self):
        path = os.path.join(self.worktree, "config", "detekt", "detekt.yml")

        self.assertEqual(os.path.realpath(repo_root(path)), os.path.realpath(self.worktree))

    def test_blocks_pushing_a_local_tag_by_its_short_name(self):
        run_git(self.repo, "tag", "release-foo")
        payload = {"tool_input": {"command": "git push origin release-foo"}}

        result = subprocess.run([sys.executable, HOOKS, "guard-bash"], input=json.dumps(payload), cwd=self.repo,
                                capture_output=True, text=True, check=False)

        self.assertEqual(result.returncode, 2)

    def test_blocks_a_lint_config_edit_inside_the_worktree(self):
        payload = {"tool_input": {"file_path": os.path.join(self.worktree, "config", "detekt", "detekt.yml")}}

        result = subprocess.run([sys.executable, HOOKS, "guard-edit"], input=json.dumps(payload),
                                capture_output=True, text=True, check=False)

        self.assertEqual(result.returncode, 2)
        self.assertIn("config/detekt/detekt.yml holds the detekt rules", result.stderr)


if __name__ == "__main__":
    unittest.main()
