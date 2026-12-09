package com.hentaiverse.app.feature.character.data

import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 内存级装备详情缓存：内部列表跳转到独立 [com.hentaiverse.app.feature.character.presentation.EquipmentDetailScreen] 时
 * 可首帧即刻展示已解析的内联详情，同时后台拉取完整 `/equip/{eid}/{key}` 页面补齐来源与归属信息。
 */
@Singleton
class EquipmentDetailCache @Inject constructor() {
    private val map = ConcurrentHashMap<String, EquipmentDetail>()

    fun put(detail: EquipmentDetail) {
        val eid = detail.equipId ?: return
        val key = detail.equipKey.orEmpty()
        map["$eid:$key"] = detail
        map["$eid:"] = detail
    }

    fun get(equipId: Long, equipKey: String?): EquipmentDetail? {
        val key = equipKey.orEmpty()
        return map["$equipId:$key"] ?: map["$equipId:"]
    }
}
