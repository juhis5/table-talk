# Protocol

The wire format of a packet between participants at a table. The code is in `shared/protocol`; the
golden fixtures in its `commonTest` pin the exact bytes.

A packet is an 9-byte header followed by the payload, one Opus frame. Version 1:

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

## Changing the format

A change to the layout bumps the version byte and adds new fixtures. Keep the old fixtures for as
long as old versions must still be read.
