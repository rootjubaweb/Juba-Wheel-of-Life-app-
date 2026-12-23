package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.roundToLong
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AudioAndMediaController
import com.example.data.model.HabitStage
import com.example.data.model.LifeDomain
import com.example.data.model.TaskQuadrant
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPure
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.JubaDashboardData
import com.example.ui.viewmodel.JubaOsViewModel

@Composable
fun PrioritiesScreen(
    data: JubaDashboardData,
    aiState: AiTaskState,
    audioController: AudioAndMediaController,
    viewModel: JubaOsViewModel
) {
    var selectedQuadrant by remember { mutableStateOf<TaskQuadrant?>(null) }
    var only8020 by remember { mutableStateOf(false) }
    var inboxTitle by remember { mutableStateOf("") }
    var selectedDomain by remember { mutableStateOf(LifeDomain.CAREER) }

    var habitTitle by remember { mutableStateOf("") }
    var habitKind by remember { mutableStateOf("BUILD") } // BUILD or RECOVERY (Waa'i)
    var habitObstacle by remember { mutableStateOf("أنسى أو أشعر بإرهاق آخر اليوم") }
    var capacitySlider by remember(data.profile.weeklyCapacityHours) {
        mutableFloatStateOf(data.profile.weeklyCapacityHours.coerceIn(10L, 80L).toFloat())
    }
    var decisionTopic by remember { mutableStateOf("") }

    val plannedHours = data.weeklyPlannedMinutes / 60f
    val capacityHours = capacitySlider.coerceAtLeast(1f)
    val capacityRatio = (plannedHours / capacityHours).coerceIn(0f, 1.5f)
    val isOverloaded = capacityRatio > 0.85f

    val filteredTasks = remember(data.tasks, selectedQuadrant, only8020) {
        data.tasks.filter { task ->
            val qMatch = selectedQuadrant == null || task.quadrant == selectedQuadrant?.code
            val pMatch = !only8020 || task.highImpact8020
            qMatch && pMatch
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("priorities_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (aiState !is AiTaskState.Idle) {
            item {
                AiResultPanel(
                    state = aiState,
                    onSpeak = { audioController.speakCalmText(it) },
                    onDismiss = { viewModel.clearGeneralAi() }
                )
            }
        }

        // 1. Weekly Capacity Meter & Non-Punitive "NO" Filter
        item {
            JubaCard(
                highlightBorder = isOverloaded,
                accentColor = if (isOverloaded) AmberAlert else CyanElectric
            ) {
                SectionHeader(
                    title = "عداد الطاقة الاستيعابية الأسبوعي",
                    badge = if (isOverloaded) "تنبيه السعة • فلتر «لا»" else "متزن",
                    accent = if (isOverloaded) AmberAlert else EmeraldSuccess
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = String.format("%.1f ساعة مخططة", plannedHours),
                        style = JubaMonoStyle.copy(fontSize = 14.sp),
                        color = if (isOverloaded) AmberAlert else CyanElectric
                    )
                    Text(
                        text = "السعة: ${capacitySlider.roundToLong()} ساعة",
                        style = JubaMonoStyle.copy(fontSize = 14.sp),
                        color = TextMuted
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { capacityRatio.coerceAtMost(1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = if (isOverloaded) AmberAlert else CyanElectric,
                    trackColor = NavyElevated
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "تخصيص حد السعة الأسبوعية المتاح للعمل العميق (10–80 ساعة):",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Slider(
                    value = capacitySlider,
                    onValueChange = { capacitySlider = it },
                    onValueChangeFinished = {
                        viewModel.updateDailyRitualSettings(
                            bufferMinutes = data.profile.bufferMinutes,
                            dailyJoy = data.profile.dailyJoy,
                            weeklyCapHours = capacitySlider.roundToLong()
                        )
                    },
                    valueRange = 10f..80f,
                    colors = SliderDefaults.colors(
                        thumbColor = if (isOverloaded) AmberAlert else CyanElectric,
                        activeTrackColor = if (isOverloaded) AmberAlert else CyanElectric
                    ),
                    modifier = Modifier.testTag("weekly_capacity_slider")
                )
                if (isOverloaded) {
                    Text(
                        text = "اقتربت من الحد الأقصى للطاقة — فعّل فلتر «لا» أو استخدم زر «قسّم المهمة» لتخفيف الحمل بدون جلد ذات.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberAlert
                    )
                }
            }
        }

        // 2. GTD Inbox + 2-Minute Rule + Eisenhower + 80/20 Pareto
        item {
            JubaCard {
                SectionHeader("صندوق وارد GTD ومصفوفة أيزنهاور", "80/20 Pareto")
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = inboxTitle,
                    onValueChange = { inboxTitle = it },
                    placeholder = { Text("فرّغ مهمة في صندوق وارد GTD...", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gtd_inbox_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanElectric,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LifeDomain.entries) { d ->
                        FilterChip(
                            selected = selectedDomain == d,
                            onClick = { selectedDomain = d },
                            label = { Text(d.shortAr, style = MaterialTheme.typography.bodySmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanElectric.copy(alpha = 0.2f),
                                selectedLabelColor = CyanElectric
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (inboxTitle.isNotBlank()) {
                            viewModel.addTask(
                                title = inboxTitle,
                                microStep = "قاعدة الدقيقتين: ابدأ بأول خطوة فورية",
                                domain = selectedDomain,
                                quadrant = TaskQuadrant.INBOX.code,
                                coreToday = false,
                                highImpact8020 = true,
                                estimatedMinutes = 30L
                            )
                            inboxTitle = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("gtd_add_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إضافة لصندوق الوارد")
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Quadrant + 80/20 filter strip
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedQuadrant == null,
                            onClick = { selectedQuadrant = null },
                            label = { Text("الكل (${data.tasks.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = only8020,
                            onClick = { only8020 = !only8020 },
                            label = { Text("أثر 80/20 فقط") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldSuccess.copy(alpha = 0.2f),
                                selectedLabelColor = EmeraldSuccess
                            )
                        )
                    }
                    items(TaskQuadrant.entries) { q ->
                        FilterChip(
                            selected = selectedQuadrant == q,
                            onClick = { selectedQuadrant = q },
                            label = { Text(q.labelAr, style = MaterialTheme.typography.bodySmall) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (filteredTasks.isEmpty()) {
                    Text(
                        text = "لا توجد مهام في هذا القسم حالياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    filteredTasks.take(10).forEach { task ->
                        Surface(
                            color = NavyElevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        IconButton(onClick = { viewModel.toggleTask(task) }) {
                                            Icon(
                                                imageVector = if (task.completed) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                                contentDescription = "إنجاز المهمة",
                                                tint = if (task.completed) EmeraldSuccess else CyanElectric
                                            )
                                        }
                                        Column {
                                            Text(task.title, style = MaterialTheme.typography.titleSmall, color = TextPure)
                                            Text(
                                                text = "${LifeDomain.fromCode(task.domain).shortAr} • ${TaskQuadrant.fromCode(task.quadrant).labelAr} • ${task.estimatedMinutes}د",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextMuted
                                            )
                                        }
                                    }
                                    IconButton(onClick = { viewModel.deleteTask(task.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف المهمة", tint = TextMuted)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextButton(onClick = { viewModel.splitTaskWithAi(task) }) {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("قسّم المهمة", color = CyanElectric)
                                    }
                                    TextButton(
                                        onClick = {
                                            viewModel.promoteTaskQuadrant(task, TaskQuadrant.Q1_DO.code, true)
                                        }
                                    ) {
                                        Text("ترقية لليوم (1–3)", color = CyanMint)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Non-Punitive Habits & Waa'i Recovery (7 -> 21 -> 90) + COM-B AI Diagnostic
        item {
            JubaCard {
                SectionHeader("العادات الذرية والتعافي (واعي + COM-B)", "بدون تصفير عقابي", EmeraldSuccess)
                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = habitKind == "BUILD",
                        onClick = { habitKind = "BUILD" },
                        label = { Text("بناء عادة ذرية") }
                    )
                    FilterChip(
                        selected = habitKind == "RECOVERY",
                        onClick = { habitKind = "RECOVERY" },
                        label = { Text("مسار تعافي (واعي)") }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = habitTitle,
                        onValueChange = { habitTitle = it },
                        placeholder = { Text("مثال: قراءة 5 صفحات أو صيام رقمي قبل النوم", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("habit_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldSuccess,
                            unfocusedBorderColor = NavyOutline,
                            focusedTextColor = TextPure,
                            unfocusedTextColor = TextPure
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (habitTitle.isNotBlank()) {
                                viewModel.addHabit(
                                    title = habitTitle,
                                    domain = if (habitKind == "RECOVERY") LifeDomain.SELF else selectedDomain,
                                    kind = habitKind,
                                    cue = "بعد صلاة الفجر / قبل النوم",
                                    microAction = "دقيقتان فقط في البداية"
                                )
                                habitTitle = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = NavyDeep),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("add_habit_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "إضافة عادة")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (data.habits.isEmpty()) {
                    Text(
                        text = "أضف أول عادة ذرية أو مسار تعافي (واعي) وستتدرج تلقائياً من 7 ← 21 ← 90 يوماً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    data.habits.forEach { habit ->
                        val stage = HabitStage.fromCode(habit.stage)
                        Surface(
                            color = NavyElevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (habit.kind == "RECOVERY") Icons.Filled.Shield else Icons.Filled.Healing,
                                            contentDescription = null,
                                            tint = if (habit.kind == "RECOVERY") CyanMint else EmeraldSuccess,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(habit.title, style = MaterialTheme.typography.titleSmall, color = TextPure)
                                            Text(
                                                text = "${stage.labelAr} • استمرارية: ${habit.streakDays} يوم",
                                                style = JubaMonoStyle.copy(fontSize = 12.sp),
                                                color = EmeraldSuccess
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = { viewModel.checkInHabit(habit) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (habit.completedToday) EmeraldSuccess else CyanElectric,
                                            contentColor = NavyDeep
                                        ),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(if (habit.completedToday) "مُنجز ✓" else "توثيق")
                                    }
                                }
                                if (habit.comBDiagnosis.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "تشخيص COM-B: ${habit.comBDiagnosis}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AmberAlert
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { viewModel.diagnoseHabitWithAi(habit, habitObstacle) },
                                    border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.6f)),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("تعثّرت العادة؟ فحص COM-B وتعديل الخطة", color = AmberAlert, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Layer 5 Deep Decision Engine (First Principles + Inversion + Second-Order + OODA)
        item {
            JubaCard(highlightBorder = true, accentColor = CyanMint) {
                SectionHeader(
                    title = "محرك القرارات المتقدمة (Layer 5)",
                    badge = "المبادئ الأولى • OODA",
                    accent = CyanMint
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "حلّل أي قرار مصيري أو تخصيص موارد عبر المبادئ الأولى، التفكير العكسي، التفكير من الدرجة الثانية، وحلقة OODA.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val quickPrompts = listOf(
                        "هل أطلق مشروعاً جانبياً هذا الربع؟",
                        "كيف أوزّع 10 ساعات أسبوعياً بين التعلم والدخل؟",
                        "هل أقبل عرضاً جديداً أم أعمّق تخصصي الحالي؟"
                    )
                    items(quickPrompts) { sample ->
                        FilterChip(
                            selected = decisionTopic == sample,
                            onClick = { decisionTopic = sample },
                            label = { Text(sample, style = MaterialTheme.typography.bodySmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanMint.copy(alpha = 0.2f),
                                selectedLabelColor = CyanMint
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = decisionTopic,
                    onValueChange = { decisionTopic = it },
                    placeholder = { Text("اكتب القرار أو المعضلة المطلوب تحليلها...", style = MaterialTheme.typography.bodySmall) },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("decision_engine_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanMint,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (decisionTopic.isNotBlank()) {
                            viewModel.analyzeDecisionDeeply(decisionTopic)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanMint, contentColor = NavyDeep),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("decision_engine_btn")
                ) {
                    Icon(Icons.Filled.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تحليل القرار (المبادئ الأولى + التفكير العكسي + OODA)")
                }
            }
        }
    }
}
