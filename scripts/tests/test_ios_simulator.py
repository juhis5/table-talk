"""Tests for scripts/ios_simulator.py: snapshot tests run on an iPhone with the newest iOS."""

import unittest

from ios_simulator import pick_iphone


def device(name, udid):
    return {"name": name, "udid": udid}


class PickIphoneTest(unittest.TestCase):
    def test_picks_an_iphone_on_the_newest_ios_runtime(self):
        devices = {
            "com.apple.CoreSimulator.SimRuntime.iOS-9-3": [device("iPhone 6", "old")],
            "com.apple.CoreSimulator.SimRuntime.iOS-26-1": [device("iPad Air", "ipad"), device("iPhone 17", "new")],
            "com.apple.CoreSimulator.SimRuntime.iOS-26-0": [device("iPhone 16", "older")],
            "com.apple.CoreSimulator.SimRuntime.watchOS-26-1": [device("iPhone-shaped watch", "watch")],
        }

        self.assertEqual(pick_iphone(devices), "new")

    def test_falls_back_to_an_older_runtime_when_the_newest_has_no_iphone(self):
        devices = {
            "com.apple.CoreSimulator.SimRuntime.iOS-26-1": [device("iPad Air", "ipad")],
            "com.apple.CoreSimulator.SimRuntime.iOS-26-0": [device("iPhone 16", "older")],
        }

        self.assertEqual(pick_iphone(devices), "older")

    def test_none_without_an_iphone(self):
        self.assertIsNone(pick_iphone({"com.apple.CoreSimulator.SimRuntime.iOS-26-1": []}))


if __name__ == "__main__":
    unittest.main()
