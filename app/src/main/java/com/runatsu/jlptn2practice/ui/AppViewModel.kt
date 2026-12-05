package com.runatsu.jlptn2practice.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.runatsu.jlptn2practice.data.AnswerEntity
import com.runatsu.jlptn2practice.data.AppDatabase
import com.runatsu.jlptn2practice.data.BackupIO
import com.runatsu.jlptn2practice.data.BankRepository
import com.runatsu.jlptn2practice.data.BankSource
import com.runatsu.jlptn2practice.data.DailySet
import com.runatsu.jlptn2practice.data.PastPapersRepository
import com.runatsu.jlptn2practice.data.SyncOutcome
import com.runatsu.jlptn2practice.data.SyncResult
import com.runatsu.jlptn2practice.data.MarkEntity
import com.runatsu.jlptn2practice.data.MarkKind
import com.runatsu.jlptn2practice.data.PracticeStats
import com.runatsu.jlptn2practice.data.Question
import com.runatsu.jlptn2practice.data.QuestionBank
import com.runatsu.jlptn2practice.data.TextMark
import com.runatsu.jlptn2practice.data.TodayPicker
import com.runatsu.jlptn2practice.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

/**
 * 真题加载状态（供真题页显示加载中 / 失败重试）。
 * 内置或缓存的真题可用时直接是 Ready；两者都没有时先 Loading，
 * 远程拉取失败后变 Failed（有真题可用时拉取失败静默兜底，不变 Failed）。
 */
sealed class PapersState {
    object Loading : PapersState()
    object Ready : PapersState()
    object Failed : PapersState()
}

/**
 * 全局状态：题库 + 真题 + 答题记录 + 标记 + 统计。
 * 与 iOS 的 BankStore + PastPapersStore + SwiftData @Query 组合等价。
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val bankRepo = BankRepository(app)
    private val papersRepo = PastPapersRepository(app)
    private val db = AppDatabase.create(app)
    private val dao = db.practiceDao()

    private val _bank = MutableStateFlow<QuestionBank>(QuestionBank.empty)
    val bank: StateFlow<QuestionBank> = _bank.asStateFlow()

    private val _bankSource = MutableStateFlow(BankSource.BUNDLED)
    val bankSource: StateFlow<BankSource> = _bankSource.asStateFlow()

    /** 真题题库（与每日题库分开存、单独拉取，与 iOS PastPapersStore 等价）。 */
    private val _papersBank = MutableStateFlow<QuestionBank>(QuestionBank.empty)
    val papersBank: StateFlow<QuestionBank> = _papersBank.asStateFlow()

    private val _papersState = MutableStateFlow<PapersState>(PapersState.Loading)
    val papersState: StateFlow<PapersState> = _papersState.asStateFlow()

    /** 按 questionId 索引的答题记录。 */
    val answers: StateFlow<Map<String, AnswerEntity>> = dao.observeAnswers()
        .map { list -> list.associateBy { it.questionId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** 全部标记。 */
    val marks: StateFlow<List<MarkEntity>> = dao.observeMarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stats: StateFlow<PracticeStats> =
        combine(_bank, dao.observeAnswers()) { b, a -> PracticeStats.compute(a, b) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                PracticeStats(0, 0, 0, 0, emptyMap()),
            )

    init {
        // 断路器：上次应用远程题库后没撑到“健康”，先丢弃缓存再走正常流程。
        if (bankRepo.remoteApplyPending) {
            try {
                File(app.filesDir, BankRepository.CACHE_FILE).delete()
            } catch (e: Exception) {
                // 忽略
            }
            bankRepo.remoteApplyPending = false
        }
        // 1. 先用内置题库，保证界面立刻可用。
        _bank.value = bankRepo.loadBundled() ?: QuestionBank.empty
        _bankSource.value = BankSource.BUNDLED
        // 2. 有缓存的远程题库就先用它（比内置新）。
        bankRepo.loadCached()?.let {
            _bank.value = it
            _bankSource.value = BankSource.CACHED
        }
        // 3. 远程拉取：启动时拉一次（节流由 refreshBankIfStale 控制）。
        viewModelScope.launch { refreshBankIfStale() }
        // 真题：内置 → 缓存 → 远程（与 iOS PastPapersStore 同一流程）。
        _papersBank.value = papersRepo.loadBundled() ?: QuestionBank.empty
        if (_papersBank.value.questions.isNotEmpty()) {
            _papersState.value = PapersState.Ready
        }
        papersRepo.loadCached()?.let {
            _papersBank.value = it
            _papersState.value = PapersState.Ready
        }
        viewModelScope.launch { refreshPapersIfStale() }
    }

    /** 应用已健康运行：清除断路器标记。首页出现 3 秒后调用。 */
    fun markHealthy() {
        bankRepo.remoteApplyPending = false
    }

    /** 回到前台时刷新远程题库，距上次尝试不足 minIntervalMs 时跳过。 */
    suspend fun refreshBankIfStale(minIntervalMs: Long = 6 * 3600 * 1000L) {
        val now = System.currentTimeMillis()
        if (now - bankRepo.lastAttempt < minIntervalMs) return
        bankRepo.lastAttempt = now
        applyFetch(bankRepo.fetchRemote(_bank.value.sets.size))
    }

    /**
     * 手动同步（“我的”页的“立即同步”按钮）：不受 6 小时节流限制，
     * 直接拉取并返回本次同步的结果。
     */
    suspend fun syncNow(): SyncResult {
        return when (val outcome = bankRepo.fetchRemote(_bank.value.sets.size)) {
            is SyncOutcome.Applied -> {
                applyFetch(outcome)
                outcome.result
            }
            SyncOutcome.Failed -> SyncResult.Failed
        }
    }

    /** 应用一次成功的远程拉取：更新题库与来源，并标记断路器。 */
    private fun applyFetch(outcome: SyncOutcome) {
        if (outcome !is SyncOutcome.Applied) return
        _bank.value = outcome.bank
        _bankSource.value = BankSource.REMOTE
        bankRepo.remoteApplyPending = true
    }

    /** 回到前台时刷新远程真题，距上次尝试不足 minIntervalMs 时跳过。 */
    suspend fun refreshPapersIfStale(minIntervalMs: Long = 6 * 3600 * 1000L) {
        val now = System.currentTimeMillis()
        if (now - papersRepo.lastAttempt < minIntervalMs) return
        papersRepo.lastAttempt = now
        when (val outcome = papersRepo.fetchRemote(_papersBank.value.sets.size)) {
            is SyncOutcome.Applied -> {
                _papersBank.value = outcome.bank
                _papersState.value = PapersState.Ready
            }
            SyncOutcome.Failed -> {
                // 手头没有真题时才报失败；已有真题时静默兜底（与 iOS 一致）。
                if (_papersBank.value.questions.isEmpty()) {
                    _papersState.value = PapersState.Failed
                }
            }
        }
    }

    /**
     * 真题页重试按钮：不受 6 小时节流限制，直接拉取并返回本次同步的结果。
     */
    suspend fun refreshPapersNow(): SyncResult {
        return when (val outcome = papersRepo.fetchRemote(_papersBank.value.sets.size)) {
            is SyncOutcome.Applied -> {
                _papersBank.value = outcome.bank
                _papersState.value = PapersState.Ready
                outcome.result
            }
            SyncOutcome.Failed -> {
                if (_papersBank.value.questions.isEmpty()) {
                    _papersState.value = PapersState.Failed
                }
                SyncResult.Failed
            }
        }
    }

    /** 保存一题的答案（首次作答即锁定；同一题以后再答会覆盖旧记录）。 */
    fun saveAnswer(question: Question, selectedIndex: Int) {
        viewModelScope.launch {
            dao.upsertAnswer(
                AnswerEntity(
                    questionId = question.id,
                    selectedIndex = selectedIndex,
                    isCorrect = selectedIndex == question.correctIndex,
                    answeredAt = System.currentTimeMillis(),
                    setDate = question.setDate,
                ),
            )
        }
    }

    /** 整段文字的标记整体替换（MarkableText 回调给出的已合并好的完整列表）。 */
    fun saveMarks(questionId: String, field: String, marks: List<TextMark>) {
        viewModelScope.launch {
            dao.deleteMarks(questionId, field)
            dao.insertMarks(
                marks.map {
                    MarkEntity(
                        questionId = questionId,
                        field = field,
                        start = it.start,
                        end = it.end,
                        kind = it.kind.raw,
                        selectedText = it.selectedText,
                    )
                },
            )
        }
    }

    /** 某题某字段的标记。 */
    fun marksFor(questionId: String, field: String): List<TextMark> =
        marks.value.filter { it.questionId == questionId && it.field == field }
            .sortedBy { it.start }
            .map {
                TextMark(
                    it.start,
                    it.end,
                    MarkKind.fromRaw(it.kind),
                    it.selectedText,
                )
            }

    /** 今日题集：按日期选（优先当天，其次补做最早未完成的一套）。 */
    fun todaySet(): DailySet? =
        TodayPicker.pick(_bank.value.sets, answers.value.keys, DateUtils.todayKey())

    fun setByDate(setDate: String): DailySet? =
        _bank.value.sets.firstOrNull { it.setDate == setDate }

    /** 按考试日期找一套真题（真题页用，与每日题库分开查）。 */
    fun papersSetByDate(setDate: String): DailySet? =
        _papersBank.value.sets.firstOrNull { it.setDate == setDate }

    // MARK: - 备份导出 / 导入

    fun exportBackupJson(): String =
        BackupIO.export(answers.value.values.toList(), marks.value)

    /**
     * 合并导入备份：答案按 questionID，已存在则保留；标记按 (questionID, field)
     * 为单位，本机该字段已有任何标记时整组跳过。返回新增的答案条数。
     */
    suspend fun importBackupJson(text: String): Result<Int> {
        val parsed = BackupIO.parse(text) ?: return Result.failure(
            IllegalArgumentException("备份文件格式不对，无法导入。"),
        )
        val existingAnswers = dao.getAnswersOnce().map { it.questionId }.toSet()
        var added = 0
        for (answer in parsed.answers) {
            if (answer.questionId in existingAnswers) continue
            if (answer.questionId.isEmpty()) continue
            dao.upsertAnswer(answer)
            added++
        }
        val existingMarkFields = dao.getMarksOnce()
            .map { "${it.questionId}|${it.field}" }.toSet()
        val marksByField = parsed.marks.groupBy { "${it.questionId}|${it.field}" }
        for ((key, group) in marksByField) {
            if (key in existingMarkFields) continue
            dao.insertMarks(group)
        }
        return Result.success(added)
    }
}
