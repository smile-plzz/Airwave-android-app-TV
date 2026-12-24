package io.github.smileplzz.airwave.core.player

/** Why playback stopped, in terms the viewer can act on. */
enum class PlaybackProblem {
    /** No connection on this device. */
    OFFLINE,

    /** The stream did not start or stalled for too long. */
    TIMEOUT,

    /** The server could not be reached or dropped the connection. */
    UNREACHABLE,

    /** The server refused: removed, private or geo-restricted. */
    REFUSED,

    /** The stream arrived but this device cannot decode it. */
    UNSUPPORTED,
}

sealed interface RecoveryAction {
    data class Retry(val delayMs: Long, val attempt: Int) : RecoveryAction
    data object NextFeed : RecoveryAction
    data object WaitForNetwork : RecoveryAction
    data object GiveUp : RecoveryAction
}

/**
 * Decides what to do after a playback failure. Transient problems are retried with increasing delays,
 * permanent ones move straight to another feed, and nothing loops forever.
 */
class RecoveryPolicy(private val delaysMs: List<Long> = listOf(1_000, 3_000)) {

    private var retries = 0
    private var otherFeeds = 0

    fun start(otherFeeds: Int) {
        this.otherFeeds = otherFeeds
        retries = 0
    }

    /** Call once playback has been stable, so a later hiccup gets a full set of retries again. */
    fun onStable() {
        retries = 0
    }

    fun onFailure(problem: PlaybackProblem): RecoveryAction = when {
        problem == PlaybackProblem.OFFLINE -> RecoveryAction.WaitForNetwork
        retries < allowedRetries(problem) -> RecoveryAction.Retry(delaysMs[retries], ++retries)
        otherFeeds > 0 -> {
            otherFeeds--
            retries = 0
            RecoveryAction.NextFeed
        }
        else -> RecoveryAction.GiveUp
    }

    /** A timeout has already cost the viewer a long wait, so it only gets one more try. */
    private fun allowedRetries(problem: PlaybackProblem): Int = when (problem) {
        PlaybackProblem.UNREACHABLE -> delaysMs.size
        PlaybackProblem.TIMEOUT -> 1
        else -> 0
    }
}
