package com.hentaiverse.app.feature.battle.data

import javax.inject.Inject
import javax.inject.Singleton

/**
 * 解析 https://hentaiverse.org/?s=Battle&ss=ar 的竞技场挑战表格。
 */
@Singleton
class ArenaParser @Inject constructor() {

    fun parse(html: String, baseUri: String = "https://hentaiverse.org/?s=Battle&ss=ar"): ParsedArenaPage =
        BattleLobbyParser.parseArenaOrRoB(html, baseUri)
}
