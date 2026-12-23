package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlin.math.roundToLong
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.AudioAndMediaController
import com.example.core.FocusSoundscapeMode
import com.example.core.LocationHelper
import com.example.data.model.LifeDomain
import com.example.data.remote.PrayerTimesData
import com.example.ui.components.AiResultPanel
import com.example.ui.components.JubaCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.CyanMint
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JubaMonoStyle
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.RedCritical
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPure
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.FocusTimerMode
import com.example.ui.viewmodel.FocusTimerState
import com.example.ui.viewmodel.JubaDashboardData
import com.example.ui.viewmodel.JubaOsViewModel
import kotlinx.coroutines.launch

@Composable
fun TodayScreen(
    data: JubaDashboardData,
    prayerData: PrayerTimesData,
    timerState: FocusTimerState,
    aiState: AiTaskState,
    audioController: AudioAndMediaController,
    viewModel: JubaOsViewModel,
    onJumpToSos: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var radioPlaying by remember { mutableStateOf(false) }
    var radioStatusMsg by remember { mutableStateOf<String?>(null) }
    var quickTab by remember { mutableIntStateOf(0) } // 0: Wallet, 1: Voice, 2: Spatial/Gym, 3: Closing
    var walletText by remember { mutableStateOf("") }
    var coreTaskInput by remember { mutableStateOf("") }
    var closingNote by remember { mutableStateOf("") }
    var isRecordingAudio by remember { mutableStateOf(false) }
    var bufferMinutesSlider by remember(data.profile.bufferMinutes) {
        mutableFloatStateOf(data.profile.bufferMinutes.coerceIn(0L, 180L).toFloat())
    }
    var dailyJoyInput by remember(data.profile.dailyJoy) { mutableStateOf(data.profile.dailyJoy) }
    var tpmSleep by remember { mutableStateOf(false) }
    var tpmHydration by remember { mutableStateOf(false) }
    var tpmDigitalDetox by remember { mutableStateOf(false) }

    // Android Photo Picker (Zero-permission Play-compliant receipt scanner)
    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it)
                }
                if (bmp != null) {
                    viewModel.scanReceiptImage(bmp)
                }
            }
        }
    }

    // Runtime Audio Permission for Voice Brain Dump
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isRecordingAudio = audioController.startRecording()
        }
    }

    // Runtime Location Permission for AlAdhan + Gym/Spatial Awareness
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            scope.launch {
                val fix = LocationHelper.fetchCurrentLocation(context)
                viewModel.refreshPrayerTimes(fix)
                viewModel.addLifeLog(
                    kind = "GYM",
                    domain = LifeDomain.HEALTH.code,
                    title = "تسجيل حضور الجيم / الموقع الحي",
                    detail = "تأكيد الوعي المكاني في ${fix.label}",
                    locationLabel = fix.label,
                    lat = fix.latitude,
                    lng = fix.longitude
                )
            }
        }
    }

    val coreTasks = remember(data.tasks) {
        val explicit = data.tasks.filter { it.coreToday }.take(3)
        if (explicit.isNotEmpty()) explicit else data.tasks.filter { !it.completed }.take(3)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("today_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live AI Feedback Banner
        if (aiState !is AiTaskState.Idle) {
            item {
                AiResultPanel(
                    state = aiState,
                    onSpeak = { audioController.speakCalmText(it) },
                    onDismiss = { viewModel.clearGeneralAi() }
                )
            }
        }

        // 2. Prayer Times & Cairo Quran Radio Strip (AlAdhan + Quran API)
        item {
            JubaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Mosque,
                            contentDescription = null,
                            tint = CyanMint,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "مواقيت الصلاة • ${prayerData.locationName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPure
                            )
                            Text(
                                text = prayerData.hijriDateAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }

                    // Live Cairo Quran Radio Toggle
                    Surface(
                        onClick = {
                            if (radioPlaying) {
                                audioController.stopQuranRadio()
                                radioPlaying = false
                                radioStatusMsg = null
                            } else {
                                radioStatusMsg = "جاري الاتصال بإذاعة القرآن..."
                                audioController.startQuranRadio(
                                    onStarted = {
                                        radioPlaying = true
                                        radioStatusMsg = "بث مباشر — إذاعة القرآن الكريم (القاهرة)"
                                    },
                                    onError = { err ->
                                        radioPlaying = false
                                        radioStatusMsg = err
                                    }
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (radioPlaying) EmeraldSuccess.copy(alpha = 0.2f) else NavyElevated,
                        border = BorderStroke(1.dp, if (radioPlaying) EmeraldSuccess else NavyOutline),
                        modifier = Modifier.testTag("quran_radio_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (radioPlaying) Icons.Filled.Stop else Icons.Filled.Radio,
                                contentDescription = stringResource(if (radioPlaying) R.string.cd_stop_radio else R.string.cd_play_radio),
                                tint = if (radioPlaying) EmeraldSuccess else CyanElectric,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (radioPlaying) "إيقاف" else "إذاعة القرآن",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPure
                            )
                        }
                    }
                }

                if (radioStatusMsg != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = radioStatusMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = CyanMint
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf(
                        "الفجر" to prayerData.fajr,
                        "الظهر" to prayerData.dhuhr,
                        "العصر" to prayerData.asr,
                        "المغرب" to prayerData.maghrib,
                        "العشاء" to prayerData.isha
                    ).forEach { (name, time) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(name, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            Text(
                                text = time,
                                style = JubaMonoStyle.copy(fontSize = 13.sp),
                                color = CyanElectric
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${prayerData.dailyAyahText} — ${prayerData.dailyAyahRef}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // 3. Dual Focus Timer (25/5 Pomodoro & 90m Ultradian Flow) + Ambient Focus Soundscapes
        item {
            val mins = timerState.remainingSeconds / 60
            val secs = timerState.remainingSeconds % 60
            JubaCard(highlightBorder = timerState.running, accentColor = CyanElectric) {
                SectionHeader(
                    title = "مؤقت التدفق والتركيز المرن",
                    badge = if (timerState.running) "حالة التدفق نشطة" else "Layer 6"
                )
                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FocusTimerMode.entries) { mode ->
                        FilterChip(
                            selected = timerState.mode == mode,
                            onClick = { viewModel.selectTimerMode(mode) },
                            label = { Text(mode.labelAr, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanElectric.copy(alpha = 0.2f),
                                selectedLabelColor = CyanElectric
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = String.format("%02d:%02d", mins, secs),
                        style = MaterialTheme.typography.displayLarge,
                        color = if (timerState.running) CyanElectric else TextPure,
                        modifier = Modifier.testTag("focus_timer_display")
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { viewModel.toggleFocusTimer() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (timerState.running) AmberAlert else CyanElectric,
                                contentColor = NavyDeep
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("focus_timer_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (timerState.running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (timerState.running) "إيقاف مؤقت" else "ابدأ التدفق")
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = { viewModel.resetFocusTimer() },
                            modifier = Modifier.testTag("focus_timer_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "إعادة ضبط المؤقت",
                                tint = TextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = CyanMint,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "المشهد الصوتي للتركيز (توليد موجات هادئة):",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FocusSoundscapeMode.entries) { mode ->
                        FilterChip(
                            selected = timerState.soundscape == mode,
                            onClick = {
                                viewModel.setSoundscape(mode)
                                if (mode == FocusSoundscapeMode.OFF) {
                                    audioController.stopFocusSoundscape()
                                } else {
                                    audioController.startFocusSoundscape(mode, scope)
                                }
                            },
                            label = { Text(mode.labelAr, style = MaterialTheme.typography.bodySmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldSuccess.copy(alpha = 0.22f),
                                selectedLabelColor = CyanMint
                            )
                        )
                    }
                }
            }
        }

        // 4. Core 1–3 Daily Tasks + One-Tap "قسّم المهمة" (Flash-Lite AI)
        item {
            JubaCard {
                SectionHeader(
                    title = "أهم 1–3 مهام جوهرية اليوم",
                    badge = "${coreTasks.count { it.completed }}/${coreTasks.size} منجز",
                    accent = EmeraldSuccess
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (coreTasks.isEmpty()) {
                    Text(
                        text = "يومك صافٍ — أضف مهمة جوهرية واحدة الآن بخطوة بداية مصغّرة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                } else {
                    coreTasks.forEach { task ->
                        Surface(
                            color = NavyElevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        IconButton(onClick = { viewModel.toggleTask(task) }) {
                                            Icon(
                                                imageVector = if (task.completed) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                                contentDescription = "تبديل الإنجاز",
                                                tint = if (task.completed) EmeraldSuccess else CyanElectric,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (task.completed) TextMuted else TextPure,
                                                textDecoration = if (task.completed) TextDecoration.LineThrough else null
                                            )
                                            if (task.microStep.isNotBlank()) {
                                                Text(
                                                    text = "خطوة البداية: ${task.microStep}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = CyanMint
                                                )
                                            }
                                        }
                                    }

                                    TextButton(
                                        onClick = { viewModel.splitTaskWithAi(task) },
                                        modifier = Modifier.testTag("split_task_btn_${task.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = CyanElectric,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("قسّم", color = CyanElectric, style = MaterialTheme.typography.labelMedium)
                                    }
                                }

                                if (task.subSteps.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    task.subSteps.take(4).forEachIndexed { idx, step ->
                                        Text(
                                            text = "  ${idx + 1}. $step",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = coreTaskInput,
                        onValueChange = { coreTaskInput = it },
                        placeholder = { Text("أضف مهمة جوهرية جديدة...", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("today_core_task_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanElectric,
                            unfocusedBorderColor = NavyOutline,
                            focusedTextColor = TextPure,
                            unfocusedTextColor = TextPure
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (coreTaskInput.isNotBlank()) {
                                viewModel.addTask(
                                    title = coreTaskInput,
                                    microStep = "ابدأ لمدة دقيقتين فقط لكسر الحاجز",
                                    domain = LifeDomain.CAREER,
                                    quadrant = "Q1_DO",
                                    coreToday = true,
                                    highImpact8020 = true,
                                    estimatedMinutes = 25L
                                )
                                coreTaskInput = ""
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("today_add_core_task_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "إضافة مهمة")
                    }
                }
            }
        }

        // 5. Smart Quick Capture Hub (Wallet NLP + Receipt Vision, Voice Brain Dump, Spatial/Gym, Evening Closing)
        item {
            JubaCard {
                SectionHeader(title = "الإدخال الذكي السريع والتكاملات اليومية", badge = "AI + GPS + Vision")
                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tabs = listOf(
                        0 to "المحفظة والفواتير",
                        1 to "تفريغ صوتي",
                        2 to "الجيم والخرائط",
                        3 to "الإغلاق والمرونة"
                    )
                    items(tabs) { (idx, label) ->
                        FilterChip(
                            selected = quickTab == idx,
                            onClick = { quickTab = idx },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanElectric.copy(alpha = 0.2f),
                                selectedLabelColor = CyanElectric
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (quickTab) {
                    0 -> {
                        // Smart Wallet NLP (Flash-Lite) + Receipt Photo Scanner (Gemini Vision)
                        OutlinedTextField(
                            value = walletText,
                            onValueChange = { walletText = it },
                            placeholder = { Text("مثال: صرفت 150 قهوة وكتاب من مكتبة وسط البلد", style = MaterialTheme.typography.bodySmall) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("smart_wallet_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanElectric,
                                unfocusedBorderColor = NavyOutline,
                                focusedTextColor = TextPure,
                                unfocusedTextColor = TextPure
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.addSmartWalletNatural(walletText)
                                    walletText = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("smart_wallet_submit_btn")
                            ) {
                                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تحليل وتسجيل")
                            }
                            OutlinedButton(
                                onClick = {
                                    receiptPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                border = BorderStroke(1.dp, CyanMint),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("scan_receipt_btn")
                            ) {
                                Icon(Icons.Filled.DocumentScanner, contentDescription = stringResource(R.string.cd_pick_image), tint = CyanMint, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("مسح فاتورة", color = CyanMint)
                            }
                        }
                    }

                    1 -> {
                        // Audio Transcription & GTD Brain Dump
                        Text(
                            text = "سجّل أفكارك صوتياً وسيقوم Gemini بتفريغها واستخراج مهام صندوق وارد GTD وحفظ ملخص حالتك الذهنية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                if (isRecordingAudio) {
                                    isRecordingAudio = false
                                    val bytes = audioController.stopRecordingAndGetBytes()
                                    if (bytes != null && bytes.isNotEmpty()) {
                                        viewModel.transcribeVoiceBrainDump(bytes)
                                    }
                                } else {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        isRecordingAudio = audioController.startRecording()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecordingAudio) RedCritical else CyanElectric,
                                contentColor = if (isRecordingAudio) TextPure else NavyDeep
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("voice_brain_dump_btn")
                        ) {
                            Icon(
                                imageVector = if (isRecordingAudio) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = stringResource(R.string.cd_voice_capture)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isRecordingAudio) "إيقاف التسجيل وتفريغ الصوت" else "ابدأ تفريغ الذهن الصوتي")
                        }
                    }

                    2 -> {
                        // Spatial Awareness: Gym Check-in + Google Maps Places & AI Discovery
                        Text(
                            text = "الموقع الحالي: ${prayerData.locationName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanMint
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val hasLoc = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasLoc) {
                                        scope.launch {
                                            val fix = LocationHelper.fetchCurrentLocation(context)
                                            viewModel.refreshPrayerTimes(fix)
                                            viewModel.addLifeLog(
                                                kind = "GYM",
                                                domain = LifeDomain.HEALTH.code,
                                                title = "تسجيل حضور الجيم (GPS)",
                                                detail = "تم تأكيد الحضور المكاني وتحديث المجال الصحي.",
                                                locationLabel = fix.label,
                                                lat = fix.latitude,
                                                lng = fix.longitude
                                            )
                                        }
                                    } else {
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = NavyDeep),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("gym_checkin_btn")
                            ) {
                                Icon(Icons.Filled.FitnessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("حضور الجيم")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.discoverNearbyPlaces("جيم ومكان هادئ للمذاكرة وممشى للاستشفاء")
                                },
                                border = BorderStroke(1.dp, CyanElectric),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("discover_places_btn")
                            ) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ترشيح أماكن", color = CyanElectric)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                LocationHelper.openInGoogleMaps(
                                    context,
                                    30.0444,
                                    31.2357,
                                    "Gym or quiet study cafe"
                                )
                            }
                        ) {
                            Text("فتح خرائط Google للاستكشاف المباشر ↗", color = CyanMint)
                        }
                    }

                    3 -> {
                        // Buffer Time, Daily Joy, TPM Self-Maintenance & Non-Punitive Evening Closing Ritual
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "هامش المرونة (Buffer Time):",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyanMint
                            )
                            Text(
                                text = "${bufferMinutesSlider.roundToLong()} دقيقة",
                                style = JubaMonoStyle.copy(fontSize = 13.sp),
                                color = CyanElectric
                            )
                        }
                        Slider(
                            value = bufferMinutesSlider,
                            onValueChange = { bufferMinutesSlider = it },
                            valueRange = 0f..180f,
                            colors = SliderDefaults.colors(
                                thumbColor = CyanElectric,
                                activeTrackColor = CyanElectric
                            ),
                            modifier = Modifier.testTag("buffer_time_slider")
                        )

                        OutlinedTextField(
                            value = dailyJoyInput,
                            onValueChange = { dailyJoyInput = it },
                            label = { Text("متعة اليوم المحجوزة (Daily Joy)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_joy_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanMint,
                                unfocusedBorderColor = NavyOutline,
                                focusedTextColor = TextPure,
                                unfocusedTextColor = TextPure
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.updateDailyRitualSettings(
                                    bufferMinutes = bufferMinutesSlider.roundToLong(),
                                    dailyJoy = dailyJoyInput.ifBlank { "مشي هادئ بدون هاتف" },
                                    weeklyCapHours = data.profile.weeklyCapacityHours
                                )
                            },
                            border = BorderStroke(1.dp, CyanMint),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_ritual_settings_btn")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, tint = CyanMint, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("حفظ هامش المرونة ومتعة اليوم", color = CyanMint)
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "الصيانة الإنتاجية الشاملة للذات (TPM الوقائية):",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberAlert
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = tpmSleep,
                                    onClick = { tpmSleep = !tpmSleep },
                                    label = { Text("نوم كافٍ (7–8 س)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldSuccess.copy(alpha = 0.22f),
                                        selectedLabelColor = EmeraldSuccess
                                    )
                                )
                            }
                            item {
                                FilterChip(
                                    selected = tpmHydration,
                                    onClick = { tpmHydration = !tpmHydration },
                                    label = { Text("ترطيب وحركة") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldSuccess.copy(alpha = 0.22f),
                                        selectedLabelColor = EmeraldSuccess
                                    )
                                )
                            }
                            item {
                                FilterChip(
                                    selected = tpmDigitalDetox,
                                    onClick = { tpmDigitalDetox = !tpmDigitalDetox },
                                    label = { Text("فصل عن الشاشات") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldSuccess.copy(alpha = 0.22f),
                                        selectedLabelColor = EmeraldSuccess
                                    )
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                val doneItems = buildList {
                                    if (tpmSleep) add("نوم كافٍ")
                                    if (tpmHydration) add("ترطيب وحركة")
                                    if (tpmDigitalDetox) add("فصل عن الشاشات")
                                }
                                val summary = if (doneItems.isEmpty()) "فحص صيانة وقائية عامة" else doneItems.joinToString(" • ")
                                viewModel.addLifeLog(
                                    kind = "CLOSING",
                                    domain = LifeDomain.HEALTH.code,
                                    title = "الصيانة الإنتاجية للذات (TPM)",
                                    detail = summary
                                )
                            },
                            border = BorderStroke(1.dp, AmberAlert),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("log_tpm_btn")
                        ) {
                            Icon(Icons.Filled.Build, contentDescription = null, tint = AmberAlert, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("توثيق الصيانة الوقائية (TPM)", color = AmberAlert)
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = closingNote,
                            onValueChange = { closingNote = it },
                            placeholder = { Text("طقس الإغلاق المسائي (5–10 د): إنجاز واحد تشكر نفسك عليه اليوم دون جلد ذات...", style = MaterialTheme.typography.bodySmall) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("evening_closing_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanElectric,
                                unfocusedBorderColor = NavyOutline,
                                focusedTextColor = TextPure,
                                unfocusedTextColor = TextPure
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Button(
                                onClick = {
                                    if (closingNote.isNotBlank()) {
                                        viewModel.addLifeLog(
                                            kind = "CLOSING",
                                            domain = LifeDomain.SELF.code,
                                            title = "طقس الإغلاق المسائي",
                                            detail = closingNote
                                        )
                                        closingNote = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("evening_closing_submit_btn")
                            ) {
                                Icon(Icons.Filled.NightlightRound, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("توثيق الإغلاق")
                            }
                            TextButton(onClick = onJumpToSos) {
                                Text("شعرت بضغط؟ افتح SOS", color = AmberAlert)
                            }
                        }
                    }
                }
            }
        }
    }
}
