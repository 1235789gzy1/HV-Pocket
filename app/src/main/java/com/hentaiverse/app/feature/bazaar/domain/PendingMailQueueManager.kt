package com.hentaiverse.app.feature.bazaar.domain

import android.content.Context
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.battle.domain.BattleStateManager
import com.hentaiverse.app.feature.bazaar.data.BazaarSubPagesParser
import com.hentaiverse.app.feature.bazaar.presentation.BazaarMoogleMailViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
enum class PendingMailStatus {
    QUEUED,
    SENDING,
    FAILED,
}

@Serializable
data class PendingOutgoingMail(
    val id: String = UUID.randomUUID().toString(),
    val to: String,
    val subject: String,
    val body: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val status: PendingMailStatus = PendingMailStatus.QUEUED,
    val errorMessage: String? = null,
)

/**
 * 战斗中待发送邮件队列：
 * - HV 服务端在战斗期间禁止一切非战斗操作（包括发送邮件）；
 * - 用户在战斗中点发送时将邮件持久化到本队列并在发件箱标注「排队中」；
 * - 监听 [BattleStateManager.inBattle]：战斗结束后自动拉取 mmtoken 依次发出。
 */
@Singleton
class PendingMailQueueManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: HvHttpClient,
    private val parser: BazaarSubPagesParser,
    private val battleStateManager: BattleStateManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val flushMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _queue = MutableStateFlow<List<PendingOutgoingMail>>(emptyList())
    val queue: StateFlow<List<PendingOutgoingMail>> = _queue.asStateFlow()

    init {
        loadPersistedQueue()
        observeBattleState()
    }

    private fun loadPersistedQueue() {
        val raw = prefs.getString(KEY_QUEUE_JSON, null) ?: return
        val restored = runCatching { json.decodeFromString<List<PendingOutgoingMail>>(raw) }
            .getOrDefault(emptyList())
            .map { if (it.status == PendingMailStatus.SENDING) it.copy(status = PendingMailStatus.QUEUED) else it }
        _queue.value = restored
    }

    private fun persist(list: List<PendingOutgoingMail>) {
        val encoded = runCatching { json.encodeToString(list) }.getOrNull() ?: return
        prefs.edit().putString(KEY_QUEUE_JSON, encoded).apply()
    }

    private fun observeBattleState() {
        scope.launch {
            var wasInBattle = battleStateManager.inBattle.value
            battleStateManager.inBattle.collect { inBattle ->
                if (wasInBattle && !inBattle && _queue.value.any { it.status == PendingMailStatus.QUEUED }) {
                    // 战斗刚结束，稍作缓冲等待服务端退出战斗状态后自动发出队列中的邮件
                    delay(800L)
                    flushQueue()
                }
                wasInBattle = inBattle
            }
        }
    }

    fun enqueue(to: String, subject: String, body: String): PendingOutgoingMail {
        val item = PendingOutgoingMail(
            to = to.trim(),
            subject = subject.trim(),
            body = body,
        )
        _queue.update { cur ->
            val next = listOf(item) + cur
            persist(next)
            next
        }
        return item
    }

    fun cancel(id: String) {
        _queue.update { cur ->
            val next = cur.filterNot { it.id == id }
            persist(next)
            next
        }
    }

    fun retry(id: String) {
        _queue.update { cur ->
            val next = cur.map {
                if (it.id == id) it.copy(status = PendingMailStatus.QUEUED, errorMessage = null) else it
            }
            persist(next)
            next
        }
        if (!battleStateManager.inBattle.value) {
            scope.launch { flushQueue() }
        }
    }

    suspend fun flushQueue() = flushMutex.withLock {
        if (battleStateManager.inBattle.value) return@withLock
        if (!httpClient.cookieJar.hasValidSession()) return@withLock

        val pendingIds = _queue.value
            .filter { it.status == PendingMailStatus.QUEUED }
            .reversed() // 按入队先后顺序发送
            .map { it.id }

        for (id in pendingIds) {
            if (battleStateManager.inBattle.value) break
            val item = _queue.value.firstOrNull { it.id == id } ?: continue
            updateItem(id) { it.copy(status = PendingMailStatus.SENDING, errorMessage = null) }

            try {
                val composeUrl = "${BazaarMoogleMailViewModel.MMAIL_BASE_URL}&filter=new"
                val formRes = httpClient.get(composeUrl)
                if (!formRes.isSuccess) {
                    updateItem(id) {
                        it.copy(
                            status = PendingMailStatus.FAILED,
                            errorMessage = formRes.errorMessage ?: "HTTP ${formRes.statusCode}",
                        )
                    }
                    continue
                }
                val formPage = parser.parseMoogleMailCompose(formRes.body)
                if (!formPage.isLoggedIn || formPage.mmToken.isBlank()) {
                    // 服务端可能仍在战斗中，放回排队状态等待下次重试
                    updateItem(id) { it.copy(status = PendingMailStatus.QUEUED) }
                    break
                }

                val params = buildMap {
                    put("mmtoken", formPage.mmToken)
                    put("action", "send")
                    put("action_value", "0")
                    put("select_item", "0")
                    put("select_count", "0")
                    put("select_pane", "0")
                    put("message_to_name", item.to)
                    put("message_subject", item.subject)
                    put("message_body", item.body)
                }
                val sendRes = httpClient.postForm(composeUrl, params)
                if (!sendRes.isSuccess) {
                    updateItem(id) {
                        it.copy(
                            status = PendingMailStatus.FAILED,
                            errorMessage = sendRes.errorMessage ?: "HTTP ${sendRes.statusCode}",
                        )
                    }
                    continue
                }
                val after = parser.parseMoogleMailCompose(sendRes.body)
                val succeeded = after.currentAttachments.isEmpty() && after.toName.isBlank()
                if (succeeded) {
                    cancel(id)
                    Timber.i("Queued mail sent after battle: to=${item.to}, subject=${item.subject}")
                } else {
                    updateItem(id) {
                        it.copy(
                            status = PendingMailStatus.FAILED,
                            errorMessage = after.serverMessage ?: "Send failed",
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Timber.w(t, "Failed to flush queued mail id=$id")
                updateItem(id) {
                    it.copy(status = PendingMailStatus.FAILED, errorMessage = t.message ?: "Error")
                }
            }
        }
    }

    private fun updateItem(id: String, transform: (PendingOutgoingMail) -> PendingOutgoingMail) {
        _queue.update { cur ->
            val next = cur.map { if (it.id == id) transform(it) else it }
            persist(next)
            next
        }
    }

    companion object {
        private const val PREFS_NAME = "hv_pending_mail_queue"
        private const val KEY_QUEUE_JSON = "queue_json"
    }
}
