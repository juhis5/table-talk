package app.tabletalk.audio

import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ShortVar
import kotlinx.cinterop.get
import kotlinx.cinterop.set

// Swift can read a KotlinShortArray only one element per call, so the iOS adapters cross the
// language boundary once per frame through these. Named to stay clear of Objective-C's "copy" family.

/** Copies every sample to [destination], which must have room for [ShortArray.size] of them. */
@OptIn(ExperimentalForeignApi::class)
fun ShortArray.writeTo(destination: CPointer<ShortVar>) {
    for (index in indices) destination[index] = this[index]
}

/** Overwrites every sample from [source], which must hold at least [ShortArray.size] of them. */
@OptIn(ExperimentalForeignApi::class)
fun ShortArray.readFrom(source: CPointer<ShortVar>) {
    for (index in indices) this[index] = source[index]
}
