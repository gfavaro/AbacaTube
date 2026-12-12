package io.github.degipe.youtubewhitelist.core.network.di

import javax.inject.Qualifier

/** Whether public Invidious servers may be used as a last-resort fallback. Off in kids' kiosk builds. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class InvidiousEnabled
