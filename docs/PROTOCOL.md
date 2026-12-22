# Protocol

The wire format of a packet between participants at a table. The code is in `shared/protocol`; the
golden fixtures in its `commonTest` pin the exact bytes.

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
also arrive out of order and a welcome has no revision, so a guest applies every welcome it reads;
the next repeat corrects a stale one. There is no leave message: a guest leaves by closing its
transport.

## Changing the format

A change to the layout bumps the version byte and adds new fixtures. Keep the old fixtures for as
long as old versions must still be read.
