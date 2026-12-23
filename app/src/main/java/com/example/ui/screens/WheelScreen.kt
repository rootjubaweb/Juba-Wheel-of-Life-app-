package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AudioAndMediaController
import com.example.data.model.LifeDomain
import com.example.ui.components.AiResultPanel
import com.example.ui.components.InteractiveLifeWheelCanvas
import com.example.ui.components.JubaCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.CyanMint
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JubaMonoStyle
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.JubaDashboardData
import com.example.ui.viewmodel.JubaOsViewModel
import kotlinx.coroutines.launch

@Composable
fun WheelScreen(
    data: JubaDashboardData,
    aiState: AiTaskState,
    audioController: AudioAndMediaController,
    viewModel: JubaOsViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val bookResults by viewModel.bookResults.collectAsStateWithLifecycle()
    val booksLoading by viewModel.booksLoading.collectAsStateWithLifecycle()

    var selectedDomain by remember { mutableStateOf<LifeDomain?>(LifeDomain.CAREER) }
    var moduleTab by remember { mutableIntStateOf(0) }
    var studyPrompt by remember { mutableStateOf("لخّص المفاهيم الرئيسية بأسلوب فاينمان واطرح 3 أسئلة استرجاع نشط") }

    val studyPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it)
                }
                if (bmp != null) viewModel.analyzeStudyPhoto(bmp, studyPrompt)
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                val mime = context.contentResolver.getType(uri) ?: "video/mp4"
                if (bytes != null) {
                    viewModel.analyzeVideoClip(
                        bytes,
                        mime,
                        "استخرج أهم النقاط التنفيذية من هذا الفيديو (محاضرة تعليمية أو أداء تمرين رياضي)"
                    )
                }
            }
        }
    }

    val selectedScore = data.wheelScores.firstOrNull { it.domain == selectedDomain }
        ?: data.wheelScores.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wheel_screen_list"),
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

        // 1. Data-Driven 8-Domain Interactive Wheel & Focus Season
        item {
            JubaCard(highlightBorder = true) {
                SectionHeader(
                    title = "عجلة الحياة التلقائية (Data-Driven)",
                    badge = "موسم التركيز: ${data.profile.focusDomains.size}/5"
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "تُحسب النتائج تلقائياً من أنشطتك الفعلية في المحفظة، الجيم، المكتبة، الورد، والمهام.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )

                InteractiveLifeWheelCanvas(
                    scores = data.wheelScores,
                    selectedDomain = selectedDomain,
                    onSelectDomain = { selectedDomain = it }
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(data.wheelScores) { item ->
                        FilterChip(
                            selected = selectedDomain == item.domain,
                            onClick = { selectedDomain = item.domain },
                            label = {
                                Text(
                                    text = "${item.domain.shortAr} ${String.format("%.1f", item.score)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanElectric.copy(alpha = 0.24f),
                                selectedLabelColor = CyanElectric,
                                containerColor = if (item.isFocusSeason) CyanElectric.copy(alpha = 0.1f) else NavyElevated
                            )
                        )
                    }
                }

                if (selectedScore != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = NavyElevated,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${selectedScore.domain.titleAr} • ${selectedScore.maturityStageAr}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CyanElectric
                                )
                                Text(
                                    text = "${String.format("%.1f", selectedScore.score)} / 10",
                                    style = JubaMonoStyle.copy(fontSize = 15.sp),
                                    color = EmeraldSuccess
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = selectedScore.domain.pillarsSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { viewModel.toggleFocusDomain(selectedScore.domain) },
                                border = BorderStroke(
                                    1.dp,
                                    if (selectedScore.isFocusSeason) CyanElectric else NavyOutline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    text = if (selectedScore.isFocusSeason) "نشط في موسم التركيز (اضغط للتحويل لصيانة دنيا)" else "تفعيل ضمن موسم التركيز (3–5 مجالات)",
                                    color = if (selectedScore.isFocusSeason) CyanElectric else TextSecondary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Wellbeing KPI Strip
        item {
            JubaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    KpiStatBox("مؤشر PERMA", String.format("%.1f/10", data.permaAverage), CyanMint)
                    KpiStatBox("كفاءة الإنتاجية", "${data.productivityEfficiency.toInt()}%", CyanElectric)
                    KpiStatBox("سلم هاوكنز", "${data.profile.hawkinsLevel}", EmeraldSuccess)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { viewModel.analyzeLifeWheelDeeply() },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("analyze_wheel_deep_btn")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تحليل العجلة والمنطقة العمياء بالتفكير العميق")
                }
            }
        }

        // 3. Expanded 4 Sub-Modules Card
        item {
            JubaCard {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tabs = listOf(
                        0 to "هندسة الثروة",
                        1 to "المكتبة وBooks",
                        2 to "الطاقة وPERMA وجوهاري",
                        3 to "رادار الوقت والورد"
                    )
                    items(tabs) { (idx, label) ->
                        FilterChip(
                            selected = moduleTab == idx,
                            onClick = { moduleTab = idx },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanElectric.copy(alpha = 0.2f),
                                selectedLabelColor = CyanElectric
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (moduleTab) {
                    0 -> WealthEngineModule(data = data, viewModel = viewModel)
                    1 -> DeepLearningLibraryModule(
                        books = bookResults,
                        booksLoading = booksLoading,
                        studyPrompt = studyPrompt,
                        onStudyPromptChange = { studyPrompt = it },
                        onPickStudyPhoto = {
                            studyPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onPickVideo = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        viewModel = viewModel
                    )
                    2 -> WellbeingJohariEnergyModule(data = data, viewModel = viewModel)
                    3 -> TimeAuditAndSpiritualModule(data = data, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun KpiStatBox(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = JubaMonoStyle.copy(fontSize = 18.sp), color = color)
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextMuted)
    }
}
