package com.hentaiverse.app.di

import android.content.Context
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.network.HttpClientFactory
import com.hentaiverse.app.core.network.SessionCookieJar
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import coil3.ImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.hentaiverse.app.core.network.HvHttpClient
import kotlinx.coroutines.runBlocking
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideSessionCookieJar(
        @ApplicationContext context: Context,
    ): SessionCookieJar = SessionCookieJar(context)

    @Provides
    @Singleton
    fun provideAppPreferencesRepository(
        @ApplicationContext context: Context,
    ): AppPreferencesRepository = AppPreferencesRepository(context)

    @Provides
    @Singleton
    fun provideOkHttpClient(
        cookieJar: SessionCookieJar,
    ): OkHttpClient = HttpClientFactory.create(config = null, cookieJar = cookieJar)

    @Provides
    @Singleton
    fun provideImageLoader(
        @ApplicationContext context: Context,
        hvHttpClient: HvHttpClient,
    ): ImageLoader {
        val okHttp = runBlocking { hvHttpClient.getClient() }
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = okHttp))
            }
            .build()
    }
}
