package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "JubaAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val HIGH_THINKING_TIMEOUT_MS = 55_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L
private const val MAX_INLINE_BYTES = 18 * 1024 * 1024 // Keep safely under 20MB limit

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

enum class JubaCoachRole(val titleAr: String, val subtitleAr: String, val systemPrompt: String) {
    FEYNMAN(
        "شريك مذاكرة فاينمان",
        "تبسيط المفاهيم والاسترجاع النشط",
        "أنت شريك مذاكرة بمنهجية فاينمان داخل نظام JUBA OS 2.1. استمع لشرح المستخدم، اكشف الفجوات الفهمية بلطف ودقة هندسية، واطرح عليه سؤال استرجاع نشط واحد في كل رد. أجب بالعربية الفصحى السلسة بإيجاز وهدوء."
    ),
    SOS_ACT(
        "مرشد الطوارئ ACT / ABCDE",
        "تفنيد الأفكار والتهدئة بدون عقاب",
        "أنت مرشد نفسي هادئ داخل بروتوكول الطوارئ SOS في JUBA OS 2.1. تستخدم نموذج ABCDE المعرفي والعلاج بالقبول والالتزام ACT وسلم هاوكنز. نبرتك هادئة، غير عقابية، وتقدم خطوة عملية واحدة بسيطة الآن. أجب بالعربية."
    ),
    WEALTH(
        "مستشار الثروة والأعمدة الستة",
        "الدخل، الادخار، الاستثمار، الطوارئ",
        "أنت مهندس ثروة شخصي داخل JUBA OS 2.1 تعتمد على الأعمدة الستة للثقافة المالية (الدخل، الإنفاق والادخار، الديون، الاستثمار، المخاطر والطوارئ، صنع القرار). قدم توصيات رقمية واقعية وهادئة بالعربية."
    ),
    OODA(
        "محلل القرارات OODA",
        "المبادئ الأولى والتفكير من الدرجة الثانية",
        "أنت محلل قرارات استراتيجي داخل JUBA OS 2.1 تطبق حلقة OODA والمبادئ الأولى والتفكير العكسي والتفكير من الدرجة الثانية وقاعدة 80/20. ساعد المستخدم على اتخاذ قرار واضح بدون تشتت. أجب بالعربية."
    )
}

enum class VisionAspectRatio(val label: String, val promptHint: String) {
    RATIO_1_1("1:1", "square 1:1 composition"),
    RATIO_2_3("2:3", "vertical 2:3 poster composition"),
    RATIO_3_2("3:2", "classic 3:2 landscape composition"),
    RATIO_3_4("3:4", "portrait 3:4 card composition"),
    RATIO_4_3("4:3", "balanced 4:3 frame composition"),
    RATIO_9_16("9:16", "tall mobile 9:16 wallpaper composition"),
    RATIO_16_9("16:9", "cinematic widescreen 16:9 composition"),
    RATIO_21_9("21:9", "ultra-wide panoramic 21:9 composition")
}

enum class VisionImageSize(val label: String) {
    SIZE_1K("1K"),
    SIZE_2K("2K"),
    SIZE_4K("4K")
}

data class ParsedWalletAi(
    val title: String,
    val amount: Double,
    val kind: String,
    val pillar: String,
    val placeName: String
)

data class SplitTaskAi(
    val microStep: String,
    val subSteps: List<String>
)

data class ComBDiagnosisAi(
    val diagnosis: String,
    val tinyMicroAction: String
)

data class CompassSynthesisAi(
    val okrsText: String,
    val bscText: String,
    val woopPlanB: String,
    val bomList: String
)

data class AudioBrainDumpAi(
    val transcript: String,
    val extractedTasks: List<String>,
    val reflectionSummary: String
)

class JubaAiRepository {

    private fun createGeneralModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String? = null,
        tools: List<Tool>? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemPrompt?.let { content { text(it) } },
        tools = tools
    )

    // Primary general/multimodal model + Flash-Lite failover
    private val primaryGeneralModel by lazy {
        createGeneralModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackFastModel by lazy {
        createGeneralModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    // High-thinking deep strategic reasoning model (no maxOutputTokens cap)
    private val highThinkingModel by lazy {
        createGeneralModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.HIGH,
            systemPrompt = "أنت المهندس الاستراتيجي لنظام JUBA OS 2.1. تفكر بعمق وفق المبادئ الأولى وتكتب توصيات عملية دقيقة وهادئة بالعربية."
        )
    }

    // Google Search Grounded model for PESTLE Radar & Learning discovery
    private val primarySearchModel by lazy {
        createGeneralModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            tools = listOf(Tool.googleSearch())
        )
    }

    private val fallbackSearchModel by lazy {
        createGeneralModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            tools = listOf(Tool.googleSearch())
        )
    }

    // Structured JSON Schemas
    private val walletSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Short Arabic title of transaction"),
            "amount" to Schema.double("Positive numeric amount"),
            "kind" to Schema.enumeration(listOf("INCOME", "EXPENSE", "SAVING", "INVESTMENT", "DEBT", "EMERGENCY")),
            "pillar" to Schema.string("One of the 6 financial pillars in Arabic"),
            "placeName" to Schema.string("Optional place or merchant name")
        ),
        optionalProperties = listOf("placeName")
    )

    private val splitTaskSchema = Schema.obj(
        properties = mapOf(
            "microStep" to Schema.string("One tiny 2-minute starting micro-step in Arabic"),
            "subSteps" to Schema.array(Schema.string(), "3 to 5 clear sequential micro-steps in Arabic")
        )
    )

    private val comBSchema = Schema.obj(
        properties = mapOf(
            "diagnosis" to Schema.string("Non-punitive COM-B diagnosis (Capability, Opportunity, Motivation) in Arabic"),
            "tinyMicroAction" to Schema.string("One gentler Kaizen / Fogg B=MAP micro-action in Arabic")
        )
    )

    private val brainDumpSchema = Schema.obj(
        properties = mapOf(
            "transcript" to Schema.string("Accurate Arabic or English transcription of the audio"),
            "extractedTasks" to Schema.array(Schema.string(), "0 to 5 concrete GTD inbox tasks extracted"),
            "reflectionSummary" to Schema.string("Brief calm summary of emotional/mental state")
        )
    )

    private fun structuredFastModel(schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )

    private fun structuredPrimaryModel(schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )

    private val walletFastModel by lazy { structuredFastModel(walletSchema) }
    private val splitTaskFastModel by lazy { structuredFastModel(splitTaskSchema) }
    private val comBFastModel by lazy { structuredFastModel(comBSchema) }
    private val brainDumpPrimaryModel by lazy { structuredPrimaryModel(brainDumpSchema) }
    private val brainDumpFallbackModel by lazy { structuredFastModel(brainDumpSchema) }
    private val receiptPrimaryModel by lazy { structuredPrimaryModel(walletSchema) }
    private val receiptFallbackModel by lazy { structuredFastModel(walletSchema) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryGeneralModel,
        fallback: GenerativeModel = fallbackFastModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun collectJsonStream(model: GenerativeModel, prompt: Content): String {
        val sb = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) sb.append(delta)
        }
        return sb.toString()
    }

    // 1. Low-Latency Smart Wallet NLP Entry (Flash-Lite)
    suspend fun parseSmartWalletText(naturalInput: String): ParsedWalletAi {
        val prompt = content {
            text(
                """
                حلل هذه العملية المالية باللغة العربية إلى JSON منظم لنظام JUBA OS 2.1:
                "$naturalInput"
                الأعمدة الستة للثقافة المالية: (الدخل، الإنفاق والادخار، الديون، الاستثمار، المخاطر والطوارئ، صنع القرار).
                إذا لم يُذكر رقم واضح ضع 10.0.
                """.trimIndent()
            )
        }
        val raw = withTimeout(PRIMARY_TIMEOUT_MS) { collectJsonStream(walletFastModel, prompt) }
        val json = JSONObject(raw)
        return ParsedWalletAi(
            title = json.optString("title", naturalInput.take(40)),
            amount = json.optDouble("amount", 10.0).coerceAtLeast(1.0),
            kind = json.optString("kind", "EXPENSE"),
            pillar = json.optString("pillar", "الإنفاق والادخار"),
            placeName = json.optString("placeName", "")
        )
    }

    // 2. Low-Latency "قسّم المهمة" Task Splitter (Flash-Lite)
    suspend fun splitTaskMicroSteps(taskTitle: String): SplitTaskAi {
        val prompt = content {
            text(
                """
                المستخدم لديه مهمة تبدو كبيرة: "$taskTitle".
                قسّمها وفق منهجية JUBA OS 2.1 (خطوة بداية مصغّرة لمدة دقيقتين لكسر التسويف + 4 خطوات فرعية واضحة متدرجة) باللغة العربية.
                """.trimIndent()
            )
        }
        val raw = withTimeout(PRIMARY_TIMEOUT_MS) { collectJsonStream(splitTaskFastModel, prompt) }
        val json = JSONObject(raw)
        val arr = json.optJSONArray("subSteps")
        val steps = if (arr != null) (0 until arr.length()).map { arr.getString(it) } else emptyList()
        return SplitTaskAi(
            microStep = json.optString("microStep", "افتح الملف واكتب أول سطر لمدة دقيقتين فقط"),
            subSteps = steps
        )
    }

    // 3. Low-Latency Non-Punitive COM-B Habit Diagnostic (Flash-Lite)
    suspend fun diagnoseHabitComB(habitTitle: String, userChallenge: String): ComBDiagnosisAi {
        val prompt = content {
            text(
                """
                المستخدم يبني عادة: "$habitTitle" وواجه صعوبة: "$userChallenge".
                شخّص العائق بنموذج COM-B (القدرة Capability / الفرصة Opportunity / الدافع Motivation) بنبرة هادئة غير عقابية تماماً، واقترح خطوة كايزن مصغّرة (Fogg B=MAP) باللغة العربية.
                """.trimIndent()
            )
        }
        val raw = withTimeout(PRIMARY_TIMEOUT_MS) { collectJsonStream(comBFastModel, prompt) }
        val json = JSONObject(raw)
        return ComBDiagnosisAi(
            diagnosis = json.optString("diagnosis", ""),
            tinyMicroAction = json.optString("tinyMicroAction", "")
        )
    }

    // 4. High-Thinking Deep Strategic Reasoning (Compass 90-day Synthesis)
    suspend fun synthesizeCompassStrategy(
        coreValues: List<String>,
        ikigai: String,
        swot: String,
        pestle: String,
        onStreamChunk: (String) -> Unit
    ): String {
        val prompt = """
            بصفتك المهندس الاستراتيجي لنظام JUBA OS 2.1 (الطبقة 2: البوصلة):
            القيم العليا: ${coreValues.joinToString("، ")}
            إيكيجاي: $ikigai
            التحليل الرباعي SWOT: $swot
            رادار الواقع الخارجي PESTLE: $pestle

            قم بتوليف خطة 90 يوماً عملية وواضحة بالعربية تتضمن:
            1) هدفين رئيسيين بصيغة OKRs (SMART/SMARTER)
            2) عدسات بطاقة الأداء المتوازن الأربع (BSC: المال، التعلم والنمو، العمليات اليومية، العلاقات)
            3) نموذج WOOP للعقبات الداخلية + السيناريو البديل (Plan B) للطوارئ الخارجية
            4) قائمة المتطلبات المسبقة (BOM) قبل البدء.
        """.trimIndent()

        return runWithFallback(
            primary = highThinkingModel,
            fallback = fallbackFastModel,
            primaryTimeoutMs = HIGH_THINKING_TIMEOUT_MS
        ) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    // 5. Google Search Grounded PESTLE External Reality Radar & Learning Discovery
    suspend fun runSearchGroundedQuery(
        query: String,
        onStreamChunk: (String) -> Unit
    ): String {
        return runWithFallback(
            primary = primarySearchModel,
            fallback = fallbackSearchModel
        ) { model ->
            val sb = StringBuilder()
            model.generateContentStream(query).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    // 6. Spatial & Maps-Aware Recommendations (using live coordinates + Search grounding)
    suspend fun suggestSpatialPlaces(
        latitude: Double,
        longitude: Double,
        locationName: String,
        categoryQuery: String,
        onStreamChunk: (String) -> Unit
    ): String {
        val prompt = """
            المستخدم في موقع ($locationName — إحداثيات: $latitude, $longitude) ويستخدم وحدة الوعي المكاني في JUBA OS 2.1.
            يريد ترشيحاً واقعياً ودقيقاً لـ: "$categoryQuery" بالقرب من موقعه (مثل جيم، مكان هادئ للمذاكرة، أو مساحة استشفاء ومشي).
            اذكر 3 إلى 4 خيارات مناسبة مع سبب اختيارها ونصيحة لبناء عادة مكانية مرتبطة بالمكان. أجب بالعربية بإيجاز.
        """.trimIndent()
        return runSearchGroundedQuery(prompt, onStreamChunk)
    }

    // 7. Multi-turn Chatbot with Specialist JUBA Roles (Streaming)
    suspend fun sendCoachChatTurn(
        role: JubaCoachRole,
        historyPairs: List<Pair<String, String>>,
        userMessage: String,
        onStreamChunk: (String) -> Unit
    ): String {
        val historyContent = historyPairs.flatMap { (userMsg, modelMsg) ->
            listOf(
                content("user") { text(userMsg) },
                content("model") { text(modelMsg) }
            )
        }
        val primaryRoleModel = createGeneralModel("gemini-4-hydrogen", ThinkingLevel.LOW, role.systemPrompt)
        val fallbackRoleModel = createGeneralModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, role.systemPrompt)

        return runWithFallback(primary = primaryRoleModel, fallback = fallbackRoleModel) { model ->
            val chat = model.startChat(history = historyContent)
            val sb = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    // 8. Multimodal Image Analysis — Receipt Scanner (Structured JSON)
    suspend fun scanReceiptBitmap(bitmap: Bitmap): ParsedWalletAi {
        val prompt = content {
            image(bitmap)
            text(
                """
                اقرأ هذه الفاتورة أو الإيصال بدقة واستخرج بياناتها كعملية للمحفظة الذكية في JUBA OS 2.1 بصيغة JSON:
                العنوان المختصر بالعربية، المبلغ الإجمالي الرقمي، النوع (EXPENSE غالباً)، العمود المالي المناسب، واسم المكان/المتجر إن ظهر.
                """.trimIndent()
            )
        }
        val raw = runWithFallback(primary = receiptPrimaryModel, fallback = receiptFallbackModel) { model ->
            collectJsonStream(model, prompt)
        }
        val json = JSONObject(raw)
        return ParsedWalletAi(
            title = json.optString("title", "فاتورة ممسوحة"),
            amount = json.optDouble("amount", 10.0).coerceAtLeast(1.0),
            kind = json.optString("kind", "EXPENSE"),
            pillar = json.optString("pillar", "الإنفاق والادخار"),
            placeName = json.optString("placeName", "")
        )
    }

    // 9. Multimodal Image Analysis — Book Page / Notes Feynman Flashcards
    suspend fun analyzeStudyImage(
        bitmap: Bitmap,
        userQuestion: String,
        onStreamChunk: (String) -> Unit
    ): String {
        val prompt = content {
            image(bitmap)
            text(
                """
                حلّل هذه الصورة (صفحة كتاب / ملاحظات دراسية / مستند) داخل محرك التعلم العميق في JUBA OS 2.1:
                طلب المستخدم: $userQuestion
                قدّم:
                1) تبسيط بأسلوب فاينمان في 3 نقاط واضحة
                2) 3 أسئلة استرجاع نشط (Active Recall) للتثبيت
                3) خطوة تطبيق عملي واحدة اليوم.
                أجب بالعربية بوضوح.
                """.trimIndent()
            )
        }
        return runWithFallback { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    // 10. Multimodal Video Content Analysis (Learning / Gym Form)
    suspend fun analyzeVideoBytes(
        videoBytes: ByteArray,
        mimeType: String,
        focusPrompt: String,
        onStreamChunk: (String) -> Unit
    ): String {
        require(videoBytes.size <= MAX_INLINE_BYTES) {
            "حجم الفيديو يتجاوز 18 ميجابايت — يُرجى اختيار مقطع أقصر للتحليل المباشر."
        }
        val prompt = content {
            inlineData(videoBytes, mimeType)
            text(
                """
                حلّل هذا المقطع المرئي ضمن JUBA OS 2.1 بناءً على طلب المستخدم: "$focusPrompt".
                استخرج أهم النقاط التنفيذية، الملاحظات الفنية أو التعليمية، وخطوة تطبيق عملية واحدة. أجب بالعربية.
                """.trimIndent()
            )
        }
        return runWithFallback { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    // 11. Audio Transcription & GTD Brain Dump Extraction
    suspend fun transcribeAndExtractBrainDump(
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4"
    ): AudioBrainDumpAi {
        require(audioBytes.size <= MAX_INLINE_BYTES) { "التسجيل الصوتي طويل جداً." }
        val prompt = content {
            inlineData(audioBytes, mimeType)
            text(
                """
                فرّغ هذا التسجيل الصوتي بدقة عالية (العربية أو الإنجليزية كما نطقها المستخدم)، ثم استخرج منه أي مهام عملية لصندوق وارد GTD وملخصاً هادئاً لحالة المستخدم الذهنية في JSON.
                """.trimIndent()
            )
        }
        val raw = runWithFallback(primary = brainDumpPrimaryModel, fallback = brainDumpFallbackModel) { model ->
            collectJsonStream(model, prompt)
        }
        val json = JSONObject(raw)
        val arr = json.optJSONArray("extractedTasks")
        val tasks = if (arr != null) (0 until arr.length()).map { arr.getString(it) } else emptyList()
        return AudioBrainDumpAi(
            transcript = json.optString("transcript", ""),
            extractedTasks = tasks,
            reflectionSummary = json.optString("reflectionSummary", "")
        )
    }

    // 12. Voice Companion Turn (Audio In -> Text Reply Out -> Spoken via TTS)
    suspend fun respondToVoiceAudio(
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        role: JubaCoachRole
    ): String {
        require(audioBytes.size <= MAX_INLINE_BYTES) { "التسجيل طويل جداً." }
        val primaryRoleModel = createGeneralModel("gemini-4-hydrogen", ThinkingLevel.LOW, role.systemPrompt)
        val fallbackRoleModel = createGeneralModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, role.systemPrompt)
        val prompt = content {
            inlineData(audioBytes, mimeType)
            text("استمع للمستخدم وأجب عليه برد صوتي مختصر وهادئ وعملي جداً (3 إلى 5 جمل عربية واضحة بدون رموز معقدة لتُقرأ صوتياً بسلاسة).")
        }
        return runWithFallback(primary = primaryRoleModel, fallback = fallbackRoleModel) { model ->
            val resp = model.generateContent(prompt)
            resp.text.orEmpty()
        }
    }

    // 13. High-Quality Image Generation (Vision Board / Goal Poster) with Aspect Ratio & Resolution
    suspend fun generateVisionImage(
        userPrompt: String,
        aspectRatio: VisionAspectRatio,
        imageSize: VisionImageSize,
        duotoneJubaStyle: Boolean
    ): Bitmap {
        val styleSuffix = if (duotoneJubaStyle) {
            " Style: JUBA Living Brand System Blue-Cyan Duotone aesthetic, deep midnight navy #0A192F shadows, electric cyan #00E8FF and mint #64FFDA luminous highlights, minimalist architectural clarity, ultra-crisp, no text."
        } else {
            " High-definition photorealistic inspirational artwork, clean composition, no text."
        }
        val fullPrompt = "$userPrompt. Framing: ${aspectRatio.promptHint}, target detail level ${imageSize.label}.$styleSuffix"

        val imageModel = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
        return withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = imageModel.generateContent(fullPrompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("لم يُرجع النموذج صورة — حاول بصياغة وصف آخر.")
        }
    }

    // 14. Motion Storyboard & Focus Soundscape Blueprint (Animate Image or Goal into 16:9 / 9:16 Scenes)
    suspend fun generateMotionStoryboard(
        goalPrompt: String,
        aspectRatio: String,
        sourceBitmap: Bitmap?,
        onStreamChunk: (String) -> Unit
    ): String {
        val prompt = content {
            if (sourceBitmap != null) image(sourceBitmap)
            text(
                """
                أنشئ مخطط فيديو تحفيزي/تصوري (Motion Storyboard) بنسبة أبعاد $aspectRatio لهدف المستخدم داخل JUBA OS 2.1:
                "$goalPrompt"
                قسّمه إلى 4 مشاهد بصرية متسلسلة (كل مشهد 4 ثوانٍ) مع وصف حركة الكاميرا، الإضاءة الداكنة الهادئة (Blue-Cyan)، والموسيقى التصويرية المقترحة للتركيز العميق. أجب بالعربية.
                """.trimIndent()
            )
        }
        return runWithFallback { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    // 15. Deep Wheel of Life & Johari Blind-Spot Analysis
    suspend fun analyzeWheelAndWellbeing(
        wheelSummary: String,
        permaAvg: Double,
        hawkins: Long,
        johariBlind: String,
        onStreamChunk: (String) -> Unit
    ): String {
        val prompt = """
            حلّل بيانات عجلة الحياة الفعلية (Data-Driven Wheel) في JUBA OS 2.1:
            درجات المجالات الثمانية: $wheelSummary
            متوسط مقياس PERMA للرفاه: ${String.format("%.1f", permaAvg)}/10
            سلم وعي هاوكنز: $hawkins
            المنطقة العمياء (جوهاري): $johariBlind

            قدّم تشخيصاً عميقاً وهادئاً غير عقابي يشمل:
            1) أين يوجد أكبر اختناق أو تسرّب للطاقة؟
            2) أي 3 مجالات يُنصح بتفعيلها في «موسم التركيز» القادم؟
            3) خطوة صيانة وقائية (TPM) واحدة ترفع كفاءة الإنتاجية (المخرجات ÷ المدخلات) هذا الأسبوع.
        """.trimIndent()
        return runWithFallback(
            primary = highThinkingModel,
            fallback = fallbackFastModel,
            primaryTimeoutMs = HIGH_THINKING_TIMEOUT_MS
        ) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    // 16. Layer 5 Decision Engine (First Principles + Inversion + Second-Order + OODA)
    suspend fun analyzeComplexDecision(
        decisionTopic: String,
        onStreamChunk: (String) -> Unit
    ): String {
        val prompt = """
            المستخدم يواجه قراراً مهماً داخل محرك القرار في JUBA OS 2.1 (الطبقة 5):
            "$decisionTopic"

            حلّل القرار بعمق وهدوء وفق 4 عدسات:
            1) المبادئ الأولى (First Principles): ما الحقائق الجوهرية بعيداً عن الافتراضات؟
            2) التفكير العكسي (Inversion): ما الذي يجب تجنبه حتماً كي لا يفشل القرار؟
            3) التفكير من الدرجة الثانية (Second-Order): ما تبعات القرار بعد 6 أشهر و3 سنوات؟
            4) حلقة OODA: ما الخطوة التجريبية الصغيرة (منخفضة المخاطرة) التي يمكن تنفيذها خلال 48 ساعة؟
            أجب بالعربية بتنظيم هندسي واضح وموجز.
        """.trimIndent()
        return runWithFallback(
            primary = highThinkingModel,
            fallback = fallbackFastModel,
            primaryTimeoutMs = HIGH_THINKING_TIMEOUT_MS
        ) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    // 17. Layer 4 Active Recall & Spaced Repetition Flashcards from Book/Topic
    suspend fun generateActiveRecallDeck(
        bookTitle: String,
        author: String,
        onStreamChunk: (String) -> Unit
    ): String {
        val prompt = """
            بناءً على كتاب/موضوع: «$bookTitle» ($author) ضمن بروتوكول التثبيت العلمي في JUBA OS 2.1 (فاينمان + الاسترجاع النشط + التكرار المتباعد):
            أنشئ بالعربية:
            1) الفكرة الجوهرية في جملتين (أسلوب فاينمان)
            2) 4 بطاقات استرجاع نشط (سؤال ← إجابة مركزة)
            3) جدول مراجعة متباعد (اليوم 1 ← اليوم 3 ← اليوم 7 ← اليوم 21) + تمرين تطبيقي (هرم التعلم 75% ممارسة).
        """.trimIndent()
        return runWithFallback(primary = fallbackFastModel, fallback = primaryGeneralModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }
}
