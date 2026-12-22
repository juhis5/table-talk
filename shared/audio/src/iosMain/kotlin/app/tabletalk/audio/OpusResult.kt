package app.tabletalk.audio

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import opus.opus_strerror

/** Throws when libopus returned an error, which it reports as a negative [result]. */
@OptIn(ExperimentalForeignApi::class)
internal fun checkOpus(result: Int) = check(result >= 0) { "libopus: ${opus_strerror(result)?.toKString()}" }
