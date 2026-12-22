package app.tabletalk.jitter

private const val SEQUENCE_RANGE = 0x10000
private const val TIMESTAMP_RANGE = 0x100000000L

/** The widest gap, in sequence numbers, that [sequenceDistance] still orders correctly. */
internal const val MAX_SEQUENCE_GAP = SEQUENCE_RANGE / 2 - 1

/** The widest gap, in samples, that [timestampDistance] still orders correctly. */
internal const val MAX_TIMESTAMP_GAP = TIMESTAMP_RANGE / 2 - 1

/** The sequence number after [sequence]: `(n + 1) mod 65536`, so 65535 is followed by 0. */
internal fun nextSequence(sequence: Int): Int = (sequence + 1) and (SEQUENCE_RANGE - 1)

/**
 * Signed distance from [from] to [to] on the 16-bit sequence circle: positive when [to] is later.
 *
 * PROTOCOL.md "Wrapping" asks for wrap-aware arithmetic; this is the usual way to do it. A value
 * less than half a circle ahead counts as later and anything else as earlier, so it is only
 * consistent for values less than half a circle apart.
 */
internal fun sequenceDistance(
    from: Int,
    to: Int,
): Int {
    val forward = (to - from) and (SEQUENCE_RANGE - 1)
    return if (forward >= SEQUENCE_RANGE / 2) forward - SEQUENCE_RANGE else forward
}

/** Signed distance from [from] to [to] on the 32-bit timestamp circle: positive when [to] is later. */
internal fun timestampDistance(
    from: Long,
    to: Long,
): Long {
    val forward = (to - from) and (TIMESTAMP_RANGE - 1)
    return if (forward >= TIMESTAMP_RANGE / 2) forward - TIMESTAMP_RANGE else forward
}
