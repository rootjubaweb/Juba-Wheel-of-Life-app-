package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.AudioAndMediaController
import com.example.data.ai.JubaCoachRole
import com.example.data.model.JubaIntegrationCatalog
import com.example.ui.components.JubaCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.CyanMint
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JubaMonoStyle
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavySurface
import com.example.ui.theme.RedCritical
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPure
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.CoachMessage
import com.example.ui.viewmodel.JubaOsViewModel

@Composable
fun JubaCoachOverlay(
    role: JubaCoachRole,
    messages: List<CoachMessage>,
    streaming: Boolean,
    audioController: AudioAndMediaController,
    viewModel: JubaOsViewModel,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var voiceRecording by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceRecording = audioController.startRecording()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyDeep)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("juba_coach_overlay")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("close_coach_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = CyanElectric)
            }
            Column {
                Text("مدرب جوبا التفاعلي والمحادثة الصوتية", style = MaterialTheme.typography.titleMedium, color = TextPure)
                Text(role.subtitleAr, style = MaterialTheme.typography.bodySmall, color = CyanMint)
            }
        }

        // Specialist Roles Selector
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(JubaCoachRole.entries) { r ->
                FilterChip(
                    selected = role == r,
                    onClick = { viewModel.selectCoachRole(r) },
                    label = { Text(r.titleAr, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanElectric.copy(alpha = 0.22f),
                        selectedLabelColor = CyanElectric
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Scrollable Thread
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (msg.fromUser) CyanElectric.copy(alpha = 0.18f) else NavySurface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.dp,
                            if (msg.fromUser) CyanElectric.copy(alpha = 0.5f) else NavyOutline
                        ),
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPure
                            )
                            if (!msg.fromUser && msg.text != "...") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(onClick = { audioController.speakCalmText(msg.text) }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = stringResource(R.string.cd_speak_text),
                                            tint = CyanMint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Input Bar + Real Voice Conversation Mic Toggle
        Surface(color = NavySurface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (voiceRecording) {
                            voiceRecording = false
                            val bytes = audioController.stopRecordingAndGetBytes()
                            if (bytes != null && bytes.isNotEmpty()) {
                                viewModel.sendVoiceCompanionTurn(bytes) { reply ->
                                    audioController.speakCalmText(reply)
                                }
                            }
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                voiceRecording = audioController.startRecording()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    modifier = Modifier.testTag("coach_voice_mic_btn")
                ) {
                    Icon(
                        imageVector = if (voiceRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = stringResource(R.string.cd_voice_capture),
                        tint = if (voiceRecording) RedCritical else CyanMint,
                        modifier = Modifier.size(24.dp)
                    )
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = {
                        Text(
                            if (voiceRecording) "جاري الاستماع... اضغط إيقاف للرد الصوتي" else "اكتب لمدرب جوبا أو اضغط الميكروفون...",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("coach_chat_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanElectric,
                        unfocusedBorderColor = NavyOutline,
                        focusedTextColor = TextPure,
                        unfocusedTextColor = TextPure
                    )
                )

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = {
                        if (input.isNotBlank() && !streaming) {
                            viewModel.sendCoachMessage(input)
                            input = ""
                        }
                    },
                    enabled = !streaming,
                    modifier = Modifier.testTag("coach_send_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "إرسال",
                        tint = CyanElectric,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun IntegrationsArchitectureOverlay(
    userEmail: String?,
    onSignOut: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyDeep)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("integrations_overlay")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("close_integrations_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = CyanElectric)
            }
            Column {
                Text("خريطة ترشيح التكاملات في JUBA OS 2.1", style = MaterialTheme.typography.titleMedium, color = TextPure)
                Text("كل تكامل في مكانه الصحيح داخل الطبقات السبع", style = MaterialTheme.typography.bodySmall, color = CyanMint)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                JubaCard(highlightBorder = true, accentColor = CyanElectric) {
                    SectionHeader("الحساب السحابي والمزامنة", "Firebase Auth + Firestore")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = userEmail ?: "متصل عبر Google Sign-In",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        border = BorderStroke(1.dp, RedCritical.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = RedCritical, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.sign_out), color = RedCritical)
                    }
                }
            }

            items(JubaIntegrationCatalog.placements) { item ->
                Surface(
                    color = NavySurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NavyOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item.titleAr, style = MaterialTheme.typography.titleSmall, color = CyanElectric, modifier = Modifier.weight(1f))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(item.activeStatus, style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${item.layerAr} • ${item.capabilityEn}", style = JubaMonoStyle.copy(fontSize = 11.sp), color = CyanMint)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(item.whereInJubaAr, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.brand_signature),
                    style = JubaMonoStyle.copy(fontSize = 12.sp),
                    color = TextMuted,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
    }
}
