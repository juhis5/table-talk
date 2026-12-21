# Protocol

The wire formats between participants at a table: the packet, and the invite payload in the QR
code. The packet code is in `shared/protocol`; the golden fixtures in its `commonTest` pin the exact
bytes. The invite payload code is in `shared/transport`.

A packet is a 9-byte header followed by the payload, one Opus frame. Version 1:

| Bytes | Field | Type | Meaning |
|---|---|---|---|
| 0 | version | unsigned 8-bit | Always 1 |
| 1 | flags | unsigned 8-bit | Bit flags; none are defined yet |
| 2 | sender id | unsigned 8-bit | The sender's number at the table, assigned by the host |
| 3-4 | sequence number | unsigned 16-bit | Grows by 1 per packet from that sender |
| 5-8 | timestamp | unsigned 32-bit | Position of the frame on the sender's audio clock, in 48 kHz samples |

All multi-byte fields are big-endian (network order).

Senders write 0 in flags and a receiver keeps whatever bits arrive, so a later build can define a
bit without bumping the version.

## Wrapping

The sequence number goes from 65535 to 0. The timestamp goes from 0xFFFFFFFF to 0. Compare them
with wrap-aware arithmetic, never as plain integers.

## Reading

A receiver drops input shorter than 9 bytes and input with a version it doesn't read.

## Invite payload

The text in the invite QR code, read by `InvitePayload` in `shared/transport`. It is a URI:
`tabletalk:join?v=1&t=<transport>&<field>=<value>&...&end=1`.

| `t` | Transport | Fields |
|---|---|---|
| `hotspot` | Android LocalOnlyHotspot | `ssid` (not empty), `pw` (may be empty), `ip` (not empty), `port` (1-65535) |
| `aware` | Wi-Fi Aware | `svc`, the service name (not empty) |
| `p2p` | Apple peer-to-peer Wi-Fi | `svc`, the service name (not empty) |

Values are UTF-8, percent-encoded: every byte except `A-Z a-z 0-9 - . _ ~` is written as `%XX`.
A reader rejects text with another scheme, a `v` other than 1, an unknown `t`, a missing field,
a bad port, a bad escape or a raw non-ASCII character, and ignores fields it doesn't know. If a key
appears twice, the first one wins.

The last field is always `end=1`. A reader rejects text that doesn't end with it as truncated, so a
cut inside the last value can't read as a different invite. Example:
`tabletalk:join?v=1&t=aware&svc=table-talk&end=1`.

## Changing the format

A change to the layout bumps the version byte and adds new fixtures. Keep the old fixtures for as
long as old versions must still be read.
