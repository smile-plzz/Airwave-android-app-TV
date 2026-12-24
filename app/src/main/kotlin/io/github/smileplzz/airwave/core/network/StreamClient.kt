package io.github.smileplzz.airwave.core.network

import javax.inject.Qualifier

/** The OkHttp client used for playing streams, as opposed to downloading the catalogue. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class StreamClient
