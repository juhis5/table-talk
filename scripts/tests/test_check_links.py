"""Tests for scripts/check_links.py: relative links in markdown must point at real files."""

import tempfile
import unittest
from pathlib import Path

from check_links import broken_links


class BrokenLinksTest(unittest.TestCase):
    def setUp(self):
        self.root = Path(tempfile.mkdtemp())
        (self.root / "docs").mkdir()
        (self.root / "docs" / "a.md").write_text("# A\n")

    def write(self, text):
        page = self.root / "README.md"
        page.write_text(text)
        return page

    def test_existing_file_is_fine(self):
        self.assertEqual(broken_links(self.write("[a](docs/a.md)")), [])

    def test_missing_file_is_reported(self):
        self.assertEqual(broken_links(self.write("see [b](docs/b.md)")), ["docs/b.md"])

    def test_anchor_on_existing_file_is_fine(self):
        self.assertEqual(broken_links(self.write("[a](docs/a.md#a)")), [])

    def test_external_and_same_page_links_are_skipped(self):
        page = self.write("[x](https://example.com) [y](#top) [m](mailto:x@example.com)")
        self.assertEqual(broken_links(page), [])

    def test_indented_code_block_does_not_hide_later_links(self):
        page = self.write("- item\n\n  ```text\n  code\n  ```\n\n[b](docs/b.md)\n")
        self.assertEqual(broken_links(page), ["docs/b.md"])

    def test_links_inside_code_blocks_are_skipped(self):
        self.assertEqual(broken_links(self.write("```\n[b](docs/b.md)\n```\n")), [])

    def test_link_with_title_is_checked(self):
        page = self.write('[a](docs/a.md "A") [b](docs/b.md "B")')
        self.assertEqual(broken_links(page), ["docs/b.md"])

    def test_query_is_ignored_for_the_path(self):
        self.assertEqual(broken_links(self.write("[a](docs/a.md?plain=1#L2)")), [])

    def test_links_inside_tilde_blocks_are_skipped(self):
        self.assertEqual(broken_links(self.write("~~~\n[b](docs/b.md)\n~~~\n")), [])

    def test_shorter_fence_inside_a_longer_block_does_not_close_it(self):
        page = self.write("````md\n```\n[b](docs/b.md)\n```\n````\n[c](docs/c.md)\n")
        self.assertEqual(broken_links(page), ["docs/c.md"])

    def test_angle_bracket_destination_is_checked_without_brackets(self):
        self.assertEqual(broken_links(self.write("[a](<docs/a.md>) [b](<docs/b.md>)")), ["docs/b.md"])

    def test_inline_code_with_three_backticks_does_not_open_a_block(self):
        self.assertEqual(broken_links(self.write("```example```\n[b](docs/b.md)\n")), ["docs/b.md"])
