package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.AudioAndMediaController
import com.example.ui.components.AiResultPanel
import com.example.ui.components.JubaCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.CyanMint
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JubaMonoStyle
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPure
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.JubaDashboardData
import com.example.ui.viewmodel.JubaOsViewModel
import kotlinx.coroutines.delay

@Composable
fun SosScreen(
    data: JubaDashboardData,
    aiState: AiTaskState,
    audioController: AudioAndMediaController,
    viewModel: JubaOsViewModel,
    onOpenVoiceCoach: () -> Unit
) {
    var step by remember { mutableIntStateOf(1) } // Calm 1-step-at-a-time: 1 Hawkins -> 2 ABCDE/ACT -> 3 Breathing/Du'a + OODA
    var hawkins by remember(data.profile.hawkinsLevel) { mutableFloatStateOf(data.profile.hawkinsLevel.toFloat()) }
    var triggerInput by remember { mutableStateOf("") }
    var breathingActive by remember { mutableStateOf(false) }
    var breathSecondsLeft by remember { mutableIntStateOf(120) }

    LaunchedEffect(breathingActive) {
        if (breathingActive) {
            while (breathSecondsLeft > 0 && breathingActive) {
                delay(1000L)
                breathSecondsLeft -= 1
            }
            breathingActive = false
        }
    }

    val hawkinsLabel = when {
        hawkins < 100 -> "حزن / خوف شديد — ترفّق بنفسك الآن"
        hawkins < 200 -> "توتر / ضغط — اقتربت من نقطة التحول (200)"
        hawkins < 350 -> "شجاعة وحياد — نقطة التحول الإيجابية"
        else -> "قبول وسلام ووضوح ذهني"
    }

    val infiniteTransition = rememberInfiniteTransition(label = "breath_circle")
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_scale"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sos_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Serene Sanctuary Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, CyanMint.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_juba_sos_calm_1797988263243),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(NavyDeep.copy(alpha = 0.35f), NavyDeep.copy(alpha = 0.85f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text("بروتوكول الطوارئ الهادئ (SOS)", style = MaterialTheme.typography.titleLarge, color = TextPure)
                    Text("لا عقاب ولا جلد ذات — خطوة واحدة هادئة الآن ($step / 3)", style = MaterialTheme.typography.bodySmall, color = CyanMint)
                }
            }
        }

        // Step Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1 to "1. هاوكنز", 2 to "2. ACT/ABCDE", 3 to "3. تنفس وOODA").forEach { (idx, label) ->
                    OutlinedButton(
                        onClick = { step = idx },
                        border = BorderStroke(1.dp, if (step == idx) CyanElectric else NavyOutline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(label, color = if (step == idx) CyanElectric else TextMuted, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Active Step Content
        item {
            when (step) {
                1 -> {
                    JubaCard(highlightBorder = true, accentColor = CyanMint) {
                        SectionHeader("الخطوة 1: قياس سلم الوعي لهاوكنز", "نقطة التحول 200")
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "${hawkins.toInt()}",
                            style = MaterialTheme.typography.displayLarge,
                            color = if (hawkins >= 200) EmeraldSuccess else AmberAlert,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = hawkinsLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextSecondary,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Slider(
                            value = hawkins,
                            onValueChange = { hawkins = it },
                            valueRange = 20f..600f,
                            colors = SliderDefaults.colors(thumbColor = CyanMint, activeTrackColor = CyanMint)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                viewModel.updateWellbeing(
                                    data.profile.permaP, data.profile.permaE, data.profile.permaR,
                                    data.profile.permaM, data.profile.permaA, hawkins.toLong()
                                )
                                step = 2
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("sos_step1_next_btn")
                        ) {
                            Text("حفظ والانتقال لتفنيد الفكرة (ACT / ABCDE)")
                        }
                    }
                }

                2 -> {
                    JubaCard(highlightBorder = true, accentColor = CyanElectric) {
                        SectionHeader("الخطوة 2: تفنيد ABCDE والقبول ACT", "صوت هادئ TTS")
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = triggerInput,
                            onValueChange = { triggerInput = it },
                            label = { Text("ما المحفز أو الفكرة التي تضغط عليك الآن؟") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sos_trigger_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanElectric,
                                unfocusedBorderColor = NavyOutline,
                                focusedTextColor = TextPure,
                                unfocusedTextColor = TextPure
                            )
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                if (triggerInput.isNotBlank()) {
                                    viewModel.runSosAbcdeSupport(hawkins.toInt(), triggerInput) { reply ->
                                        audioController.speakCalmText(reply)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("sos_abcde_submit_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تفنيد هادئ + استماع صوتي (TTS)")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { step = 3 },
                            border = BorderStroke(1.dp, CyanMint),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("الانتقال لتمرين التنفس والدعاء (دقيقتان)", color = CyanMint)
                        }
                    }
                }

                else -> {
                    JubaCard(highlightBorder = true, accentColor = EmeraldSuccess) {
                        SectionHeader("الخطوة 3: إنصات وتنفس لدقيقتين + حلقة OODA", String.format("%02d:%02d", breathSecondsLeft / 60, breathSecondsLeft % 60), EmeraldSuccess)
                        Spacer(modifier = Modifier.height(14.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val circleDp = (130 * if (breathingActive) breathScale else 0.85f).dp
                            Box(
                                modifier = Modifier
                                    .size(circleDp)
                                    .clip(CircleShape)
                                    .background(CyanMint.copy(alpha = 0.18f))
                                    .border(2.dp, CyanMint, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (breathingActive) "شهيق 4 • حبس 4 • زفير 6" else "جاهز للسكون",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextPure,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "«اللهم إني أعوذ بك من الهم والحزن، وأسألك السكينة والرشاد في الخطوة القادمة.»",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CyanMint,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (breathingActive) {
                                        breathingActive = false
                                        audioController.stopSpeaking()
                                    } else {
                                        breathSecondsLeft = 120
                                        breathingActive = true
                                        audioController.speakCalmText(
                                            "خذ نفساً عميقاً وهادئاً لمدة أربع ثوانٍ، ثم احبسه برفق أربع ثوانٍ، وأخرجه ببطء في ست ثوانٍ. أنت في أمان، وهذه اللحظة ستمر بسلام."
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (breathingActive) AmberAlert else EmeraldSuccess,
                                    contentColor = NavyDeep
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("sos_breathing_toggle_btn")
                            ) {
                                Icon(Icons.Filled.SelfImprovement, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (breathingActive) "إيقاف التمرين" else "ابدأ التنفس الصوتي")
                            }

                            OutlinedButton(
                                onClick = onOpenVoiceCoach,
                                border = BorderStroke(1.dp, CyanElectric),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("sos_support_btn")
                            ) {
                                Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("طلب دعم صوتي", color = CyanElectric)
                            }
                        }
                    }
                }
            }
        }

        if (aiState !is AiTaskState.Idle) {
            item {
                AiResultPanel(
                    state = aiState,
                    onSpeak = { audioController.speakCalmText(it) },
                    onDismiss = { viewModel.clearGeneralAi() }
                )
            }
        }
    }
}
