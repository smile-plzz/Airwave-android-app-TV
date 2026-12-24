package io.github.smileplzz.airwave.core.player

import io.github.smileplzz.airwave.domain.model.Channel
import javax.inject.Inject
import javax.inject.Singleton

/** The list the viewer started from, so channel up/down continues through what they were browsing. */
@Singleton
class PlaybackQueue @Inject constructor() {
    var channels: List<Channel> = emptyList()
        private set

    /** Last channel shown in the player; browse screens return focus to it. */
    var currentId: String? = null

    fun start(channels: List<Channel>, channel: Channel) {
        this.channels = if (channel in channels) channels else listOf(channel) + channels
        currentId = channel.id
    }

    /** Next or previous channel, wrapping around at either end. */
    fun step(from: Channel, by: Int): Channel {
        if (channels.isEmpty()) return from
        val index = channels.indexOfFirst { it.id == from.id }
        if (index < 0) return channels.first()
        return channels[(index + by).mod(channels.size)]
    }
}
