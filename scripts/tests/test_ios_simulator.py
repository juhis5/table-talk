"""Tests for scripts/ios_simulator.py: snapshot tests run on an iPhone with the recording iOS version."""

import unittest

from ios_simulator import pick_iphone


def device(name, udid):
    return {"name": name, "udid": udid}


class PickIphoneTest(unittest.TestCase):
    def test_picks_an_iphone_on_the_requested_runtime_even_when_a_newer_one_exists(self):
        devices = {
            "com.apple.CoreSimulator.SimRuntime.iOS-26-6": [device("iPhone 17", "newer")],
            "com.apple.CoreSimulator.SimRuntime.iOS-26-5": [device("iPad Air", "ipad"), device("iPhone 17 Pro", "pinned")],
            "com.apple.CoreSimulator.SimRuntime.watchOS-26-5": [device("iPhone-shaped watch", "watch")],
        }

        self.assertEqual(pick_iphone(devices, "26.5"), "pinned")

    def test_none_when_the_requested_runtime_is_missing(self):
        devices = {"com.apple.CoreSimulator.SimRuntime.iOS-26-6": [device("iPhone 17", "newer")]}

        self.assertIsNone(pick_iphone(devices, "26.5"))

    def test_none_when_the_requested_runtime_has_no_iphone(self):
        devices = {"com.apple.CoreSimulator.SimRuntime.iOS-26-5": [device("iPad Air", "ipad")]}

        self.assertIsNone(pick_iphone(devices, "26.5"))


if __name__ == "__main__":
    unittest.main()
