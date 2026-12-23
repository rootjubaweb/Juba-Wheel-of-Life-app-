package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.FocusSoundscapeMode
import com.example.core.SpatialFix
import com.example.data.ai.JubaAiRepository
import com.example.data.ai.JubaCoachRole
import com.example.data.ai.VisionAspectRatio
import com.example.data.ai.VisionImageSize
import com.example.data.model.CompassStrategy
import com.example.data.model.DomainWheelScore
import com.example.data.model.HabitItem
import com.example.data.model.JubaTask
import com.example.data.model.LifeDomain
import com.example.data.model.LifeLog
import com.example.data.model.UserProfile
import com.example.data.model.WalletEntry
import com.example.data.remote.GoogleBookItem
import com.example.data.remote.GoogleBooksService
import com.example.data.remote.PrayerTimesData
import com.example.data.remote.SpiritualApiClient
import com.example.data.repository.JubaFirestoreRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "JubaOsViewModel"

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Loading(val label: String) : AiTaskState
    data class Streaming(val text: String) : AiTaskState
    data class Success(val text: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

sealed interface VisionImageState {
    data object Idle : VisionImageState
    data object Loading : VisionImageState
    data class Success(val bitmap: Bitmap) : VisionImageState
    data class Error(val message: String) : VisionImageState
}

data class CoachMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String
)

enum class FocusTimerMode(val labelAr: String, val minutes: Int) {
    POMODORO_25("بومودورو 25 د", 25),
    ULTRADIAN_90("إيقاع فوق يومي 90 د", 90),
    MICRO_2("قاعدة الدقيقتين", 2)
}

data class FocusTimerState(
    val mode: FocusTimerMode = FocusTimerMode.POMODORO_25,
    val remainingSeconds: Int = 25 * 60,
    val running: Boolean = false,
    val soundscape: FocusSoundscapeMode = FocusSoundscapeMode.OFF
)

data class JubaDashboardData(
    val profile: UserProfile = UserProfile(),
    val tasks: List<JubaTask> = emptyList(),
    val transactions: List<WalletEntry> = emptyList(),
    val habits: List<HabitItem> = emptyList(),
    val compass: CompassStrategy = CompassStrategy(),
    val logs: List<LifeLog> = emptyList(),
    val wheelScores: List<DomainWheelScore> = emptyList(),
    val productivityEfficiency: Float = 0f, // Outputs / Inputs
    val permaAverage: Float = 7.2f,
    val weeklyPlannedMinutes: Long = 0L,
    val firestoreError: String? = null
)

class JubaOsViewModel(
    private val repository: JubaFirestoreRepository,
    private val aiRepository: JubaAiRepository,
    private val currentUserId: String,
    initialDisplayName: String?
) : ViewModel() {

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _prayerData = MutableStateFlow(PrayerTimesData())
    val prayerData: StateFlow<PrayerTimesData> = _prayerData.asStateFlow()

    private val _spatialFix = MutableStateFlow(SpatialFix())
    val spatialFix: StateFlow<SpatialFix> = _spatialFix.asStateFlow()

    private val _timerState = MutableStateFlow(FocusTimerState())
    val timerState: StateFlow<FocusTimerState> = _timerState.asStateFlow()
    private var timerJob: Job? = null

    // AI States across JUBA modules
    private val _generalAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val generalAiState: StateFlow<AiTaskState> = _generalAiState.asStateFlow()

    private val _compassAiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val compassAiState: StateFlow<AiTaskState> = _compassAiState.asStateFlow()

    private val _visionImageState = MutableStateFlow<VisionImageState>(VisionImageState.Idle)
    val visionImageState: StateFlow<VisionImageState> = _visionImageState.asStateFlow()

    private val _storyboardState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val storyboardState: StateFlow<AiTaskState> = _storyboardState.asStateFlow()

    private val _bookResults = MutableStateFlow<List<GoogleBookItem>>(GoogleBooksService.foundationalBooks)
    val bookResults: StateFlow<List<GoogleBookItem>> = _bookResults.asStateFlow()

    private val _booksLoading = MutableStateFlow(false)
    val booksLoading: StateFlow<Boolean> = _booksLoading.asStateFlow()

    // Multi-turn Coach Chat
    private val _coachRole = MutableStateFlow(JubaCoachRole.FEYNMAN)
    val coachRole: StateFlow<JubaCoachRole> = _coachRole.asStateFlow()

    private val _coachMessages = MutableStateFlow<List<CoachMessage>>(
        listOf(
            CoachMessage(
                id = 1L,
                fromUser = false,
                text = "أهلاً بك في <JUBA/> — اختر الدور الذي تحتاجه الآن (شريك فاينمان، مرشد الطوارئ ACT، مستشار الثروة، أو محلل OODA) ولنبدأ بخطوة واحدة هادئة."
            )
        )
    )
    val coachMessages: StateFlow<List<CoachMessage>> = _coachMessages.asStateFlow()

    private val _coachStreaming = MutableStateFlow(false)
    val coachStreaming: StateFlow<Boolean> = _coachStreaming.asStateFlow()

    private val _firestoreStreamError = MutableStateFlow<String?>(null)

    private fun <T> safeFlow(flow: kotlinx.coroutines.flow.Flow<T>, fallback: T) =
        flow.catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val msg = (fsErr ?: error).localizedMessage ?: "تعذر مزامنة البيانات السحابية"
            Log.w(TAG, "Stream error: $msg", error)
            _firestoreStreamError.value = msg
            emit(fallback)
        }

    // Unified Data-Driven State combining all 6 Firestore collections
    val dashboard: StateFlow<JubaDashboardData> = combine(
        safeFlow(repository.observeProfile(currentUserId), null),
        safeFlow(repository.observeTasks(currentUserId), emptyList()),
        safeFlow(repository.observeTransactions(currentUserId), emptyList()),
        safeFlow(repository.observeHabits(currentUserId), emptyList()),
        safeFlow(repository.observeCompass(currentUserId), null),
        safeFlow(repository.observeLogs(currentUserId), emptyList()),
        _firestoreStreamError
    ) { arr ->
        val profile = (arr[0] as? UserProfile) ?: UserProfile(userId = currentUserId)
        @Suppress("UNCHECKED_CAST")
        val tasks = arr[1] as List<JubaTask>
        @Suppress("UNCHECKED_CAST")
        val transactions = arr[2] as List<WalletEntry>
        @Suppress("UNCHECKED_CAST")
        val habits = arr[3] as List<HabitItem>
        val compass = (arr[4] as? CompassStrategy) ?: CompassStrategy(userId = currentUserId)
        @Suppress("UNCHECKED_CAST")
        val logs = arr[5] as List<LifeLog>
        val fsErr = arr[6] as? String

        val wheelScores = computeDataDrivenWheel(profile, tasks, transactions, habits, logs)
        val totalTasks = tasks.size.coerceAtLeast(1)
        val doneTasks = tasks.count { it.completed }
        val efficiency = (doneTasks.toFloat() / totalTasks.toFloat()) * 100f
        val permaAvg = (profile.permaP + profile.permaE + profile.permaR + profile.permaM + profile.permaA) / 5f
        val plannedMins = tasks.filter { !it.completed }.sumOf { it.estimatedMinutes }

        JubaDashboardData(
            profile = profile,
            tasks = tasks.sortedByDescending { it.createdAt?.seconds ?: 0L },
            transactions = transactions.sortedByDescending { it.createdAt?.seconds ?: 0L },
            habits = habits.sortedByDescending { it.streakDays },
            compass = compass,
            logs = logs.sortedByDescending { it.createdAt?.seconds ?: 0L },
            wheelScores = wheelScores,
            productivityEfficiency = efficiency,
            permaAverage = permaAvg,
            weeklyPlannedMinutes = plannedMins,
            firestoreError = fsErr
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = JubaDashboardData()
    )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialDisplayName)
        }
        refreshPrayerTimes()
    }

    // Automatic Data-Driven Wheel Calculation (0..10 per domain from real user records)
    private fun computeDataDrivenWheel(
        profile: UserProfile,
        tasks: List<JubaTask>,
        transactions: List<WalletEntry>,
        habits: List<HabitItem>,
        logs: List<LifeLog>
    ): List<DomainWheelScore> {
        return LifeDomain.entries.map { domain ->
            val domainTasksDone = tasks.count { it.domain == domain.code && it.completed }
            val domainHabits = habits.filter { it.domain == domain.code }
            val domainHabitPoints = domainHabits.sumOf { (if (it.completedToday) 1.5 else 0.5) + (it.streakDays.coerceAtMost(30) * 0.08) }
            val domainLogs = logs.filter { it.domain == domain.code }
            val logPoints = domainLogs.size * 1.1

            val extraPoints = when (domain) {
                LifeDomain.SPIRITUAL -> (profile.adhkarCount.coerceAtMost(100) * 0.03) + (if (profile.quranPage > 1) 1.5 else 0.0)
                LifeDomain.FINANCE -> (transactions.size.coerceAtMost(10) * 0.65) +
                    (if (transactions.any { it.kind == "SAVING" || it.kind == "INVESTMENT" }) 2.0 else 0.0)
                LifeDomain.HEALTH -> (profile.energyPhysical / 25.0) + (logs.count { it.kind == "GYM" } * 1.4)
                LifeDomain.SELF -> (if (profile.hawkinsLevel >= 200) 2.0 else 1.0) + (profile.permaM * 0.25)
                else -> 1.5
            }

            val rawScore = (1.5 + domainTasksDone * 1.4 + domainHabitPoints + logPoints + extraPoints)
                .toFloat()
                .coerceIn(0f, 10f)

            val maturity = when {
                rawScore >= 7.5f -> "مبادرة"
                rawScore >= 4.5f -> "وسيط"
                else -> "تأسيس"
            }

            val count = domainTasksDone + domainHabits.size + domainLogs.size +
                if (domain == LifeDomain.FINANCE) transactions.size else 0

            DomainWheelScore(
                domain = domain,
                score = rawScore,
                maturityStageAr = maturity,
                isFocusSeason = profile.focusDomains.contains(domain.code),
                activitiesCount = count
            )
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun clearGeneralAi() {
        _generalAiState.value = AiTaskState.Idle
    }

    fun refreshPrayerTimes(fix: SpatialFix = _spatialFix.value) {
        _spatialFix.value = fix
        viewModelScope.launch {
            _prayerData.value = SpiritualApiClient.fetchPrayerAndAyah(
                latitude = fix.latitude,
                longitude = fix.longitude,
                locationLabel = fix.label
            )
        }
    }

    // --- FOCUS TIMER (25m / 90m / 2m) ---
    fun selectTimerMode(mode: FocusTimerMode) {
        timerJob?.cancel()
        _timerState.value = _timerState.value.copy(
            mode = mode,
            remainingSeconds = mode.minutes * 60,
            running = false
        )
    }

    fun toggleFocusTimer() {
        val current = _timerState.value
        if (current.running) {
            timerJob?.cancel()
            _timerState.value = current.copy(running = false)
        } else {
            _timerState.value = current.copy(running = true)
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (_timerState.value.remainingSeconds > 0 && _timerState.value.running) {
                    delay(1000L)
                    _timerState.value = _timerState.value.copy(
                        remainingSeconds = (_timerState.value.remainingSeconds - 1).coerceAtLeast(0)
                    )
                }
                if (_timerState.value.remainingSeconds == 0) {
                    _timerState.value = _timerState.value.copy(running = false)
                    addLifeLog(
                        kind = "STUDY",
                        domain = LifeDomain.CAREER.code,
                        title = "إتمام جلسة ${_timerState.value.mode.labelAr}",
                        detail = "جلسة تركيز وتدفق كاملة دون تشتيت."
                    )
                    _statusBanner.value = "أحسنت! تم توثيق جلسة التركيز وتحديث العجلة تلقائياً."
                }
            }
        }
    }

    fun resetFocusTimer() {
        timerJob?.cancel()
        val mode = _timerState.value.mode
        _timerState.value = _timerState.value.copy(
            remainingSeconds = mode.minutes * 60,
            running = false
        )
    }

    fun setSoundscape(mode: FocusSoundscapeMode) {
        _timerState.value = _timerState.value.copy(soundscape = mode)
    }

    // --- FIRESTORE MUTATIONS ---
    fun addTask(
        title: String,
        microStep: String,
        domain: LifeDomain,
        quadrant: String,
        coreToday: Boolean,
        highImpact8020: Boolean,
        estimatedMinutes: Long
    ) {
        viewModelScope.launch {
            val res = repository.addTask(
                currentUserId, title, microStep, domain.code, quadrant, coreToday, highImpact8020, estimatedMinutes
            )
            _statusBanner.value = res.fold(
                onSuccess = { "تمت إضافة المهمة وحفظها سحابياً." },
                onFailure = { it.localizedMessage ?: "تعذر حفظ المهمة" }
            )
        }
    }

    fun toggleTask(task: JubaTask) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(currentUserId, task.id, !task.completed)
        }
    }

    fun promoteTaskQuadrant(task: JubaTask, quadrant: String, coreToday: Boolean) {
        viewModelScope.launch {
            repository.updateTaskQuadrantAndCore(currentUserId, task.id, quadrant, coreToday)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch { repository.deleteTask(currentUserId, taskId) }
    }

    fun addWalletEntry(
        title: String,
        amount: Double,
        kind: String,
        pillar: String,
        placeName: String = ""
    ) {
        viewModelScope.launch {
            val res = repository.addWalletEntry(currentUserId, title, amount, kind, pillar, placeName)
            _statusBanner.value = res.fold(
                onSuccess = { "تم تسجيل الحركة المالية وتحديث عمود الثروة." },
                onFailure = { it.localizedMessage ?: "تعذر حفظ الحركة المالية" }
            )
        }
    }

    fun addHabit(title: String, domain: LifeDomain, kind: String, cue: String, microAction: String) {
        viewModelScope.launch {
            val res = repository.addHabit(currentUserId, title, domain.code, kind, cue, microAction)
            _statusBanner.value = res.fold(
                onSuccess = { "تمت إضافة العادة بنظام التدرج غير العقابي." },
                onFailure = { it.localizedMessage ?: "تعذر إضافة العادة" }
            )
        }
    }

    fun checkInHabit(habit: HabitItem) {
        viewModelScope.launch {
            repository.checkInHabit(currentUserId, habit)
        }
    }

    fun incrementAdhkar(by: Long = 1L) {
        val current = dashboard.value.profile.adhkarCount
        viewModelScope.launch {
            repository.updateProfileFields(currentUserId, mapOf("adhkarCount" to (current + by).coerceAtMost(10_000L)))
        }
    }

    fun updateQuranPage(page: Long) {
        viewModelScope.launch {
            repository.updateProfileFields(currentUserId, mapOf("quranPage" to page.coerceIn(1L, 604L)))
        }
    }

    fun toggleFocusDomain(domain: LifeDomain) {
        val current = dashboard.value.profile.focusDomains.toMutableList()
        if (current.contains(domain.code)) {
            if (current.size > 1) current.remove(domain.code)
        } else {
            if (current.size >= 5) {
                _statusBanner.value = "موسم التركيز المثالي من 3 إلى 5 مجالات فقط لحماية طاقتك."
                return
            }
            current.add(domain.code)
        }
        viewModelScope.launch {
            repository.updateProfileFields(currentUserId, mapOf("focusDomains" to current))
        }
    }

    fun updateWellbeing(permaP: Long, permaE: Long, permaR: Long, permaM: Long, permaA: Long, hawkins: Long) {
        viewModelScope.launch {
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "permaP" to permaP.coerceIn(0, 10),
                    "permaE" to permaE.coerceIn(0, 10),
                    "permaR" to permaR.coerceIn(0, 10),
                    "permaM" to permaM.coerceIn(0, 10),
                    "permaA" to permaA.coerceIn(0, 10),
                    "hawkinsLevel" to hawkins.coerceIn(20, 1000)
                )
            )
            _statusBanner.value = "تم تحديث مقياس PERMA وسلم وعي هاوكنز."
        }
    }

    fun updateEnergy(physical: Long, emotional: Long, mental: Long, spiritual: Long) {
        viewModelScope.launch {
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "energyPhysical" to physical.coerceIn(0, 100),
                    "energyEmotional" to emotional.coerceIn(0, 100),
                    "energyMental" to mental.coerceIn(0, 100),
                    "energySpiritual" to spiritual.coerceIn(0, 100)
                )
            )
        }
    }

    fun updateJohari(open: String, blind: String, hidden: String, unknown: String) {
        viewModelScope.launch {
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "johariOpen" to open.take(500),
                    "johariBlind" to blind.take(500),
                    "johariHidden" to hidden.take(500),
                    "johariUnknown" to unknown.take(500)
                )
            )
            _statusBanner.value = "تم حفظ نافذة جوهاري."
        }
    }

    fun updateDailyRitualSettings(bufferMinutes: Long, dailyJoy: String, weeklyCapHours: Long) {
        viewModelScope.launch {
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "bufferMinutes" to bufferMinutes.coerceIn(0, 480),
                    "dailyJoy" to dailyJoy.take(200),
                    "weeklyCapacityHours" to weeklyCapHours.coerceIn(1, 168)
                )
            )
            _statusBanner.value = "تم حفظ هامش المرونة ومتعة اليوم."
        }
    }

    fun saveCompass(strategy: CompassStrategy) {
        viewModelScope.launch {
            val res = repository.saveCompassStrategy(currentUserId, strategy)
            _statusBanner.value = res.fold(
                onSuccess = { "تم حفظ البوصلة الاستراتيجية (90 يوماً)." },
                onFailure = { it.localizedMessage ?: "تعذر حفظ البوصلة" }
            )
        }
    }

    fun addLifeLog(
        kind: String,
        domain: String,
        title: String,
        detail: String,
        locationLabel: String = _spatialFix.value.label,
        lat: Double = _spatialFix.value.latitude,
        lng: Double = _spatialFix.value.longitude
    ) {
        viewModelScope.launch {
            val res = repository.addLifeLog(
                currentUserId, kind, domain, title, detail, 12L, locationLabel, lat, lng
            )
            if (res.isSuccess) {
                _statusBanner.value = "تم تسجيل النشاط وتحديث عجلة الحياة."
            }
        }
    }

    // --- AI FEATURE INTEGRATIONS ---

    // A. Low-Latency Smart Wallet NLP -> Firestore
    fun addSmartWalletNatural(input: String) {
        if (input.isBlank()) return
        viewModelScope.launch {
            _generalAiState.value = AiTaskState.Loading("تحليل العملية المالية بالذكاء الفائق السرعة...")
            try {
                val parsed = aiRepository.parseSmartWalletText(input)
                repository.addWalletEntry(
                    currentUserId, parsed.title, parsed.amount, parsed.kind, parsed.pillar, parsed.placeName, input
                )
                _generalAiState.value = AiTaskState.Success(
                    "تم تسجيل: ${parsed.title} — ${parsed.amount} (${parsed.pillar})"
                )
            } catch (e: TimeoutCancellationException) {
                _generalAiState.value = AiTaskState.Error("انتهت مهلة التحليل، حاول مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart wallet parse failed", e)
                _generalAiState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر تحليل النص المالي")
            }
        }
    }

    // B. Low-Latency "قسّم المهمة" Task Splitter -> Firestore
    fun splitTaskWithAi(task: JubaTask) {
        viewModelScope.launch {
            _generalAiState.value = AiTaskState.Loading("تقسيم «${task.title}» إلى خطوات مصغّرة...")
            try {
                val split = aiRepository.splitTaskMicroSteps(task.title)
                repository.updateTaskSubSteps(currentUserId, task.id, split.subSteps, split.microStep)
                _generalAiState.value = AiTaskState.Success(
                    "خطوة البداية المصغّرة: ${split.microStep}\n\n" +
                        split.subSteps.mapIndexed { idx, s -> "${idx + 1}. $s" }.joinToString("\n")
                )
            } catch (e: TimeoutCancellationException) {
                _generalAiState.value = AiTaskState.Error("انتهت مهلة تقسيم المهمة.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Split task failed", e)
                _generalAiState.value = AiTaskState.Error(e.localizedMessage ?: "فشل تقسيم المهمة")
            }
        }
    }

    // C. Low-Latency COM-B Non-Punitive Habit Diagnosis -> Firestore
    fun diagnoseHabitWithAi(habit: HabitItem, obstacle: String) {
        viewModelScope.launch {
            _generalAiState.value = AiTaskState.Loading("تشخيص العادة بنموذج COM-B بدون عقاب...")
            try {
                val diag = aiRepository.diagnoseHabitComB(habit.title, obstacle)
                repository.saveHabitComBDiagnosis(currentUserId, habit.id, diag.diagnosis, diag.tinyMicroAction)
                _generalAiState.value = AiTaskState.Success(
                    "تشخيص COM-B:\n${diag.diagnosis}\n\nخطوة كايزن البديلة:\n${diag.tinyMicroAction}"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "COM-B diagnosis failed", e)
                _generalAiState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر تشخيص العادة")
            }
        }
    }

    // D. High-Thinking Deep Strategic Compass Synthesis
    fun synthesizeCompassWithHighThinking(strategy: CompassStrategy) {
        viewModelScope.launch {
            _compassAiState.value = AiTaskState.Loading("التفكير العميق يبني خطة 90 يوماً (OKRs + BSC + WOOP + BOM)...")
            try {
                val text = aiRepository.synthesizeCompassStrategy(
                    coreValues = strategy.coreValues,
                    ikigai = strategy.ikigaiSummary,
                    swot = strategy.swotText,
                    pestle = strategy.pestleText
                ) { partial ->
                    _compassAiState.value = AiTaskState.Streaming(partial)
                }
                _compassAiState.value = AiTaskState.Success(text)
            } catch (e: TimeoutCancellationException) {
                _compassAiState.value = AiTaskState.Error("استغرق التفكير العميق وقتاً أطول من المتوقع — حاول مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "High thinking compass failed", e)
                _compassAiState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر التوليف الاستراتيجي")
            }
        }
    }

    // E. Google Search Grounded PESTLE Radar
    fun runPestleSearchRadar(fieldTopic: String) {
        viewModelScope.launch {
            _compassAiState.value = AiTaskState.Loading("جاري مسح رادار الواقع الخارجي عبر بحث Google...")
            try {
                val prompt = """
                    استخدم بحث Google الحي لبناء بطاقة رادار الواقع الخارجي (PESTLE: اقتصادي، تقني، اجتماعي، قانوني/مهني) لمجال: "$fieldTopic" خلال العام الحالي، مع ربطه بـ 3 فرص وتهديدات عملية لشخص يبني مساره في JUBA OS 2.1. أجب بالعربية بإيجاز منظم.
                """.trimIndent()
                val text = aiRepository.runSearchGroundedQuery(prompt) { partial ->
                    _compassAiState.value = AiTaskState.Streaming(partial)
                }
                _compassAiState.value = AiTaskState.Success(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PESTLE search failed", e)
                _compassAiState.value = AiTaskState.Error(e.localizedMessage ?: "فشل رادار البحث الحي")
            }
        }
    }

    // F. Spatial / Maps Grounded Place Discovery
    fun discoverNearbyPlaces(category: String) {
        val fix = _spatialFix.value
        viewModelScope.launch {
            _generalAiState.value = AiTaskState.Loading("استكشاف الأماكن القريبة المرتبطة بموقعك...")
            try {
                val text = aiRepository.suggestSpatialPlaces(
                    fix.latitude, fix.longitude, fix.label, category
                ) { partial ->
                    _generalAiState.value = AiTaskState.Streaming(partial)
                }
                _generalAiState.value = AiTaskState.Success(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Spatial discovery failed", e)
                _generalAiState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر جلب اقتراحات الأماكن")
            }
        }
    }

    // G. Multimodal Image Receipt Scanner -> Firestore
    fun scanReceiptImage(bitmap: Bitmap) {
        viewModelScope.launch {
            _generalAiState.value = AiTaskState.Loading("قراءة الفاتورة وتحليل البنود بالرؤية الذكية...")
            try {
                val parsed = aiRepository.scanReceiptBitmap(bitmap)
                repository.addWalletEntry(
                    currentUserId, parsed.title, parsed.amount, parsed.kind, parsed.pillar, parsed.placeName, "مسح ضوئي للفاتورة"
                )
                _generalAiState.value = AiTaskState.Success(
                    "تم استخراج الفاتورة وتسجيلها:\n${parsed.title} — ${parsed.amount} (${parsed.pillar})"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Receipt scan failed", e)
                _generalAiState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر تحليل صورة الفاتورة")
            }
        }
    }

    // H. Multimodal Book/Notes Vision Analyzer (Feynman Flashcards)
    fun analyzeStudyPhoto(bitmap: Bitmap, question: String) {
        viewModelScope.launch {
            _generalAiState.value = AiTaskState.Loading("تحويل الصورة إلى خلاصة فاينمان وبطاقات استرجاع نشط...")
            try {
                val text = aiRepository.analyzeStudyImage(bitmap, question) { partial ->
                    _generalAiState.value = AiTaskState.Streaming(partial)
                }
                repository.addLifeLog(
                    currentUserId, "STUDY", LifeDomain.CAREER.code, "تحليل مذاكرة بصري", text.take(1500), 15L
                )
                _generalAiState.value = AiTaskState.Success(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study photo analysis failed", e)
                _generalAiState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر تحليل الصورة الدراسية")
            }
        }
    }

    // I. Multimodal Video Analysis (Coursera / Gym Form)
    fun analyzeVideoClip(videoBytes: ByteArray, mimeType: String, prompt: String) {
        viewModelScope.launch {
            _generalAiState.value = AiTaskState.Loading("تحليل محتوى الفيديو واستخلاص النقاط الجوهرية...")
            try {
                val text = aiRepository.analyzeVideoBytes(videoBytes, mimeType, prompt) { partial ->
                    _generalAiState.value = AiTaskState.Streaming(partial)
                }
                repository.addLifeLog(
                    currentUserId, "STUDY", LifeDomain.HEALTH.code, "تحليل فيديو ذكي", text.take(1500), 15L
                )
                _generalAiState.value = AiTaskState.Success(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video analysis failed", e)
                _generalAiState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر تحليل الفيديو")
            }
        }
    }

    // J. Audio Transcription & GTD Brain Dump Extraction
    fun transcribeVoiceBrainDump(audioBytes: ByteArray) {
        viewModelScope.launch {
            _generalAiState.value = AiTaskState.Loading("تفريغ التسجيل الصوتي واستخراج مهام GTD...")
            try {
                val dump = aiRepository.transcribeAndExtractBrainDump(audioBytes)
                dump.extractedTasks.forEach { t ->
                    repository.addTask(
                        currentUserId, t, "خطوة أولى دقيقتان", LifeDomain.SELF.code, "INBOX", false, false, 20L
                    )
                }
                repository.addLifeLog(
                    currentUserId, "CLOSING", LifeDomain.SELF.code, "تفريغ صوتي للذهن",
                    "${dump.transcript}\n\nملخص: ${dump.reflectionSummary}".take(2000), 10L
                )
                val tasksMsg = if (dump.extractedTasks.isNotEmpty()) {
                    "\n\nتمت إضافة ${dump.extractedTasks.size} مهمة إلى صندوق وارد GTD:\n• " +
                        dump.extractedTasks.joinToString("\n• ")
                } else ""
                _generalAiState.value = AiTaskState.Success(
                    "النص المفرّغ:\n${dump.transcript}\n\nالخلاصة: ${dump.reflectionSummary}$tasksMsg"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio transcription failed", e)
                _generalAiState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر تفريغ التسجيل الصوتي")
            }
        }
    }

    // K. Voice Companion Real-Time Turn (Audio In -> Text + TTS callback)
    fun sendVoiceCompanionTurn(audioBytes: ByteArray, onSpokenReplyReady: (String) -> Unit) {
        val role = _coachRole.value
        viewModelScope.launch {
            _coachStreaming.value = true
            _coachMessages.value = _coachMessages.value + CoachMessage(
                System.currentTimeMillis(), true, "🎙️ رسالة صوتية (${role.titleAr})"
            )
            try {
                val reply = aiRepository.respondToVoiceAudio(audioBytes, "audio/mp4", role)
                _coachMessages.value = _coachMessages.value + CoachMessage(
                    System.currentTimeMillis() + 1, false, reply
                )
                onSpokenReplyReady(reply)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice companion failed", e)
                _coachMessages.value = _coachMessages.value + CoachMessage(
                    System.currentTimeMillis() + 1, false, "خطأ صوتي: ${e.localizedMessage ?: "تعذر الرد"}"
                )
            } finally {
                _coachStreaming.value = false
            }
        }
    }

    // L. Multi-turn Specialist Coach Chat
    fun selectCoachRole(role: JubaCoachRole) {
        _coachRole.value = role
        _coachMessages.value = listOf(
            CoachMessage(
                id = System.currentTimeMillis(),
                fromUser = false,
                text = "تم تفعيل وضع «${role.titleAr}» — ${role.subtitleAr}. اكتب أو سجّل صوتك الآن."
            )
        )
    }

    fun sendCoachMessage(message: String) {
        val clean = message.trim()
        if (clean.isEmpty() || _coachStreaming.value) return
        val role = _coachRole.value
        val existingMsgs = _coachMessages.value
        val historyPairs = mutableListOf<Pair<String, String>>()
        var pendingUser: String? = null
        existingMsgs.drop(1).forEach { msg ->
            if (msg.fromUser) pendingUser = msg.text
            else if (pendingUser != null) {
                historyPairs.add(pendingUser!! to msg.text)
                pendingUser = null
            }
        }

        val replyId = System.currentTimeMillis() + 1
        _coachMessages.value = existingMsgs +
            CoachMessage(System.currentTimeMillis(), true, clean) +
            CoachMessage(replyId, false, "...")
        _coachStreaming.value = true

        viewModelScope.launch {
            try {
                val finalReply = aiRepository.sendCoachChatTurn(role, historyPairs, clean) { partial ->
                    _coachMessages.value = _coachMessages.value.map {
                        if (it.id == replyId) it.copy(text = partial) else it
                    }
                }
                _coachMessages.value = _coachMessages.value.map {
                    if (it.id == replyId) it.copy(text = finalReply.ifBlank { "لم يصل رد، حاول مجدداً." }) else it
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Coach chat failed", e)
                _coachMessages.value = _coachMessages.value.map {
                    if (it.id == replyId) it.copy(text = "تعذر الاتصال: ${e.localizedMessage ?: "خطأ غير متوقع"}") else it
                }
            } finally {
                _coachStreaming.value = false
            }
        }
    }

    // M. High-Quality Image Generation (Vision Board 1K/2K/4K + Aspect Ratio)
    fun generateVisionArtwork(
        prompt: String,
        aspectRatio: VisionAspectRatio,
        imageSize: VisionImageSize,
        duotoneStyle: Boolean
    ) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _visionImageState.value = VisionImageState.Loading
            try {
                val bmp = aiRepository.generateVisionImage(prompt, aspectRatio, imageSize, duotoneStyle)
                _visionImageState.value = VisionImageState.Success(bmp)
                repository.addLifeLog(
                    currentUserId, "VISION", LifeDomain.SELF.code, "لوحة رؤية بصرية (${aspectRatio.label} / ${imageSize.label})", prompt.take(500), 10L
                )
            } catch (e: TimeoutCancellationException) {
                _visionImageState.value = VisionImageState.Error("استغرق توليد الصورة أكثر من 60 ثانية — حاول مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision image generation failed", e)
                _visionImageState.value = VisionImageState.Error(e.localizedMessage ?: "تعذر توليد الصورة")
            }
        }
    }

    // N. Animate Goal / Photo into Cinematic Motion Storyboard (16:9 / 9:16)
    fun generateVisionMotionStoryboard(prompt: String, ratio: String, bitmap: Bitmap?) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _storyboardState.value = AiTaskState.Loading("تأليف مشاهد الفيديو التحفيزي بنسبة $ratio...")
            try {
                val text = aiRepository.generateMotionStoryboard(prompt, ratio, bitmap) { partial ->
                    _storyboardState.value = AiTaskState.Streaming(partial)
                }
                _storyboardState.value = AiTaskState.Success(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Motion storyboard failed", e)
                _storyboardState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر إنشاء القصة الحركية")
            }
        }
    }

    // O. Deep Life-Wheel & Johari Analysis
    fun analyzeLifeWheelDeeply() {
        val data = dashboard.value
        val summary = data.wheelScores.joinToString(" | ") {
            "${it.domain.shortAr}: ${String.format("%.1f", it.score)}/10 (${it.maturityStageAr})"
        }
        viewModelScope.launch {
            _generalAiState.value = AiTaskState.Loading("التفكير العميق يحلل عجلة الحياة والمنطقة العمياء...")
            try {
                val text = aiRepository.analyzeWheelAndWellbeing(
                    wheelSummary = summary,
                    permaAvg = data.permaAverage.toDouble(),
                    hawkins = data.profile.hawkinsLevel,
                    johariBlind = data.profile.johariBlind
                ) { partial ->
                    _generalAiState.value = AiTaskState.Streaming(partial)
                }
                _generalAiState.value = AiTaskState.Success(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Wheel analysis failed", e)
                _generalAiState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر تحليل العجلة")
            }
        }
    }

    // P. SOS Guided Rewiring (ABCDE + ACT)
    fun runSosAbcdeSupport(hawkins: Int, triggerText: String, onReadyToSpeak: (String) -> Unit) {
        viewModelScope.launch {
            _generalAiState.value = AiTaskState.Loading("تحضير استجابة هادئة ببروتوكول ACT / ABCDE...")
            try {
                val prompt = """
                    المستخدم فعّل بروتوكول الطوارئ SOS في JUBA OS 2.1:
                    مستوى سلم هاوكنز الحالي: $hawkins
                    المحفز أو الفكرة الضاغطة: "$triggerText"
                    قدّم استجابة دافئة غير عقابية تتبع:
                    1) قبول اللحظة (ACT) وتسمية الشعور بدون حكم
                    2) تفنيد هادئ للفكرة (ABCDE)
                    3) دعاء قصير أو تمرين تنفس (4-4-6) لمدة دقيقتين
                    4) خطوة صغيرة واحدة (حلقة OODA) الآن.
                """.trimIndent()
                val text = aiRepository.sendCoachChatTurn(JubaCoachRole.SOS_ACT, emptyList(), prompt) { partial ->
                    _generalAiState.value = AiTaskState.Streaming(partial)
                }
                repository.addLifeLog(
                    currentUserId, "SOS", LifeDomain.SELF.code, "تفعيل بروتوكول SOS (هاوكنز $hawkins)",
                    "المحفز: $triggerText\n\n$text".take(2000), 10L
                )
                _generalAiState.value = AiTaskState.Success(text)
                onReadyToSpeak(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "SOS AI failed", e)
                _generalAiState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر التواصل مع المرشد الآن")
            }
        }
    }

    // Q. Google Books Live Search + Active Recall Flashcards
    fun searchGoogleBooks(query: String) {
        if (query.isBlank()) {
            _bookResults.value = GoogleBooksService.foundationalBooks
            return
        }
        viewModelScope.launch {
            _booksLoading.value = true
            val found = GoogleBooksService.searchBooks(query)
            _bookResults.value = if (found.isNotEmpty()) found else GoogleBooksService.foundationalBooks
            _booksLoading.value = false
            if (found.isEmpty()) {
                _statusBanner.value = "لم يتم العثور على نتائج جديدة — تم عرض المكتبة التأسيسية."
            }
        }
    }

    fun generateBookRecallDeck(book: GoogleBookItem) {
        viewModelScope.launch {
            _generalAiState.value = AiTaskState.Loading("إنشاء بطاقات الاسترجاع النشط لكتاب «${book.title}»...")
            try {
                val text = aiRepository.generateActiveRecallDeck(book.title, book.authors) { partial ->
                    _generalAiState.value = AiTaskState.Streaming(partial)
                }
                repository.addLifeLog(
                    currentUserId,
                    "STUDY",
                    LifeDomain.CAREER.code,
                    "مكتبة جوبا: ${book.title}",
                    text.take(2000),
                    15L
                )
                _generalAiState.value = AiTaskState.Success(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Recall deck failed", e)
                _generalAiState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر توليد بطاقات الاسترجاع")
            }
        }
    }

    // R. Layer 5 Decision Engine (First Principles + Inversion + Second-Order + OODA)
    fun analyzeDecisionDeeply(decisionTopic: String) {
        if (decisionTopic.isBlank()) return
        viewModelScope.launch {
            _generalAiState.value = AiTaskState.Loading("محرك القرار (المبادئ الأولى + التفكير العكسي + OODA)...")
            try {
                val text = aiRepository.analyzeComplexDecision(decisionTopic) { partial ->
                    _generalAiState.value = AiTaskState.Streaming(partial)
                }
                repository.addLifeLog(
                    currentUserId,
                    "STUDY",
                    LifeDomain.SELF.code,
                    "تحليل قرار: ${decisionTopic.take(80)}",
                    text.take(2000),
                    12L
                )
                _generalAiState.value = AiTaskState.Success(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Decision analysis failed", e)
                _generalAiState.value = AiTaskState.Error(e.localizedMessage ?: "تعذر تحليل القرار")
            }
        }
    }

    fun clearCompassAi() {
        _compassAiState.value = AiTaskState.Idle
    }

    companion object {
        fun provideFactory(
            currentUserId: String,
            displayName: String?
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                JubaOsViewModel(
                    repository = JubaFirestoreRepository(db),
                    aiRepository = JubaAiRepository(),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName
                )
            }
        }
    }
}
