package com.incitus.data.repo

import com.incitus.data.db.WorkoutHistoryDao
import com.incitus.data.db.WorkoutHistoryEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * 训练历史仓储(§9.7)。ViewModel 只依赖接口,便于单测替换。
 *
 * 除订阅与写入外,支持单条记录的删除 / 撤销恢复以及备注更新。
 */
interface WorkoutRepository {
    fun observeHistory(): Flow<List<WorkoutHistoryEntity>>

    suspend fun recordCompletion(
        startedAt: Long,
        duration: Int,
        completedAll: Boolean,
        note: String? = null
    ): Long

    /** 删除单条历史记录。 */
    suspend fun deleteRecord(id: Long)

    /** 撤销删除:用原 id 重新插入被删除的记录。 */
    suspend fun restoreRecord(entity: WorkoutHistoryEntity)

    /** 更新单条历史记录的备注;`null` 表示清空。 */
    suspend fun updateNote(id: Long, note: String?)
}

class WorkoutRepositoryImpl(
    private val dao: WorkoutHistoryDao,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) : WorkoutRepository {

    constructor(dao: WorkoutHistoryDao, zoneId: ZoneId) : this(dao, { zoneId })

    override fun observeHistory(): Flow<List<WorkoutHistoryEntity>> = dao.observeAll()

    override suspend fun recordCompletion(
        startedAt: Long,
        duration: Int,
        completedAll: Boolean,
        note: String?
    ): Long {
        val date = Instant.ofEpochMilli(startedAt).atZone(zoneIdProvider()).toLocalDate().toString()
        return dao.insert(
            WorkoutHistoryEntity(
                date = date,
                startedAt = startedAt,
                durationSec = duration,
                completedAll = completedAll,
                noteText = note
            )
        )
    }

    override suspend fun deleteRecord(id: Long) = dao.deleteById(id)

    override suspend fun restoreRecord(entity: WorkoutHistoryEntity) {
        dao.insert(entity)
    }

    override suspend fun updateNote(id: Long, note: String?) = dao.updateNote(id, note)
}

/** yyyy-MM-dd 工具,UI 与仓储共用。 */
object DateFormats {
    fun of(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().toString()

    /** HH:mm,用于分享卡片的开始时间。 */
    fun timeOf(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val t = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalTime()
        return String.format(Locale.US, "%02d:%02d", t.hour, t.minute)
    }

    fun today(zoneId: ZoneId = ZoneId.systemDefault()): LocalDate = LocalDate.now(zoneId)

    fun parse(date: String): LocalDate? = runCatching { LocalDate.parse(date) }.getOrNull()

    fun displayMonthDay(date: String): String {
        val d = parse(date) ?: return date
        return "${d.monthValue} 月 ${d.dayOfMonth} 日"
    }
}
