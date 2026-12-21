package app.tabletalk.jitter

private const val SEQUENCE_RANGE = 0x10000
private const val TIMESTAMP_RANGE = 0x100000000L

// Half-range comparison from docs/PROTOCOL.md "Wrapping": a value less than half a circle ahead is later.

/** Signed distance from [from] to [to] on the 16-bit sequence circle: positive when [to] is later. */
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
