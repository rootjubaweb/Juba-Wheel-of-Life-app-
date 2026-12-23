package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LifeDomain(
    val code: String,
    val titleAr: String,
    val shortAr: String,
    val pillarsSummary: String
) {
    SPIRITUAL("SPIRITUAL", "الروحي والديني", "الروحي", "الصلوات الخمس، الورد القرآني، الأذكار، إذاعة القرآن، والأدعية"),
    HEALTH("HEALTH", "الصحي والجسدي", "الصحي", "جدول الجيم والكارديو، تسجيل الحضور، التغذية، النوم والوقاية"),
    FINANCE("FINANCE", "المالي (هندسة الثروة)", "المالي", "الأعمدة الستة للثقافة المالية، المحرك السداسي، وعقلية المستثمر"),
    CAREER("CAREER", "المهني والتعليمي", "المهني", "مسارات كورسيرا، القراءة والمكتبة، تقنية فاينمان، وتسويق الذات"),
    SELF("SELF", "تطوير الذات والنفسي", "النفسي", "الذكاء العاطفي، كسر العادات السلبية (واعي)، وبناء الانضباط"),
    FAMILY("FAMILY", "الأسري والعائلي", "الأسري", "القدوة، القيادة الأسرية، الحدود الصحية، والوقت النوعي"),
    SOCIAL("SOCIAL", "الاجتماعي والتطوع", "الاجتماعي", "الذكاء الاجتماعي، التعاون، الصدقة، والعمل العام"),
    LEISURE("LEISURE", "الترفيهي والحسي", "الترفيهي", "الاستشفاء، الانفصال عن الشاشات، السفر، وسجل الأماكن والذكريات");

    companion object {
        fun fromCode(raw: String): LifeDomain =
            entries.firstOrNull { it.code == raw } ?: SELF
    }
}

enum class TaskQuadrant(val code: String, val labelAr: String, val hintAr: String) {
    INBOX("INBOX", "صندوق وارد GTD", "التقاط سريع وقاعدة الدقيقتين"),
    Q1_DO("Q1_DO", "عاجل ومهم (افعل)", "أولوية فورية عالية القيمة"),
    Q2_PLAN("Q2_PLAN", "مهم غير عاجل (خطّط)", "منطقة النمو والتركيز الاستراتيجي"),
    Q3_DELEGATE("Q3_DELEGATE", "عاجل غير مهم (فوّض)", "قلّل التعقيد أو أتمت"),
    Q4_DROP("Q4_DROP", "غير عاجل وغير مهم (احذف)", "فلتر «لا» لحماية السعة");

    companion object {
        fun fromCode(raw: String): TaskQuadrant =
            entries.firstOrNull { it.code == raw } ?: INBOX
    }
}

enum class WalletKind(val code: String, val labelAr: String, val defaultPillar: String) {
    INCOME("INCOME", "دخل", "الدخل"),
    EXPENSE("EXPENSE", "إنفاق", "الإنفاق والادخار"),
    SAVING("SAVING", "ادخار", "الإنفاق والادخار"),
    INVESTMENT("INVESTMENT", "استثمار", "الاستثمار"),
    DEBT("DEBT", "سداد دين", "الديون"),
    EMERGENCY("EMERGENCY", "طوارئ", "المخاطر والطوارئ");

    companion object {
        fun fromCode(raw: String): WalletKind =
            entries.firstOrNull { it.code == raw } ?: EXPENSE
    }
}

enum class HabitStage(val code: String, val labelAr: String, val targetDays: Int) {
    SEED_7("SEED_7", "تأسيس (7 أيام)", 7),
    HABIT_21("HABIT_21", "ترسيخ (21 يوماً)", 21),
    IDENTITY_90("IDENTITY_90", "هوية راسخة (90 يوماً)", 90);

    companion object {
        fun fromStreak(days: Int): HabitStage = when {
            days >= 90 -> IDENTITY_90
            days >= 21 -> HABIT_21
            else -> SEED_7
        }

        fun fromCode(raw: String): HabitStage =
            entries.firstOrNull { it.code == raw } ?: SEED_7
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "مستخدم جوبا",
    val focusDomains: List<String> = listOf("SPIRITUAL", "HEALTH", "FINANCE", "CAREER"),
    val weeklyCapacityHours: Long = 40L,
    val bufferMinutes: Long = 45L,
    val dailyJoy: String = "مشي 20 دقيقة بدون شاشة + قهوة هادئة",
    val permaP: Long = 7L,
    val permaE: Long = 7L,
    val permaR: Long = 7L,
    val permaM: Long = 8L,
    val permaA: Long = 7L,
    val hawkinsLevel: Long = 250L,
    val johariOpen: String = "الالتزام بالتعلم المستمر والتحليل المنظم",
    val johariBlind: String = "الميل لتكديس المهام عند الحماس الزائد",
    val johariHidden: String = "تأجيل القرارات المالية الكبيرة خوفاً من الخطأ",
    val johariUnknown: String = "قدرات القيادة الإبداعية تحت الضغط الهادئ",
    val adhkarCount: Long = 0L,
    val quranPage: Long = 1L,
    val energyPhysical: Long = 75L,
    val energyEmotional: Long = 72L,
    val energyMental: Long = 78L,
    val energySpiritual: Long = 80L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JubaTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val microStep: String = "",
    val domain: String = "CAREER",
    val quadrant: String = "INBOX",
    val coreToday: Boolean = false,
    val completed: Boolean = false,
    val highImpact8020: Boolean = false,
    val estimatedMinutes: Long = 25L,
    val subSteps: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val kind: String = "EXPENSE",
    val pillar: String = "الإنفاق والادخار",
    val placeName: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HabitItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val domain: String = "SELF",
    val kind: String = "BUILD",
    val streakDays: Long = 0L,
    val stage: String = "SEED_7",
    val cue: String = "",
    val microAction: String = "",
    val completedToday: Boolean = false,
    val comBDiagnosis: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CompassStrategy(
    @DocumentId val id: String = "",
    val userId: String = "",
    val quarterLabel: String = "Q1 — 90 يوماً",
    val coreValues: List<String> = listOf("الإحسان", "الاستقلالية", "التعلم العميق", "الأثر"),
    val ikigaiSummary: String = "",
    val swotText: String = "",
    val pestleText: String = "",
    val okrsText: String = "",
    val bscText: String = "",
    val woopPlanB: String = "",
    val bomList: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LifeLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kind: String = "STUDY",
    val domain: String = "CAREER",
    val title: String = "",
    val detail: String = "",
    val scoreDelta: Long = 10L,
    val locationLabel: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DomainWheelScore(
    val domain: LifeDomain,
    val score: Float, // 0..10 computed automatically from actual data
    val maturityStageAr: String, // تأسيس -> وسيط -> مبادرة
    val isFocusSeason: Boolean,
    val activitiesCount: Int
)

data class IntegrationPlacement(
    val titleAr: String,
    val capabilityEn: String,
    val whereInJubaAr: String,
    val layerAr: String,
    val activeStatus: String
)

object JubaIntegrationCatalog {
    val placements: List<IntegrationPlacement> = listOf(
        IntegrationPlacement(
            titleAr = "Firebase Auth + Firestore",
            capabilityEn = "Google Sign-In & Cloud Sync",
            whereInJubaAr = "أساس التطبيق بالكامل: مزامنة العجلة التلقائية، المحفظة، المهام، العادات، والبوصلة",
            layerAr = "البنية الأساسية (المرحلة 1)",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "استجابات فائقة السرعة (Flash-Lite)",
            capabilityEn = "Low-Latency AI",
            whereInJubaAr = "شاشة اليوم والأولويات: الإدخال الذكي للمحفظة، زر «قسّم المهمة»، وفحص COM-B الفوري",
            layerAr = "الطبقات 5 و 7",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "التفكير العميق (High Thinking)",
            capabilityEn = "Deep Strategic Reasoning",
            whereInJubaAr = "شاشة البوصلة (كل 90 يوماً): ربط PESTLE + SWOT + Ikigai لبناء OKRs وBSC وWOOP",
            layerAr = "الطبقة 2 (البوصلة)",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "المحادثة التفاعلية بأدوار متخصصة",
            capabilityEn = "Multi-turn Gemini Chatbot",
            whereInJubaAr = "شريك مذاكرة فاينمان، مرشد الطوارئ ACT/ABCDE، مستشار الثروة، ومحلل OODA",
            layerAr = "الطبقات 1 و 4 و 5",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "بيانات بحث Google المباشرة",
            capabilityEn = "Google Search Grounding",
            whereInJubaAr = "رادار الواقع الخارجي PESTLE في البوصلة + ترشيح الكتب ومسارات كورسيرا الحديثة",
            layerAr = "الطبقات 1 و 2 و 4",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "خرائط Google والوعي المكاني",
            capabilityEn = "GPS + Maps Grounding & Places",
            whereInJubaAr = "تسجيل حضور الجيم التلقائي، سجل أماكن المصروفات والذكريات، واكتشاف أماكن قريبة",
            layerAr = "الطبقة 3 (الصحي والمالي والترفيهي)",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "تحليل الصور بالرؤية الذكية",
            capabilityEn = "Multimodal Image Analysis",
            whereInJubaAr = "مسح فواتير المحفظة الذكية + تحويل صور صفحات الكتب لبطاقات فاينمان واسترجاع نشط",
            layerAr = "الطبقات 3 و 4",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "تحليل محتوى الفيديو",
            capabilityEn = "Multimodal Video Analysis",
            whereInJubaAr = "استخلاص خلاصة محاضرات كورسيرا أو تحليل أداء تمارين الجيم من مقاطع الفيديو",
            layerAr = "الطبقات 3 و 4",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "تفريغ الصوت والمحادثة الصوتية",
            capabilityEn = "Audio Transcription & Voice Companion",
            whereInJubaAr = "تفريغ الذهن الصوتي (GTD)، طقس الإغلاق المسائي، ومحادثة صوتية فورية مع مرشد جوبا",
            layerAr = "الطبقات 1 و 5 و 6",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "تحويل النص لصوت هادئ (TTS)",
            capabilityEn = "Gemini / Guided Voice Narration",
            whereInJubaAr = "شاشة الطوارئ SOS (تمرين الإنصات والتنفس والدعاء لدقيقتين) + قراءة ملخصات فاينمان",
            layerAr = "الطبقات 1 و 7 (SOS)",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "توليد صور عالية الجودة (1K/2K/4K + الأبعاد)",
            capabilityEn = "Nano Banana Image Studio",
            whereInJubaAr = "لوحة الرؤية البصرية (Vision Board) في البوصلة + أغلفة الكتب بنمط Blue-Cyan Duotone",
            layerAr = "الطبقة 2 (وثيقة الهدف)",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "مشاهد صوتية للتركيز وتحريك الرؤية",
            capabilityEn = "Focus Soundscapes & Motion Storyboard",
            whereInJubaAr = "مؤقت التدفق (25/90 د) بأصوات تركيز مولّدة + تحويل صورة الهدف لقصة بصرية 16:9 أو 9:16",
            layerAr = "الطبقة 6 (التدفق والاستشفاء)",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "واجهات AlAdhan و Quran + إذاعة القاهرة",
            capabilityEn = "Live Prayer Times & Quran Radio",
            whereInJubaAr = "شاشة اليوم: شريط مواقيت الصلاة حسب إحداثياتك، التاريخ الهجري، الورد، وإذاعة القرآن",
            layerAr = "الطبقة 3 (المجال الروحي)",
            activeStatus = "مفعّل"
        ),
        IntegrationPlacement(
            titleAr = "واجهة Google Books API + الاسترجاع النشط",
            capabilityEn = "Free Library & Spaced Repetition",
            whereInJubaAr = "شاشة العجلة (المكتبة): بحث مباشر عن الكتب وأغلفتها وعدد صفحاتها وتوليد بطاقات فاينمان",
            layerAr = "الطبقة 4 (التعلم العميق)",
            activeStatus = "مفعّل"
        )
    )
}
