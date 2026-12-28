package com.hv.pocket.feature.character.data

import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 内存级装备详情缓存（按主世界 / 异世界隔离，避免不同世界出现相同 equipId 导致误命中）：
 * 内部列表跳转到独立 [com.hv.pocket.feature.character.presentation.EquipmentDetailScreen] 时
 * 可首帧即刻展示已解析的内联详情，同时后台拉取完整 `/equip/{eid}/{key}` 页面补齐来源与归属信息。
 */
@Singleton
class EquipmentDetailCache @Inject constructor(
    private val preferencesRepository: AppPreferencesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val map = ConcurrentHashMap<String, EquipmentDetail>()

    @Volatile
    private var currentWorldIsekai: Boolean = false

    init {
        scope.launch {
            preferencesRepository.prefs
                .map { it.isekaiMode }
                .distinctUntilChanged()
                .collect { isekai ->
                    currentWorldIsekai = isekai
                }
        }
    }

    fun put(detail: EquipmentDetail) {
        val eid = detail.equipId ?: return
        val key = detail.equipKey.orEmpty()
        val worldTag = if (currentWorldIsekai) "isk" else "per"
        map["$worldTag:$eid:$key"] = detail
        map["$worldTag:$eid:"] = detail
    }

    fun get(equipId: Long, equipKey: String?): EquipmentDetail? {
        val key = equipKey.orEmpty()
        val worldTag = if (currentWorldIsekai) "isk" else "per"
        val otherTag = if (currentWorldIsekai) "per" else "isk"
        return map["$worldTag:$equipId:$key"]
            ?: map["$worldTag:$equipId:"]
            // 若显式提供了 equipKey，则 eid+key 全局唯一，冷启动世界标志尚未同步完成时也可安全回退命中
            ?: if (key.isNotBlank()) map["$otherTag:$equipId:$key"] else null
    }
}
