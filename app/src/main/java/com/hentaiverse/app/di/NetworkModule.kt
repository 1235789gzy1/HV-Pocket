package com.hentaiverse.app.di

import android.content.Context
import coil3.ImageLoader
import coil3.Uri
import coil3.disk.DiskCache
import coil3.key.Keyer
import coil3.memory.MemoryCache
import coil3.network.CacheStrategy
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.Options
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.network.HttpClientFactory
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.core.network.SessionCookieJar
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import java.io.File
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
    @OptIn(coil3.annotation.ExperimentalCoilApi::class)
    fun provideImageLoader(
        @ApplicationContext context: Context,
        hvHttpClient: HvHttpClient,
    ): ImageLoader {
        // 将静态图标（技能/状态/装备/界面图标）持久化缓存在 filesDir 下（非 cacheDir，不会被系统自动清理）
        val permanentCacheDir = File(context.filesDir, "hv_icon_cache").apply { mkdirs() }
        val dynamicCallFactory = Call.Factory { request ->
            runBlocking { hvHttpClient.getClient() }.newCall(request)
        }
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(permanentCacheDir.toOkioPath())
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .components {
                // 统一 /y/ 静态资源缓存键，切换主站 / alt / 自定义反代地址时依旧命中同一份本地永久缓存
                add(HvStaticAssetUriKeyer())
                add(HvStaticAssetStringKeyer())
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { dynamicCallFactory },
                        cacheStrategy = { CacheStrategy.DEFAULT },
                    ),
                )
            }
            .build()
    }
}

private fun normalizeHvStaticAssetKey(rawUrl: String): String? {
    val idx = rawUrl.indexOf("/y/", ignoreCase = true)
    if (idx < 0) return null
    val path = rawUrl.substring(idx).substringBefore('?').substringBefore('#')
    if (path.length <= 3) return null
    return "hv_static:$path"
}

/**
 * 将 HV 静态图标 URL（如 `/y/a/0530.png`、`/y/e/haste.png`）归一为域名无关的持久化缓存键。
 */
private class HvStaticAssetUriKeyer : Keyer<Uri> {
    override fun key(data: Uri, options: Options): String? = normalizeHvStaticAssetKey(data.toString())
}

private class HvStaticAssetStringKeyer : Keyer<String> {
    override fun key(data: String, options: Options): String? = normalizeHvStaticAssetKey(data)
}
