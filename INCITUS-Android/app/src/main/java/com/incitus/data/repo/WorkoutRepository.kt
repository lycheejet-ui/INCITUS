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
 * 接口面刻意收窄到生产实际使用的三条:订阅历史、写入一次完成记录、以及时间工具。
 * 早期预留的 `observeTrainedDates` / `observeSessionCount` / `latest` / `delete`
 * 在生产代码中零调用(历史页直接订阅全量列表后在内存派生所需视图),已移除。
 */
interface WorkoutRepository {
    fun observeHistory(): Flow<List<WorkoutHistoryEntity>>

    suspend fun recordCompletion(
        startedAt: Long,
        duration: Int,
        completedAll: Boolean,
        note: String? = null
    ): Long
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
