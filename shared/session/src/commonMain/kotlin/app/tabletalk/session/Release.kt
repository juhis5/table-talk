package app.tabletalk.session

/**
 * Calls [release] on every item even when one throws, then rethrows the first failure, so one
 * stuck resource can't keep the others from being freed. A fatal [Error] wins over an earlier
 * ordinary exception, so it is never swallowed.
 */
internal fun <T> Iterable<T>.releaseEach(release: (T) -> Unit) {
    var kept: Throwable? = null
    for (item in this) {
        val failure = runCatching { release(item) }.exceptionOrNull()
        if (kept == null || (kept !is Error && failure is Error)) kept = failure ?: kept
    }
    kept?.let { throw it }
}

/** Runs every one of [steps] even when one throws, then rethrows the first failure. */
internal fun releaseAll(vararg steps: () -> Unit) = steps.asList().releaseEach { it() }
