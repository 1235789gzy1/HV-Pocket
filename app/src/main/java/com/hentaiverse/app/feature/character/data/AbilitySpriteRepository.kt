package com.hentaiverse.app.feature.character.data

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.core.network.PersistentSpriteCache
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 技能雪碧图的进程级缓存，独立于页面 ViewModel 生命周期。 */
@Singleton
class AbilitySpriteRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val httpClient: HvHttpClient,
) {
    private val cache = PersistentSpriteCache(
        File(context.filesDir, "hv_ability_sprites"),
    ) { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }

    fun cached(urls: Set<String>): Map<String, ImageBitmap> =
        urls.mapNotNull { url -> cache.getCached(url)?.let { url to it } }.toMap()

    suspend fun load(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
        cache.load(url) { httpClient.getBytes(url) }
    }
}
