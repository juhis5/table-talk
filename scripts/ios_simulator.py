"""Prints the UDID of an iPhone simulator on the newest installed iOS runtime.

Reads `xcrun simctl list devices available --json` on stdin. The newest runtime keeps the
snapshot tests on the iOS version CI records them with. Used by `just check-ios`.
"""

import json
import sys

RUNTIME_MARKER = ".iOS-"


def runtime_version(runtime):
    """The version in a runtime id such as com.apple.CoreSimulator.SimRuntime.iOS-26-1, as numbers."""
    return [int(part) for part in runtime.rsplit(RUNTIME_MARKER, 1)[1].split("-")]


def pick_iphone(devices_by_runtime):
    """The UDID of the first iPhone on the newest iOS runtime that has one, or None."""
    runtimes = sorted((r for r in devices_by_runtime if RUNTIME_MARKER in r), key=runtime_version, reverse=True)
    for runtime in runtimes:
        for device in devices_by_runtime[runtime]:
            if device["name"].startswith("iPhone"):
                return device["udid"]
    return None


def main():
    udid = pick_iphone(json.load(sys.stdin)["devices"])
    if udid is None:
        sys.exit("ios_simulator: no available iPhone simulator; install an iOS runtime in Xcode")
    print(udid)


if __name__ == "__main__":
    main()
