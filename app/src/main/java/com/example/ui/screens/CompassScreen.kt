package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AudioAndMediaController
import com.example.data.ai.VisionAspectRatio
import com.example.data.ai.VisionImageSize
import com.example.ui.components.AiResultPanel
import com.example.ui.components.JubaCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.CyanMint
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.RedCritical
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPure
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.JubaDashboardData
import com.example.ui.viewmodel.JubaOsViewModel
import com.example.ui.viewmodel.VisionImageState
import kotlinx.coroutines.launch

@Composable
fun CompassScreen(
    data: JubaDashboardData,
    compassAiState: AiTaskState,
    visionImageState: VisionImageState,
    storyboardState: AiTaskState,
    audioController: AudioAndMediaController,
    viewModel: JubaOsViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var coreValuesList by remember(data.compass.coreValues) { mutableStateOf(data.compass.coreValues) }
    var newValueInput by remember { mutableStateOf("") }
    var ikigaiText by remember(data.compass.ikigaiSummary) { mutableStateOf(data.compass.ikigaiSummary) }
    var swotText by remember(data.compass.swotText) { mutableStateOf(data.compass.swotText) }
    var pestleTopic by remember { mutableStateOf("تطوير التطبيقات والذكاء الاصطناعي وبناء دخل مستقل") }
    var pestleText by remember(data.compass.pestleText) { mutableStateOf(data.compass.pestleText) }
    var okrsText by remember(data.compass.okrsText) { mutableStateOf(data.compass.okrsText) }
    var bscText by remember(data.compass.bscText) { mutableStateOf(data.compass.bscText) }
    var bomText by remember(data.compass.bomList) { mutableStateOf(data.compass.bomList) }
    var woopText by remember(data.compass.woopPlanB) { mutableStateOf(data.compass.woopPlanB) }

    // Vision Board Studio (Nano Banana Image Generation + Aspect Ratio + 1K/2K/4K + Motion Storyboard)
    var visionPrompt by remember { mutableStateOf("مكتب مهندس هادئ يطل على أفق فجر أزرق وسايان يرمز للانضباط والاستقلالية المالية") }
    var selectedRatio by remember { mutableStateOf(VisionAspectRatio.RATIO_16_9) }
    var selectedSize by remember { mutableStateOf(VisionImageSize.SIZE_2K) }
    var duotoneStyle by remember { mutableStateOf(true) }
    var motionAspect by remember { mutableStateOf("16:9") }
    var pickedMotionBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val motionPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                pickedMotionBitmap = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("compass_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Core Values Filter + Ikigai + SWOT + Live Google Search PESTLE Radar
        item {
            JubaCard {
                SectionHeader("البوصلة الاستراتيجية (كل 90 يوماً)", "Layer 2 • High Thinking")
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "القيم العليا — فلتر الفرص (3–5 قيم):",
                    style = MaterialTheme.typography.bodySmall,
                    color = CyanMint
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(coreValuesList) { valueItem ->
                        InputChip(
                            selected = true,
                            onClick = {
                                if (coreValuesList.size > 1) {
                                    coreValuesList = coreValuesList.filterNot { it == valueItem }
                                }
                            },
                            label = { Text(valueItem, style = MaterialTheme.typography.labelMedium) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "إزالة القيمة $valueItem",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = InputChipDefaults.inputChipColors(
                                selectedContainerColor = CyanMint.copy(alpha = 0.18f),
                                selectedLabelColor = CyanMint,
                                selectedTrailingIconColor = CyanMint
                            )
                        )
                    }
                }
                if (coreValuesList.size < 5) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newValueInput,
                            onValueChange = { newValueInput = it },
                            placeholder = { Text("أضف قيمة عليا جديدة (حتى 5 قيم)...", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("core_value_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanMint,
                                unfocusedBorderColor = NavyOutline,
                                focusedTextColor = TextPure,
                                unfocusedTextColor = TextPure
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val cleaned = newValueInput.trim()
                                if (cleaned.isNotEmpty() && !coreValuesList.contains(cleaned) && coreValuesList.size < 5) {
                                    coreValuesList = coreValuesList + cleaned
                                    newValueInput = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanMint, contentColor = NavyDeep),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("add_core_value_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "إضافة قيمة عليا")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = ikigaiText,
                    onValueChange = { ikigaiText = it },
                    label = { Text("نموذج إيكيجاي والرسالة العليا") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanElectric,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = swotText,
                    onValueChange = { swotText = it },
                    label = { Text("التحليل الرباعي الشخصي (SWOT)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanElectric,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Google Search Grounded PESTLE Radar
                OutlinedTextField(
                    value = pestleTopic,
                    onValueChange = { pestleTopic = it },
                    label = { Text("مجال مسح رادار الواقع الخارجي (PESTLE عبر بحث Google)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pestle_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanMint,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.runPestleSearchRadar(pestleTopic) },
                        border = BorderStroke(1.dp, CyanMint),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("run_pestle_search_btn")
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = null, tint = CyanMint, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("رادار بحث Google", color = CyanMint)
                    }
                    Button(
                        onClick = {
                            val updated = data.compass.copy(
                                coreValues = coreValuesList,
                                ikigaiSummary = ikigaiText,
                                swotText = swotText,
                                pestleText = pestleText.ifBlank { pestleTopic },
                                okrsText = okrsText,
                                bscText = bscText,
                                bomList = bomText,
                                woopPlanB = woopText
                            )
                            viewModel.saveCompass(updated)
                            viewModel.synthesizeCompassWithHighThinking(updated)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("high_thinking_compass_btn")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("توليف بالتفكير العميق")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = pestleText,
                    onValueChange = { pestleText = it },
                    label = { Text("ملخص رادار الواقع الخارجي (PESTLE)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanMint,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = okrsText,
                    onValueChange = { okrsText = it },
                    label = { Text("أهداف OKRs (1–2 هدف كل 90 يوماً — SMARTER)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanElectric,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = bscText,
                    onValueChange = { bscText = it },
                    label = { Text("عدسات بطاقة الأداء المتوازن الأربع (BSC: المال، التعلم، العمليات، العلاقات)") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bsc_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanElectric,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = bomText,
                    onValueChange = { bomText = it },
                    label = { Text("قائمة المتطلبات المسبقة قبل بدء المشاريع (BOM)") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bom_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanElectric,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = woopText,
                    onValueChange = { woopText = it },
                    label = { Text("خطة WOOP للعقبات الداخلية + السيناريو البديل (Plan B)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanElectric,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        viewModel.saveCompass(
                            data.compass.copy(
                                coreValues = coreValuesList,
                                ikigaiSummary = ikigaiText,
                                swotText = swotText,
                                pestleText = pestleText,
                                okrsText = okrsText,
                                bscText = bscText,
                                bomList = bomText,
                                woopPlanB = woopText
                            )
                        )
                    },
                    border = BorderStroke(1.dp, EmeraldSuccess),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_compass_btn")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حفظ البوصلة سحابياً", color = EmeraldSuccess)
                }
            }
        }

        // Streaming High-Thinking / Search Grounded Output + One-Tap Adopt into Compass
        if (compassAiState !is AiTaskState.Idle) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiResultPanel(
                        state = compassAiState,
                        onSpeak = { audioController.speakCalmText(it) },
                        onDismiss = { viewModel.clearCompassAi() }
                    )
                    if (compassAiState is AiTaskState.Success) {
                        Button(
                            onClick = {
                                val text = compassAiState.text.take(2500)
                                val isPestle = text.contains("PESTLE", ignoreCase = true) ||
                                    text.contains("الاقتصادية") && text.contains("التقنية") && !text.contains("OKR", ignoreCase = true)
                                if (isPestle) {
                                    pestleText = text
                                } else {
                                    okrsText = text
                                }
                                viewModel.saveCompass(
                                    data.compass.copy(
                                        coreValues = coreValuesList,
                                        ikigaiSummary = ikigaiText,
                                        swotText = swotText,
                                        pestleText = if (isPestle) text else pestleText,
                                        okrsText = if (isPestle) okrsText else text,
                                        bscText = bscText,
                                        bomList = bomText,
                                        woopPlanB = woopText
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = NavyDeep),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("adopt_compass_ai_btn")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("اعتماد المخرجات داخل البوصلة وحفظها")
                        }
                    }
                }
            }
        }

        // 2. Vision Board Studio — High-Quality Image Generation (1K/2K/4K + 8 Aspect Ratios) & Motion Storyboard
        item {
            JubaCard(highlightBorder = true, accentColor = CyanElectric) {
                SectionHeader("استوديو وثيقة الهدف البصرية (Vision Board)", "1K / 2K / 4K")
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "حوّل هدف الـ 90 يوماً إلى لوحة رؤية فنية عالية الدقة بنظام ألوان جوبا (Blue-Cyan Duotone) مع تحكم كامل في المقاس والأبعاد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = visionPrompt,
                    onValueChange = { visionPrompt = it },
                    label = { Text("وصف مشهد الهدف البصري") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vision_prompt_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanElectric,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text("الدقة (Image Size):", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VisionImageSize.entries.forEach { sizeOption ->
                        FilterChip(
                            selected = selectedSize == sizeOption,
                            onClick = { selectedSize = sizeOption },
                            label = { Text(sizeOption.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanElectric.copy(alpha = 0.22f),
                                selectedLabelColor = CyanElectric
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("نسبة الأبعاد (Aspect Ratio):", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VisionAspectRatio.entries) { ratio ->
                        FilterChip(
                            selected = selectedRatio == ratio,
                            onClick = { selectedRatio = ratio },
                            label = { Text(ratio.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanMint.copy(alpha = 0.22f),
                                selectedLabelColor = CyanMint
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("تطبيق فلتر جوبا (Blue-Cyan Duotone)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Switch(checked = duotoneStyle, onCheckedChange = { duotoneStyle = it })
                }

                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        viewModel.generateVisionArtwork(visionPrompt, selectedRatio, selectedSize, duotoneStyle)
                    },
                    enabled = visionImageState !is VisionImageState.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("generate_vision_image_btn")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("توليد لوحة الرؤية (${selectedRatio.label} • ${selectedSize.label})")
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (val state = visionImageState) {
                    VisionImageState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = CyanElectric, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("جاري توليد اللوحة البصرية (قد يستغرق 30–60 ثانية)...", style = MaterialTheme.typography.bodySmall, color = CyanMint)
                        }
                    }
                    is VisionImageState.Success -> {
                        Image(
                            bitmap = state.bitmap.asImageBitmap(),
                            contentDescription = "لوحة رؤية جوبا المولّدة",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }
                    is VisionImageState.Error -> {
                        Text(state.message, color = RedCritical, style = MaterialTheme.typography.bodySmall)
                    }
                    VisionImageState.Idle -> Unit
                }

                Spacer(modifier = Modifier.height(14.dp))
                SectionHeader("تحريك الصورة / نص الهدف إلى سيناريو فيديو", motionAspect, CyanMint)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("16:9", "9:16").forEach { r ->
                        FilterChip(
                            selected = motionAspect == r,
                            onClick = { motionAspect = r },
                            label = { Text(if (r == "16:9") "16:9 أفقي" else "9:16 طولي") }
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            motionPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        border = BorderStroke(1.dp, NavyOutline),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (pickedMotionBitmap != null) "تم اختيار صورة ✓" else "ارفع صورة", color = CyanMint)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val bmp = pickedMotionBitmap ?: (visionImageState as? VisionImageState.Success)?.bitmap
                        viewModel.generateVisionMotionStoryboard(visionPrompt, motionAspect, bmp)
                    },
                    border = BorderStroke(1.dp, CyanElectric),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("generate_motion_storyboard_btn")
                ) {
                    Icon(Icons.Filled.Movie, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إنشاء مخطط فيديو تحفيزي ($motionAspect)", color = CyanElectric)
                }

                if (storyboardState !is AiTaskState.Idle) {
                    Spacer(modifier = Modifier.height(10.dp))
                    AiResultPanel(
                        state = storyboardState,
                        onSpeak = { audioController.speakCalmText(it) },
                        onDismiss = {}
                    )
                }
            }
        }
    }
}
