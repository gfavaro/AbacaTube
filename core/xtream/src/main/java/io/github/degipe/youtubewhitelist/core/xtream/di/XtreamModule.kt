package io.github.degipe.youtubewhitelist.core.xtream.di

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.degipe.youtubewhitelist.core.xtream.SharedPrefsXtreamCredentialsStore
import io.github.degipe.youtubewhitelist.core.xtream.XtreamApiService
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentialsStore
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object XtreamModule {

    @Provides
    @Singleton
    fun provideCredentialsStore(@ApplicationContext context: Context): XtreamCredentialsStore =
        SharedPrefsXtreamCredentialsStore(
            EncryptedSharedPreferences.create(
                "xtream_credentials_encrypted",
                MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC),
                context,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        )

    @Provides
    @Singleton
    fun provideXtreamApiService(): XtreamApiService {
        // Deliberately no logging interceptor: Xtream puts the password in the URL.
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS) // series lists can be large
            .build()
        return XtreamApiService(client, Json { ignoreUnknownKeys = true; isLenient = true })
    }
}
