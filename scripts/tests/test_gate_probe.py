"""TAB-17 probe: a deliberate failure to prove the hygiene gate. Removed after the run."""

import unittest


class GateProbeTest(unittest.TestCase):
    def test_fails_on_purpose(self) -> None:
        self.assertEqual(1, 2)
