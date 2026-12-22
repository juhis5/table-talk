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

## Control messages

A control message sets up the table instead of carrying audio. Its first byte is 0x81 and byte 1 is
the type. A receiver reads the first byte to tell the two kinds apart: 1 is an audio packet, 0x81 is
a control message, and anything else is dropped. The audio decoder already drops a control message,
as too short or as unknown version 0x81, and the control decoder drops anything that doesn't start
with 0x81, so neither reads the other's bytes.

Names are UTF-8, 1 to 32 bytes. Sender ids are 0 to 255.

**Hello** (type 1, guest to host):

| Bytes | Field | Meaning |
|---|---|---|
| 0 | marker | 0x81 |
| 1 | type | 1 |
| 2 | name length | 1 to 32, in bytes |
| 3- | name | UTF-8 |

**Welcome** (type 2, host to guest):

| Bytes | Field | Meaning |
|---|---|---|
| 0 | marker | 0x81 |
| 1 | type | 2 |
| 2 | sender id | The guest's own sender id |
| 3 | roster count | Number of entries that follow, 0 to 255 |
| 4- | entries | Per participant: sender id (1 byte), name length (1 byte, 1 to 32), name (UTF-8) |

A receiver drops a control message that is shorter than its fields say, has bytes left over, has a
roster count that doesn't match its entries, has a name length outside 1 to 32 or a name that isn't
valid UTF-8, or has an unknown type.

### Delivery

Datagrams can be lost. The guest repeats hello every 250 ms until a welcome arrives. The host sends
each guest a fresh welcome whenever the roster changes, so there is no separate roster message, and
repeats the current one every second so a lost welcome doesn't leave a guest stale. Datagrams can
also arrive out of order and a welcome has no revision, so a guest applies every welcome that keeps
its sender id and lists it; a later repeat corrects a stale one, as long as one gets through. There is no leave message: a guest leaves by closing its
transport.

## Invite payload

The text in the invite QR code, read by `InvitePayload` in `shared/transport`. It is a URI:
`tabletalk:join?v=1&t=<transport>&<field>=<value>&...&end=1`.

| `t` | Transport | Fields |
|---|---|---|
| `hotspot` | Android LocalOnlyHotspot | `ssid` (1-32 bytes of UTF-8), `pw` (may be empty), `ip` (not empty), `port` (1-65535) |
| `aware` | Wi-Fi Aware | `svc`, the service name (not empty) |
| `p2p` | Apple peer-to-peer Wi-Fi | `svc`, the service name (not empty) |

Values are UTF-8, percent-encoded: every byte except `A-Z a-z 0-9 - . _ ~` is written as `%XX`.
A reader rejects text with another scheme, a `v` other than 1, an unknown `t`, a missing field,
an SSID over 32 bytes, a bad port, a field without `key=`, a bad escape or a raw non-ASCII
character, and ignores fields it doesn't know. If a key appears twice, the first one wins.

The last field is always `end=1`. A reader rejects text that doesn't end with it as truncated, so a
cut inside the last value can't read as a different invite. Example:
`tabletalk:join?v=1&t=aware&svc=table-talk&end=1`.

## Changing the format

A change to the packet layout bumps its version byte and adds new fixtures. A change to the invite
payload bumps its `v` field and adds test cases for the new version. Keep the old fixtures and cases
for as long as old versions must still be read.
