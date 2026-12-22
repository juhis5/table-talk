package app.tabletalk.session

/**
 * Calls [release] on every item even when one throws, then rethrows the first failure, so one
 * stuck resource can't keep the others from being freed.
 */
internal fun <T> Iterable<T>.releaseEach(release: (T) -> Unit) {
    var firstFailure: Throwable? = null
    for (item in this) {
        val failure = runCatching { release(item) }.exceptionOrNull()
        if (firstFailure == null) firstFailure = failure
    }
    firstFailure?.let { throw it }
}

/** Runs every one of [steps] even when one throws, then rethrows the first failure. */
internal fun releaseAll(vararg steps: () -> Unit) = steps.asList().releaseEach { it() }
