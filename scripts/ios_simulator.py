"""Prints the UDID of an iPhone simulator on the iOS runtime given as the only argument.

Reads `xcrun simctl list devices available --json` on stdin. The snapshot tests compare pixels,
so they run on the iOS version the snapshots were recorded with, never on whatever is newest on
the machine. Used by `just check-ios`.
"""

import json
import sys

RUNTIME_PREFIX = "com.apple.CoreSimulator.SimRuntime.iOS-"


def pick_iphone(devices_by_runtime, ios_version):
    """The UDID of the first iPhone on the iOS runtime for ios_version, such as "26.5", or None."""
    runtime = RUNTIME_PREFIX + ios_version.replace(".", "-")
    for device in devices_by_runtime.get(runtime, []):
        if device["name"].startswith("iPhone"):
            return device["udid"]
    return None


def main():
    if len(sys.argv) != 2:
        sys.exit("usage: ios_simulator.py IOS_VERSION < simctl-devices.json")
    ios_version = sys.argv[1]
    udid = pick_iphone(json.load(sys.stdin)["devices"], ios_version)
    if udid is None:
        sys.exit(f"ios_simulator: no iPhone simulator on iOS {ios_version}; install that runtime in Xcode")
    print(udid)


if __name__ == "__main__":
    main()
