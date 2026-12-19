package com.hentaiverse.app.feature.bazaar.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room 持久化实体：保存收件箱 / 已读 / 发件箱的每一封莫古力邮件（含正文与附件），
 * 防止 HentaiVerse 服务器自动清理过期邮件后丢失历史记录。
 */
@kotlinx.serialization.Serializable
@Entity(
    tableName = "moogle_mails",
    primaryKeys = ["world", "mailId"],
)
data class MoogleMailEntity(
    val world: String,
    val mailId: String,
    /** "inbox" | "read" | "sent" */
    val folder: String,
    val detailUrl: String,
    val senderOrRecipient: String,
    val subject: String,
    val sentTime: String,
    val readState: String,
    val isUnread: Boolean,
    val hasDetail: Boolean = false,
    val detailTo: String = "",
    val detailFrom: String = "",
    val detailBody: String = "",
    val attachmentsJson: String = "[]",
    val codAmount: Long = 0L,
    val canTakeAttachments: Boolean = false,
    val canRecall: Boolean = false,
    val canReturn: Boolean = false,
    val replyUrl: String? = null,
    /** true 表示最近一次服务器同步时仍在服务器上；false 表示服务器已过期清理，仅存于本地数据库 */
    val isOnServer: Boolean = true,
    val firstSeenAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

/**
 * 记录发件时附带的装备链接（equipId / equipKey / equipUrl）。
 * 因为莫古力发件箱/已领取邮件正文只保留装备名称，发件瞬间先落库，后续同步发件箱详情时自动关联回填。
 */
@kotlinx.serialization.Serializable
@Entity(tableName = "sent_equip_links")
data class SentEquipLinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val world: String,
    val recipient: String,
    val subject: String,
    val equipName: String,
    val equipId: String,
    val equipKey: String,
    val equipUrl: String,
    val sentAtMillis: Long = System.currentTimeMillis(),
    val matchedMailId: String? = null,
)

@Dao
interface SentEquipLinkDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SentEquipLinkEntity>)

    @Query(
        "SELECT * FROM sent_equip_links WHERE world = :world " +
            "AND (matchedMailId = :mailId OR (matchedMailId IS NULL AND LOWER(recipient) = LOWER(:recipient) AND LOWER(subject) = LOWER(:subject))) " +
            "ORDER BY sentAtMillis DESC",
    )
    suspend fun findCandidatesForMail(
        world: String,
        mailId: String,
        recipient: String,
        subject: String,
    ): List<SentEquipLinkEntity>

    @Query("UPDATE sent_equip_links SET matchedMailId = :mailId WHERE id = :id")
    suspend fun markMatched(id: Long, mailId: String)

    @Query("SELECT * FROM sent_equip_links ORDER BY sentAtMillis DESC")
    suspend fun getAll(): List<SentEquipLinkEntity>
}

@Dao
interface MoogleMailDao {
    @Query("SELECT * FROM moogle_mails WHERE world = :world AND folder = :folder ORDER BY sentTime DESC, updatedAtMillis DESC")
    suspend fun getByFolder(world: String, folder: String): List<MoogleMailEntity>

    @Query("SELECT * FROM moogle_mails WHERE world = :world AND mailId = :mailId LIMIT 1")
    suspend fun getById(world: String, mailId: String): MoogleMailEntity?

    @Query("SELECT * FROM moogle_mails WHERE world = :world AND mailId IN (:mailIds)")
    suspend fun getByIds(world: String, mailIds: List<String>): List<MoogleMailEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<MoogleMailEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MoogleMailEntity)

    @Query(
        "UPDATE moogle_mails SET isOnServer = 0 " +
            "WHERE world = :world AND folder = :folder AND isOnServer = 1 AND mailId NOT IN (:presentIds)",
    )
    suspend fun markMissingAsArchived(world: String, folder: String, presentIds: List<String>)

    @Query("UPDATE moogle_mails SET isOnServer = 0 WHERE world = :world AND folder = :folder AND isOnServer = 1")
    suspend fun markAllInFolderAsArchived(world: String, folder: String)

    @Query("SELECT * FROM moogle_mails ORDER BY updatedAtMillis DESC")
    suspend fun getAll(): List<MoogleMailEntity>
}

@Database(
    entities = [MoogleMailEntity::class, SentEquipLinkEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class MoogleMailDatabase : RoomDatabase() {
    abstract fun mailDao(): MoogleMailDao
    abstract fun sentEquipLinkDao(): SentEquipLinkDao
}

@Module
@InstallIn(SingletonComponent::class)
object MoogleMailDatabaseModule {
    @Provides
    @Singleton
    fun provideMoogleMailDatabase(@ApplicationContext context: Context): MoogleMailDatabase =
        Room.databaseBuilder(
            context,
            MoogleMailDatabase::class.java,
            "hv_moogle_mail.db",
        ).fallbackToDestructiveMigration().build()

    @Provides
    fun provideMoogleMailDao(db: MoogleMailDatabase): MoogleMailDao = db.mailDao()

    @Provides
    fun provideSentEquipLinkDao(db: MoogleMailDatabase): SentEquipLinkDao = db.sentEquipLinkDao()
}

data class PersistedMailSyncResult(
    val mergedEntities: List<MoogleMailEntity>,
    val newMailCount: Int,
)

@Singleton
class MoogleMailRepository @Inject constructor(
    private val dao: MoogleMailDao,
    private val sentEquipLinkDao: SentEquipLinkDao,
    private val preferencesRepository: AppPreferencesRepository,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private suspend fun currentWorld(): String =
        if (preferencesRepository.prefs.first().isekaiMode) "isekai" else "persistent"

    suspend fun loadFolder(folder: String): List<MoogleMailEntity> {
        val world = currentWorld()
        return runCatching { dao.getByFolder(world, folder) }
            .onFailure { Timber.w(it, "Failed to load persisted mails for folder=%s", folder) }
            .getOrDefault(emptyList())
    }

    suspend fun getMail(mailId: String): MoogleMailEntity? {
        if (mailId.isBlank()) return null
        val world = currentWorld()
        return runCatching { dao.getById(world, mailId) }.getOrNull()
    }

    /**
     * 将服务器返回的邮件列表增量合并进本地 Room 数据库：
     * - 保留所有已过期消失的本地历史邮件（绝不删除）；
     * - 保留已有邮件的正文与附件缓存（hasDetail/detailBody/attachmentsJson）；
     * - 当 isFirstPage == true 时，把不再出现在服务器第一页的邮件标记为 isOnServer = false（本地存档）。
     */
    suspend fun syncServerList(
        folder: String,
        serverMessages: List<MoogleMailSummary>,
        isFirstPage: Boolean,
    ): PersistedMailSyncResult {
        val world = currentWorld()
        val now = System.currentTimeMillis()
        val keyed = serverMessages.map { msg ->
            val resolvedId = msg.mailId.ifBlank {
                "local_${folder}_${msg.sentTime}_${msg.subject.hashCode()}"
            }
            resolvedId to msg
        }

        val ids = keyed.map { it.first }
        val existingMap = if (ids.isNotEmpty()) {
            runCatching { dao.getByIds(world, ids) }.getOrDefault(emptyList()).associateBy { it.mailId }
        } else {
            emptyMap()
        }

        var newCount = 0
        val toUpsert = keyed.map { (id, msg) ->
            val prev = existingMap[id]
            if (prev == null) newCount++
            val fullNameFromDetail = if (prev?.hasDetail == true) {
                (if (folder == "sent") prev.detailTo else prev.detailFrom).takeIf { it.isNotBlank() }
            } else null
            MoogleMailEntity(
                world = world,
                mailId = id,
                folder = folder,
                detailUrl = msg.detailUrl.ifBlank { prev?.detailUrl.orEmpty() },
                senderOrRecipient = fullNameFromDetail
                    ?: msg.senderOrRecipient.ifBlank { prev?.senderOrRecipient.orEmpty() },
                subject = msg.subject.ifBlank { prev?.subject.orEmpty() },
                sentTime = msg.sentTime.ifBlank { prev?.sentTime.orEmpty() },
                readState = msg.readState.ifBlank { prev?.readState.orEmpty() },
                isUnread = msg.isUnread,
                hasDetail = prev?.hasDetail ?: false,
                detailTo = prev?.detailTo.orEmpty(),
                detailFrom = prev?.detailFrom.orEmpty(),
                detailBody = prev?.detailBody.orEmpty(),
                attachmentsJson = prev?.attachmentsJson ?: "[]",
                codAmount = prev?.codAmount ?: 0L,
                canTakeAttachments = prev?.canTakeAttachments ?: false,
                canRecall = prev?.canRecall ?: false,
                canReturn = prev?.canReturn ?: false,
                replyUrl = prev?.replyUrl,
                isOnServer = true,
                firstSeenAtMillis = prev?.firstSeenAtMillis ?: now,
                updatedAtMillis = now,
            )
        }

        runCatching {
            if (toUpsert.isNotEmpty()) {
                dao.upsertAll(toUpsert)
            }
            if (isFirstPage) {
                if (ids.isEmpty()) {
                    dao.markAllInFolderAsArchived(world, folder)
                } else {
                    dao.markMissingAsArchived(world, folder, ids)
                }
            }
        }.onFailure { Timber.w(it, "Failed to sync server mails into Room") }

        val merged = loadFolder(folder)
        return PersistedMailSyncResult(mergedEntities = merged, newMailCount = newCount)
    }

    /**
     * 发件成功时立即将附带装备的 equipId / equipKey / equipUrl 写入 sent_equip_links 表。
     * 因为发件后 HV 的发件箱邮件只保留装备名称，不会附带装备链接。
     */
    suspend fun recordSentMailEquipLinks(
        recipient: String,
        subject: String,
        attachments: List<MailAttachment>,
    ) {
        val isIsekai = preferencesRepository.prefs.first().isekaiMode
        val world = if (isIsekai) "isekai" else "persistent"
        val now = System.currentTimeMillis()
        val equipRows = attachments.mapNotNull { att ->
            if (att.type != MailAttachmentType.EQUIPMENT) return@mapNotNull null
            val url = att.resolvedEquipUrl(isIsekai) ?: return@mapNotNull null
            SentEquipLinkEntity(
                world = world,
                recipient = recipient.trim(),
                subject = subject.trim(),
                equipName = att.name.trim(),
                equipId = att.equipId.orEmpty(),
                equipKey = att.equipKey.orEmpty(),
                equipUrl = url,
                sentAtMillis = now,
            )
        }
        if (equipRows.isEmpty()) return
        runCatching { sentEquipLinkDao.insertAll(equipRows) }
            .onFailure { Timber.w(it, "Failed to persist sent mail equip links") }
    }

    /**
     * 将解析到的邮件正文与附件持久化至 Room 数据库，确保过期后仍可离线阅读；
     * 同时自动保留/回填装备的 equipId / equipKey / equipUrl（防止附件被领取或进入发件箱后丢失装备链接）。
     */
    suspend fun saveMailDetail(
        mailId: String,
        folder: String,
        detailUrl: String,
        detail: MoogleMailDetailPage,
        markAsReadIfInbox: Boolean = false,
    ): MoogleMailDetailPage {
        if (mailId.isBlank()) return detail
        val isIsekai = preferencesRepository.prefs.first().isekaiMode
        val world = if (isIsekai) "isekai" else "persistent"
        val now = System.currentTimeMillis()
        val prev = runCatching { dao.getById(world, mailId) }.getOrNull()
        val rawFolder = prev?.folder ?: folder
        // HV 服务端在用户打开未读收件箱邮件时会立即将其标为已读并移入「已读 (read)」文件夹；
        // 本地缓存同步迁移，避免回到收件箱后被 markMissingAsArchived 误标为「本地」滞留。
        val movedToRead = markAsReadIfInbox && rawFolder == "inbox"
        val resolvedFolder = if (movedToRead) "read" else rawFolder
        val prevAttachments = prev?.let { decodeAttachments(it.attachmentsJson) }.orEmpty().toMutableList()

        // 查找发件时记录的装备链接候选
        val sentLinkCandidates = if (resolvedFolder == "sent") {
            val recipient = detail.to.ifBlank { prev?.senderOrRecipient.orEmpty() }
            val subject = detail.subject.ifBlank { prev?.subject.orEmpty() }
            runCatching {
                sentEquipLinkDao.findCandidatesForMail(
                    world = world,
                    mailId = mailId,
                    recipient = recipient,
                    subject = subject,
                )
            }.getOrDefault(emptyList()).toMutableList()
        } else {
            mutableListOf()
        }

        val enrichedAttachments = detail.attachments.map { att ->
            if (att.type != MailAttachmentType.EQUIPMENT) return@map att

            // 1. 优先使用本次解析到的 equipId/equipKey 生成完整链接
            val directUrl = att.resolvedEquipUrl(isIsekai)
            if (directUrl != null) {
                return@map att.copy(equipUrl = directUrl)
            }

            // 2. 尝试从本地旧缓存（未领取前记录）继承链接
            val prevIdx = prevAttachments.indexOfFirst {
                it.type == MailAttachmentType.EQUIPMENT &&
                    it.name.equals(att.name, ignoreCase = true) &&
                    it.resolvedEquipUrl(isIsekai) != null
            }
            if (prevIdx >= 0) {
                val prevAtt = prevAttachments.removeAt(prevIdx)
                return@map att.copy(
                    equipId = prevAtt.equipId,
                    equipKey = prevAtt.equipKey,
                    equipUrl = prevAtt.resolvedEquipUrl(isIsekai),
                )
            }

            // 3. 发件箱邮件：从发件瞬间落库的 sent_equip_links 自动匹配并回填
            val linkIdx = sentLinkCandidates.indexOfFirst {
                it.equipName.equals(att.name, ignoreCase = true)
            }
            if (linkIdx >= 0) {
                val link = sentLinkCandidates.removeAt(linkIdx)
                if (link.matchedMailId == null) {
                    runCatching { sentEquipLinkDao.markMatched(link.id, mailId) }
                }
                return@map att.copy(
                    equipId = link.equipId.ifBlank { att.equipId },
                    equipKey = link.equipKey.ifBlank { att.equipKey },
                    equipUrl = link.equipUrl,
                )
            }

            att
        }

        val enrichedDetail = detail.copy(attachments = enrichedAttachments)
        val encodedAttachments = runCatching { json.encodeToString(enrichedAttachments) }.getOrDefault("[]")

        val updated = MoogleMailEntity(
            world = world,
            mailId = mailId,
            folder = resolvedFolder,
            detailUrl = detailUrl.ifBlank { prev?.detailUrl.orEmpty() },
            senderOrRecipient = (if (resolvedFolder == "sent") detail.to else detail.from)
                .takeIf { it.isNotBlank() }
                ?: prev?.senderOrRecipient.orEmpty(),
            subject = detail.subject.ifBlank { prev?.subject.orEmpty() },
            sentTime = detail.sentTime.ifBlank { prev?.sentTime.orEmpty() },
            readState = if (movedToRead && prev?.readState.equals("never", ignoreCase = true)) {
                ""
            } else {
                prev?.readState.orEmpty()
            },
            isUnread = if (movedToRead) false else (prev?.isUnread ?: false),
            hasDetail = true,
            detailTo = detail.to,
            detailFrom = detail.from,
            detailBody = detail.body,
            attachmentsJson = encodedAttachments,
            codAmount = detail.codAmount,
            canTakeAttachments = detail.canTakeAttachments,
            canRecall = detail.canRecall,
            canReturn = detail.canReturn,
            replyUrl = detail.replyUrl,
            isOnServer = if (movedToRead) true else (prev?.isOnServer ?: true),
            firstSeenAtMillis = prev?.firstSeenAtMillis ?: now,
            updatedAtMillis = now,
        )
        runCatching { dao.upsert(updated) }
            .onFailure { Timber.w(it, "Failed to persist mail detail mailId=%s", mailId) }
        return enrichedDetail
    }

    suspend fun markReturnedOrRecalled(mailId: String, isRecall: Boolean) {
        if (mailId.isBlank()) return
        val world = currentWorld()
        runCatching {
            val existing = dao.getById(world, mailId) ?: return
            dao.upsert(
                existing.copy(
                    isOnServer = false,
                    readState = if (isRecall) "RECALLED" else "RETURNED",
                    canReturn = false,
                    canRecall = false,
                    canTakeAttachments = false,
                    updatedAtMillis = System.currentTimeMillis(),
                ),
            )
        }.onFailure { Timber.w(it, "Failed to mark mail %s returned/recalled", mailId) }
    }

    fun decodeAttachments(attachmentsJson: String): List<MailAttachment> {
        if (attachmentsJson.isBlank() || attachmentsJson == "[]") return emptyList()
        return runCatching { json.decodeFromString<List<MailAttachment>>(attachmentsJson) }
            .getOrDefault(emptyList())
    }

    fun toSummary(entity: MoogleMailEntity): MoogleMailSummary = MoogleMailSummary(
        mailId = entity.mailId,
        detailUrl = entity.detailUrl,
        senderOrRecipient = entity.senderOrRecipient,
        subject = entity.subject,
        sentTime = entity.sentTime,
        readState = if (entity.readState == "RETURNED" || entity.readState == "RECALLED") "" else entity.readState,
        isUnread = entity.isUnread,
        isArchivedLocally = !entity.isOnServer,
        isReturned = entity.readState == "RETURNED",
        isRecalled = entity.readState == "RECALLED",
    )

    fun toDetailPage(entity: MoogleMailEntity): MoogleMailDetailPage = MoogleMailDetailPage(
        isLoggedIn = true,
        mmToken = "",
        to = entity.detailTo,
        from = entity.detailFrom,
        subject = entity.subject,
        sentTime = entity.sentTime,
        body = entity.detailBody,
        attachments = decodeAttachments(entity.attachmentsJson),
        codAmount = entity.codAmount,
        canTakeAttachments = entity.isOnServer && entity.canTakeAttachments,
        canRecall = entity.isOnServer && entity.canRecall,
        canReturn = entity.isOnServer && entity.canReturn,
        replyUrl = entity.replyUrl,
    )
}
