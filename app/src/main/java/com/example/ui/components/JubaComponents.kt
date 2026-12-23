package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.attemptAutoSignIn
import com.example.core.onGoogleSignInClicked
import com.example.data.model.DomainWheelScore
import com.example.data.model.LifeDomain
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.CyanMint
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JubaBrandStyle
import com.example.ui.theme.JubaMonoStyle
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyOutline
import com.example.ui.theme.NavySurface
import com.example.ui.theme.RedCritical
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPure
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiTaskState
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun JubaTopBar(
    subtitleAr: String,
    onOpenCoach: () -> Unit,
    onOpenSystemMap: () -> Unit
) {
    Surface(
        color = NavyDeep.copy(alpha = 0.96f),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NavySurface)
                        .border(1.5.dp, CyanElectric.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "{J}",
                        style = JubaMonoStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        color = CyanElectric
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "<JUBA/>",
                        style = JubaBrandStyle.copy(fontSize = 17.sp),
                        color = TextPure
                    )
                    Text(
                        text = subtitleAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = CyanMint
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenCoach,
                    modifier = Modifier.testTag("open_ai_coach_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Psychology,
                        contentDescription = stringResource(R.string.cd_open_ai_coach),
                        tint = CyanElectric,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(
                    onClick = onOpenSystemMap,
                    modifier = Modifier.testTag("open_integrations_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Hub,
                        contentDescription = stringResource(R.string.cd_open_settings),
                        tint = TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun JubaCard(
    modifier: Modifier = Modifier,
    highlightBorder: Boolean = false,
    accentColor: Color = CyanElectric,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(
            width = if (highlightBorder) 1.5.dp else 1.dp,
            color = if (highlightBorder) accentColor.copy(alpha = 0.7f) else NavyOutline
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    badge: String? = null,
    accent: Color = CyanElectric
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPure
        )
        if (!badge.isNullOrBlank()) {
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun AiResultPanel(
    state: AiTaskState,
    onSpeak: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = state !is AiTaskState.Idle, modifier = modifier) {
        JubaCard(
            highlightBorder = true,
            accentColor = if (state is AiTaskState.Error) RedCritical else CyanElectric
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = if (state is AiTaskState.Error) RedCritical else CyanElectric,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (state) {
                            is AiTaskState.Loading -> state.label
                            is AiTaskState.Streaming -> "ذكاء جوبا يكتب الآن..."
                            is AiTaskState.Success -> "مخرجات ذكاء جوبا"
                            is AiTaskState.Error -> "تعذر تنفيذ الطلب"
                            AiTaskState.Idle -> ""
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (state is AiTaskState.Error) RedCritical else CyanMint
                    )
                }

                Row {
                    if (state is AiTaskState.Success) {
                        IconButton(
                            onClick = { onSpeak(state.text) },
                            modifier = Modifier.testTag("speak_ai_result_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = stringResource(R.string.cd_speak_text),
                                tint = CyanMint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("dismiss_ai_result_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "إغلاق",
                            tint = TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (state) {
                is AiTaskState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = CyanElectric,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "جاري المعالجة الآمنة عبر Firebase AI Logic...",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                is AiTaskState.Streaming -> {
                    Text(
                        text = state.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPure
                    )
                }
                is AiTaskState.Success -> {
                    Text(
                        text = state.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPure
                    )
                }
                is AiTaskState.Error -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = RedCritical
                    )
                }
                AiTaskState.Idle -> Unit
            }
        }
    }
}

@Composable
fun InteractiveLifeWheelCanvas(
    scores: List<DomainWheelScore>,
    selectedDomain: LifeDomain?,
    onSelectDomain: (LifeDomain) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeScores = if (scores.size == 8) scores else LifeDomain.entries.map {
        DomainWheelScore(it, 5f, "وسيط", false, 0)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(270.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(240.dp)
                .testTag("life_wheel_canvas")
                .pointerInput(safeScores) {
                    detectTapGestures { offset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0
                        if (angle < 0) angle += 360.0
                        val slice = ((angle + 22.5) / 45.0).toInt() % 8
                        onSelectDomain(safeScores[slice].domain)
                    }
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.44f

            // Concentric guide rings (2, 4, 6, 8, 10)
            for (step in 1..5) {
                val r = maxR * (step / 5f)
                drawCircle(
                    color = NavyOutline.copy(alpha = 0.65f),
                    radius = r,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Spokes & Polygon
            val polyPath = Path()
            safeScores.forEachIndexed { idx, item ->
                val angleRad = ((-90.0 + idx * 45.0) * PI / 180.0)
                val endX = center.x + (maxR * cos(angleRad)).toFloat()
                val endY = center.y + (maxR * sin(angleRad)).toFloat()
                val isSelected = selectedDomain == item.domain

                drawLine(
                    color = if (item.isFocusSeason) CyanElectric.copy(alpha = 0.45f) else NavyOutline,
                    start = center,
                    end = Offset(endX, endY),
                    strokeWidth = if (isSelected) 2.5.dp.toPx() else 1.dp.toPx()
                )

                val valueR = maxR * (item.score / 10f).coerceIn(0.12f, 1f)
                val px = center.x + (valueR * cos(angleRad)).toFloat()
                val py = center.y + (valueR * sin(angleRad)).toFloat()

                if (idx == 0) polyPath.moveTo(px, py) else polyPath.lineTo(px, py)
            }
            polyPath.close()

            drawPath(
                path = polyPath,
                brush = Brush.radialGradient(
                    colors = listOf(CyanElectric.copy(alpha = 0.38f), EmeraldSuccess.copy(alpha = 0.14f)),
                    center = center,
                    radius = maxR
                )
            )
            drawPath(
                path = polyPath,
                color = CyanElectric,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Draw nodes
            safeScores.forEachIndexed { idx, item ->
                val angleRad = ((-90.0 + idx * 45.0) * PI / 180.0)
                val valueR = maxR * (item.score / 10f).coerceIn(0.12f, 1f)
                val px = center.x + (valueR * cos(angleRad)).toFloat()
                val py = center.y + (valueR * sin(angleRad)).toFloat()
                val nodeColor = when {
                    selectedDomain == item.domain -> TextPure
                    item.isFocusSeason -> CyanElectric
                    else -> EmeraldSuccess
                }
                drawCircle(
                    color = NavyDeep,
                    radius = 6.dp.toPx(),
                    center = Offset(px, py)
                )
                drawCircle(
                    color = nodeColor,
                    radius = if (selectedDomain == item.domain) 5.5.dp.toPx() else 4.dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }
    }
}

@Composable
fun JubaAuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { /* Wait for interactive Google button */ },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyDeep)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_juba_hero_bg_1797988264218),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.42f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            NavyDeep.copy(alpha = 0.55f),
                            NavyDeep.copy(alpha = 0.88f),
                            NavyDeep
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(NavySurface)
                        .border(2.dp, CyanElectric, RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "{J}",
                        style = JubaMonoStyle.copy(fontSize = 36.sp, fontWeight = FontWeight.Bold),
                        color = CyanElectric
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "<JUBA/>",
                    style = JubaBrandStyle.copy(fontSize = 30.sp),
                    color = TextPure
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "OS 2.1 • عجلة الحياة",
                    style = JubaMonoStyle.copy(fontSize = 13.sp),
                    color = CyanMint
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = stringResource(R.string.auth_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPure,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.auth_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (errorMessage != null) {
                    Surface(
                        color = RedCritical.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RedCritical.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            color = RedCritical,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanElectric,
                        contentColor = NavyDeep
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = NavyDeep,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.sign_in_google),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = stringResource(R.string.brand_signature),
                    style = JubaMonoStyle.copy(fontSize = 11.sp),
                    color = TextMuted
                )
            }
        }
    }
}
