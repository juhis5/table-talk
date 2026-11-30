# Table-talk

The words we use for the people, phones and audio in a Table-talk conversation. Code, docs,
issues and UI text use these terms; [CODE-STANDARD.md](docs/CODE-STANDARD.md) says the glossary
wins over invented synonyms.

## People and phones

**Table**:
A group of nearby phones joined into one voice conversation. One **Participant** starts it from
their phone, which becomes the **Host**, and the others join; it ends when the host stops it.
_Avoid_: Room, channel, call, group

**Participant**:
A person at a **Table**, shown to the others by name. Each phone at a table carries exactly one
participant.
_Avoid_: User, member, peer, guest (for everyone)

**Roster**:
The list of **Participants** at a **Table**, as one phone currently knows it.
_Avoid_: Member list, peer list

**Host**:
The phone that started the **Table**. Every **Guest** connects only to it, and it **Relays**
their **Packets**.
_Avoid_: Server, master, owner, leader

**Guest**:
Any phone at a **Table** other than its **Host**.
_Avoid_: Client, slave, joiner

**Talker**:
A **Participant** who is speaking right now.
_Avoid_: Speaker (that is the loudspeaker), active participant

**Session**:
One phone's time at one **Table**, from joining (or starting) it to leaving it. Reconnecting
over the same **Transport** keeps the same session.
_Avoid_: Using session as a synonym for **Table**, audio session (the platform's audio setup)

## Joining

**Invite**:
What a **Guest** needs to join a **Table**: which **Transport** it uses and how to reach the
**Host**. It is usually shown as a QR code.
_Avoid_: Join code, link, ticket

**Transport**:
The kind of local wireless link a **Table** runs over: an Android hotspot, Wi-Fi Aware, or
Apple peer-to-peer Wi-Fi. A table keeps one transport from start to end.
_Avoid_: Connection type, network, channel

## Audio

**Frame**:
One short, encoded slice of one **Participant's** voice: the unit that is encoded, sent and
decoded.
_Avoid_: Chunk, buffer, sample (a sample is a single audio value)

**Packet**:
One datagram on the **Transport**: a header that includes its sending **Participant**,
**Sequence number** and **Timestamp**, followed by one **Frame**.
_Avoid_: Message, datagram (outside transport code), frame

**Sequence number**:
The counter in each **Packet** that a sender increases by one per packet, so a receiver can see
loss and reordering.
_Avoid_: Packet id, index

**Timestamp**:
The position of a **Packet's** **Frame** on its sender's audio clock, counted in samples. It
says when the frame should play relative to the sender's other frames.
_Avoid_: Time, wall-clock time

**Jitter buffer**:
The short queue on a receiving phone that holds each sender's **Frames** briefly and puts them
back in order, so uneven arrival doesn't become choppy audio.
_Avoid_: Receive buffer, delay buffer

**Playout**:
Taking **Frames** out of the **Jitter buffer** at a steady pace to be decoded and played.
_Avoid_: Playback (for this step), rendering

**Mix**:
The single audio stream a phone plays: every other **Participant's** decoded voice added
together, never the phone's own.
_Avoid_: Merge, blend

**Relay**:
What the **Host** does with a **Guest's** **Packet**: send it unchanged to every other **Guest**,
without decoding it.
_Avoid_: Broadcast, rebroadcast, mixing on the host
