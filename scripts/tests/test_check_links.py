"""Tests for scripts/check_links.py: relative links in markdown must point at real files."""

import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from check_links import broken_links  # noqa: E402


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


if __name__ == "__main__":
    unittest.main()
