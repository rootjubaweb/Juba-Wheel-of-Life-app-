package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.CompassStrategy
import com.example.data.model.HabitItem
import com.example.data.model.HabitStage
import com.example.data.model.JubaTask
import com.example.data.model.LifeLog
import com.example.data.model.UserProfile
import com.example.data.model.WalletEntry
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class JubaFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول عبر Google للوصول لبيانات جوبا السحابية.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    suspend fun ensureUserProfile(uid: String, displayName: String?): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "تغير الحساب النشط" }
            val snap = userDoc(uid).get().await()
            if (!snap.exists()) {
                val cleanName = (displayName?.takeIf { it.isNotBlank() } ?: "مستخدم جوبا").take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "focusDomains" to listOf("SPIRITUAL", "HEALTH", "FINANCE", "CAREER"),
                    "weeklyCapacityHours" to 40L,
                    "bufferMinutes" to 45L,
                    "dailyJoy" to "مشي 20 دقيقة بدون شاشة + قهوة هادئة",
                    "permaP" to 7L,
                    "permaE" to 7L,
                    "permaR" to 7L,
                    "permaM" to 8L,
                    "permaA" to 7L,
                    "hawkinsLevel" to 250L,
                    "johariOpen" to "الالتزام بالتعلم المستمر والتحليل المنظم",
                    "johariBlind" to "الميل لتكديس المهام عند الحماس الزائد",
                    "johariHidden" to "تأجيل القرارات المالية الكبيرة خوفاً من الخطأ",
                    "johariUnknown" to "قدرات القيادة الإبداعية تحت الضغط الهادئ",
                    "adhkarCount" to 0L,
                    "quranPage" to 1L,
                    "energyPhysical" to 75L,
                    "energyEmotional" to 72L,
                    "energyMental" to 78L,
                    "energySpiritual" to 80L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDoc(uid).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateProfileFields(uid: String, fields: Map<String, Any>): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val payload = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- TASKS ---
    fun observeTasks(uid: String): Flow<List<JubaTask>> = observeSubcollection(uid, "tasks", JubaTask::class.java)

    suspend fun addTask(
        uid: String,
        title: String,
        microStep: String,
        domain: String,
        quadrant: String,
        coreToday: Boolean,
        highImpact8020: Boolean,
        estimatedMinutes: Long
    ): Result<Unit> {
        val cleanTitle = title.trim().take(160)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("عنوان المهمة مطلوب"))
        val path = "users/$uid/tasks"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val docRef = userDoc(uid).collection("tasks").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "microStep" to microStep.trim().take(200),
                "domain" to domain,
                "quadrant" to quadrant,
                "coreToday" to coreToday,
                "completed" to false,
                "highImpact8020" to highImpact8020,
                "estimatedMinutes" to estimatedMinutes.coerceIn(1L, 600L),
                "subSteps" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(uid: String, taskId: String, completed: Boolean): Result<Unit> {
        val path = "users/$uid/tasks/$taskId"
        return try {
            check(requireUserId() == uid)
            require(taskId.isNotBlank())
            userDoc(uid).collection("tasks").document(taskId).update(
                mapOf("completed" to completed, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTaskSubSteps(
        uid: String,
        taskId: String,
        subSteps: List<String>,
        microStep: String
    ): Result<Unit> {
        val path = "users/$uid/tasks/$taskId"
        return try {
            check(requireUserId() == uid)
            require(taskId.isNotBlank())
            val boundedSteps = subSteps.take(15).map { it.trim().take(160) }.filter { it.isNotEmpty() }
            userDoc(uid).collection("tasks").document(taskId).update(
                mapOf(
                    "subSteps" to boundedSteps,
                    "microStep" to microStep.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTaskQuadrantAndCore(
        uid: String,
        taskId: String,
        quadrant: String,
        coreToday: Boolean
    ): Result<Unit> {
        val path = "users/$uid/tasks/$taskId"
        return try {
            check(requireUserId() == uid)
            require(taskId.isNotBlank())
            userDoc(uid).collection("tasks").document(taskId).update(
                mapOf(
                    "quadrant" to quadrant,
                    "coreToday" to coreToday,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(uid: String, taskId: String): Result<Unit> =
        deleteSubdoc(uid, "tasks", taskId)

    // --- WALLET TRANSACTIONS ---
    fun observeTransactions(uid: String): Flow<List<WalletEntry>> =
        observeSubcollection(uid, "transactions", WalletEntry::class.java)

    suspend fun addWalletEntry(
        uid: String,
        title: String,
        amount: Double,
        kind: String,
        pillar: String,
        placeName: String = "",
        notes: String = ""
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty() || amount <= 0.0) {
            return Result.failure(IllegalArgumentException("أدخل عنواناً ومبلغاً صحيحاً"))
        }
        val path = "users/$uid/transactions"
        return try {
            check(requireUserId() == uid)
            val docRef = userDoc(uid).collection("transactions").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "amount" to amount.coerceIn(0.01, 1_000_000_000.0),
                "kind" to kind,
                "pillar" to pillar.trim().ifEmpty { "الإنفاق والادخار" }.take(60),
                "placeName" to placeName.trim().take(120),
                "notes" to notes.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWalletEntry(uid: String, txId: String): Result<Unit> =
        deleteSubdoc(uid, "transactions", txId)

    // --- HABITS (COM-B & WAA'I RECOVERY) ---
    fun observeHabits(uid: String): Flow<List<HabitItem>> =
        observeSubcollection(uid, "habits", HabitItem::class.java)

    suspend fun addHabit(
        uid: String,
        title: String,
        domain: String,
        kind: String,
        cue: String,
        microAction: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("عنوان العادة مطلوب"))
        val path = "users/$uid/habits"
        return try {
            check(requireUserId() == uid)
            val docRef = userDoc(uid).collection("habits").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "domain" to domain,
                "kind" to kind,
                "streakDays" to 0L,
                "stage" to HabitStage.SEED_7.code,
                "cue" to cue.trim().take(200),
                "microAction" to microAction.trim().take(200),
                "completedToday" to false,
                "comBDiagnosis" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // Non-punitive check-in: increments streak gently and never resets to zero harshly
    suspend fun checkInHabit(uid: String, habit: HabitItem): Result<Unit> {
        val path = "users/$uid/habits/${habit.id}"
        return try {
            check(requireUserId() == uid)
            require(habit.id.isNotBlank())
            val nextCompleted = !habit.completedToday
            val nextStreak = if (nextCompleted) (habit.streakDays + 1L).coerceAtMost(10_000L)
            else (habit.streakDays - 1L).coerceAtLeast(0L)
            val nextStage = HabitStage.fromStreak(nextStreak.toInt()).code
            userDoc(uid).collection("habits").document(habit.id).update(
                mapOf(
                    "completedToday" to nextCompleted,
                    "streakDays" to nextStreak,
                    "stage" to nextStage,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveHabitComBDiagnosis(
        uid: String,
        habitId: String,
        diagnosis: String,
        microAction: String
    ): Result<Unit> {
        val path = "users/$uid/habits/$habitId"
        return try {
            check(requireUserId() == uid)
            require(habitId.isNotBlank())
            userDoc(uid).collection("habits").document(habitId).update(
                mapOf(
                    "comBDiagnosis" to diagnosis.trim().take(400),
                    "microAction" to microAction.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- COMPASS STRATEGY (90-DAY) ---
    fun observeCompass(uid: String): Flow<CompassStrategy?> = flow {
        val path = "users/$uid/compass/active_quarter"
        emitAll(
            userDoc(uid).collection("compass").document("active_quarter")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            CompassStrategy::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCompassStrategy(uid: String, strategy: CompassStrategy): Result<Unit> {
        val path = "users/$uid/compass/active_quarter"
        return try {
            check(requireUserId() == uid)
            val docRef = userDoc(uid).collection("compass").document("active_quarter")
            val exists = docRef.get().await().exists()
            val boundedValues = strategy.coreValues.take(10).map { it.trim().take(40) }.filter { it.isNotEmpty() }
            if (exists) {
                docRef.update(
                    mapOf(
                        "quarterLabel" to strategy.quarterLabel.trim().ifEmpty { "Q1 — 90 يوماً" }.take(40),
                        "coreValues" to boundedValues,
                        "ikigaiSummary" to strategy.ikigaiSummary.trim().take(600),
                        "swotText" to strategy.swotText.trim().take(1500),
                        "pestleText" to strategy.pestleText.trim().take(1500),
                        "okrsText" to strategy.okrsText.trim().take(1500),
                        "bscText" to strategy.bscText.trim().take(1500),
                        "woopPlanB" to strategy.woopPlanB.trim().take(1500),
                        "bomList" to strategy.bomList.trim().take(1500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "quarterLabel" to strategy.quarterLabel.trim().ifEmpty { "Q1 — 90 يوماً" }.take(40),
                        "coreValues" to boundedValues,
                        "ikigaiSummary" to strategy.ikigaiSummary.trim().take(600),
                        "swotText" to strategy.swotText.trim().take(1500),
                        "pestleText" to strategy.pestleText.trim().take(1500),
                        "okrsText" to strategy.okrsText.trim().take(1500),
                        "bscText" to strategy.bscText.trim().take(1500),
                        "woopPlanB" to strategy.woopPlanB.trim().take(1500),
                        "bomList" to strategy.bomList.trim().take(1500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- LIFE LOGS (DATA-DRIVEN WHEEL FEEDERS) ---
    fun observeLogs(uid: String): Flow<List<LifeLog>> =
        observeSubcollection(uid, "logs", LifeLog::class.java)

    suspend fun addLifeLog(
        uid: String,
        kind: String,
        domain: String,
        title: String,
        detail: String,
        scoreDelta: Long = 10L,
        locationLabel: String = "",
        latitude: Double = 0.0,
        longitude: Double = 0.0
    ): Result<Unit> {
        val cleanTitle = title.trim().take(160)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("العنوان مطلوب"))
        val path = "users/$uid/logs"
        return try {
            check(requireUserId() == uid)
            val docRef = userDoc(uid).collection("logs").document()
            val payload = mapOf(
                "userId" to uid,
                "kind" to kind,
                "domain" to domain,
                "title" to cleanTitle,
                "detail" to detail.trim().take(2500),
                "scoreDelta" to scoreDelta.coerceIn(0L, 100L),
                "locationLabel" to locationLabel.trim().take(160),
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun <T> observeSubcollection(
        uid: String,
        collectionName: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val path = "users/$uid/$collectionName"
        emitAll(
            userDoc(uid).collection(collectionName)
                .snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private suspend fun deleteSubdoc(uid: String, collectionName: String, docId: String): Result<Unit> {
        val path = "users/$uid/$collectionName/$docId"
        return try {
            check(requireUserId() == uid)
            require(docId.isNotBlank())
            userDoc(uid).collection(collectionName).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
