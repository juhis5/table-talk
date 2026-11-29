"""Tests for scripts/check_pr_title.py: PR titles become squash commits, so they follow
Conventional Commits (docs/WRITING.md)."""

import unittest

from check_pr_title import problem


class ProblemTest(unittest.TestCase):
    def test_valid_titles(self):
        for title in [
            "feat: add jitter buffer",
            "fix(android): stop crash on hotspot loss",
            "docs(adr): record Phase 1 decisions",
            "feat!: change packet header",
            "build(deps): bump detekt",
        ]:
            with self.subTest(title):
                self.assertIsNone(problem(title))

    def test_invalid_titles(self):
        for title in [
            "Add jitter buffer",
            "feature: add jitter buffer",
            "feat:add jitter buffer",
            "feat: Add jitter buffer.",
            "fix: " + "x" * 80,
            "fix: ",
            "fix:  leading space",
        ]:
            with self.subTest(title):
                self.assertIsNotNone(problem(title))

    def test_git_merge_and_revert_messages_pass_only_as_commits(self):
        for message in [
            "Merge branch 'main' into feature/TAB-12-jitter",
            "Merge tags 'v1' and 'v2'",
            'Revert "feat: add jitter buffer"',
        ]:
            with self.subTest(message):
                self.assertIsNone(problem(message, commit=True))
                self.assertIsNotNone(problem(message))

    def test_hand_written_merge_or_revert_subjects_still_fail_as_commits(self):
        for message in ["Merge stuff", "Revert things", 'Revert "unterminated']:
            with self.subTest(message):
                self.assertIsNotNone(problem(message, commit=True))
