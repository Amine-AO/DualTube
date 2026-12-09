package net.umnia.dualtube

/**
 * Runs [block]. After a failure that [again] accepts, waits the next of [waitsMs] and
 * tries once more; after the last wait the failure is the caller's.
 */
fun <T> retrying(
    waitsMs: List<Long>,
    again: (Exception) -> Boolean,
    pause: (Long) -> Unit = { Thread.sleep(it) },
    block: () -> T,
): T {
    for (wait in waitsMs) {
        try {
            return block()
        } catch (e: Exception) {
            if (!again(e)) throw e
        }
        pause(wait)
    }
    return block()
}
