package io.github.smileplzz.airwave.player

import io.github.smileplzz.airwave.core.player.PlaybackProblem.OFFLINE
import io.github.smileplzz.airwave.core.player.PlaybackProblem.REFUSED
import io.github.smileplzz.airwave.core.player.PlaybackProblem.TIMEOUT
import io.github.smileplzz.airwave.core.player.PlaybackProblem.UNREACHABLE
import io.github.smileplzz.airwave.core.player.PlaybackProblem.UNSUPPORTED
import io.github.smileplzz.airwave.core.player.PlaybackQueue
import io.github.smileplzz.airwave.core.player.RecoveryAction.GiveUp
import io.github.smileplzz.airwave.core.player.RecoveryAction.NextFeed
import io.github.smileplzz.airwave.core.player.RecoveryAction.Retry
import io.github.smileplzz.airwave.core.player.RecoveryAction.WaitForNetwork
import io.github.smileplzz.airwave.core.player.RecoveryPolicy
import io.github.smileplzz.airwave.domain.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Test

class RecoveryPolicyTest {

    private fun policy(otherFeeds: Int = 0) = RecoveryPolicy(listOf(1_000, 3_000)).apply { start(otherFeeds) }

    @Test
    fun `backs off, tries each other feed, then gives up`() {
        val policy = policy(otherFeeds = 1)
        val actions = List(6) { policy.onFailure(UNREACHABLE) }
        assertEquals(listOf(Retry(1_000, 1), Retry(3_000, 2), NextFeed, Retry(1_000, 1), Retry(3_000, 2), GiveUp), actions)
    }

    @Test
    fun `does not retry what cannot succeed`() {
        assertEquals(GiveUp, policy().onFailure(REFUSED))
        assertEquals(GiveUp, policy().onFailure(UNSUPPORTED))
        assertEquals(NextFeed, policy(otherFeeds = 1).onFailure(REFUSED))
    }

    @Test
    fun `a timeout is retried once`() {
        val policy = policy()
        assertEquals(listOf(Retry(1_000, 1), GiveUp), List(2) { policy.onFailure(TIMEOUT) })
    }

    @Test
    fun `being offline waits and does not use up retries`() {
        val policy = policy()
        repeat(5) { assertEquals(WaitForNetwork, policy.onFailure(OFFLINE)) }
        assertEquals(Retry(1_000, 1), policy.onFailure(UNREACHABLE))
    }

    @Test
    fun `stable playback restores the retries`() {
        val policy = policy()
        policy.onFailure(UNREACHABLE)
        policy.onFailure(UNREACHABLE)
        policy.onStable()
        assertEquals(Retry(1_000, 1), policy.onFailure(UNREACHABLE))
    }
}

class PlaybackQueueTest {

    private val channels = listOf("a", "b", "c").map { Channel(it, it, it, "https://example.com/$it") }

    @Test
    fun `wraps in both directions`() {
        val queue = PlaybackQueue().also { it.start(channels, channels[0]) }
        assertEquals("c", queue.step(channels[0], -1).id)
        assertEquals("a", queue.step(channels[2], 1).id)
    }

    @Test
    fun `a channel from outside the list is put first`() {
        val other = Channel("x", "x", "x", "https://example.com/x")
        val queue = PlaybackQueue().also { it.start(channels, other) }
        assertEquals("a", queue.step(other, 1).id)
    }
}
