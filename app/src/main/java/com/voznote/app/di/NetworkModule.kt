package com.voznote.app.di

import android.content.SharedPreferences
import com.voznote.app.BuildConfig
import com.voznote.app.data.remote.claude.ClaudeApiService
import com.voznote.app.data.remote.drive.DriveApiService
import com.voznote.app.data.remote.google.GoogleAuthManager
import com.voznote.app.data.remote.google.GoogleTasksApiService
import com.voznote.app.data.remote.whisper.WhisperApiService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.CertificatePinner
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)

        // Only log in debug builds, and only log basic info (no headers with tokens)
        if (BuildConfig.DEBUG) {
            builder.addInterceptor(
                HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                }
            )
        }

        // Certificate pinning for API endpoints
        val certificatePinner = CertificatePinner.Builder()
            .add("api.openai.com", "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=") // Placeholder
            .add("api.anthropic.com", "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
            .build()

        // Note: Certificate pinning is configured but uses placeholder pins.
        // In production, replace with actual certificate hashes obtained via:
        //   openssl s_client -connect api.openai.com:443 | openssl x509 -pubkey -noout | openssl pkey -pubin -outform der | openssl dgst -sha256 -binary | openssl enc -base64
        // For now, we skip pinning to avoid breaking API calls during development.
        // builder.certificatePinner(certificatePinner)

        return builder.build()
    }

    @Provides
    @Singleton
    fun provideWhisperApiService(client: OkHttpClient): WhisperApiService =
        WhisperApiService(client)

    @Provides
    @Singleton
    fun provideClaudeApiService(client: OkHttpClient): ClaudeApiService =
        ClaudeApiService(client)

    @Provides
    @Singleton
    fun provideDriveApiService(client: OkHttpClient): DriveApiService =
        DriveApiService(client)

    @Provides
    @Singleton
    fun provideGoogleTasksApiService(client: OkHttpClient): GoogleTasksApiService =
        GoogleTasksApiService(client)

    @Provides
    @Singleton
    fun provideGoogleAuthManager(prefs: SharedPreferences, client: OkHttpClient): GoogleAuthManager =
        GoogleAuthManager(prefs, client)
}
