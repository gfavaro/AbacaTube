package io.github.degipe.youtubewhitelist.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.degipe.youtubewhitelist.BuildConfig
import io.github.degipe.youtubewhitelist.core.auth.di.GoogleClientId
import io.github.degipe.youtubewhitelist.core.auth.di.GoogleClientSecret
import io.github.degipe.youtubewhitelist.core.network.di.InvidiousEnabled
import io.github.degipe.youtubewhitelist.core.network.di.YouTubeApiKey

@Module
@InstallIn(SingletonComponent::class)
object ApiKeyModule {

    @Provides
    @YouTubeApiKey
    fun provideYouTubeApiKey(): String = BuildConfig.YOUTUBE_API_KEY

    // Kids' kiosk builds (TV with a list URL) never talk to third-party Invidious servers.
    @Provides
    @InvidiousEnabled
    fun provideInvidiousEnabled(): Boolean = BuildConfig.TV_LIST_URL.isEmpty()

    @Provides
    @GoogleClientId
    fun provideGoogleClientId(): String = BuildConfig.GOOGLE_CLIENT_ID

    @Provides
    @GoogleClientSecret
    fun provideGoogleClientSecret(): String = BuildConfig.GOOGLE_CLIENT_SECRET
}
