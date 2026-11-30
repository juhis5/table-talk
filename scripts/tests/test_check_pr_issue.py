"""Tests for scripts/check_pr_issue.py: every PR description links its Linear issue
(docs/WRITING.md)."""

import unittest

from check_pr_issue import has_issue_link


class HasIssueLinkTest(unittest.TestCase):
    def test_accepts_a_closing_or_referencing_link(self):
        for body in [
            "Fixes TAB-12",
            "Refs TAB-3",
            "## Why\n\nThe hotspot drops on lock.\n\nFixes TAB-12\n\n## What changed",
            "fixes tab-12",
        ]:
            with self.subTest(body):
                self.assertTrue(has_issue_link(body))

    def test_rejects_a_missing_or_unfinished_link(self):
        for body in [
            "",
            "## Why\n\nNo link here.",
            "Fixes TAB-",
            "Fixes TAB-n",
            "Refs TAB-12a",
            "See TAB-12",
        ]:
            with self.subTest(body):
                self.assertFalse(has_issue_link(body))

    def test_ignores_links_inside_html_comments(self):
        for body in [
            "<!-- Fixes TAB-12 -->",
            "<!--\nFixes TAB-12\n-->\nFixes TAB-",
            "Why\n<!--\nFixes TAB-12",
        ]:
            with self.subTest(body):
                self.assertFalse(has_issue_link(body))
