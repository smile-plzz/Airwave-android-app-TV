package io.github.smileplzz.airwave.core.utils

import javax.inject.Qualifier

/** Scope that lives as long as the process, for work that must outlive a screen. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
