package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocationHelper
import com.example.data.model.LifeDomain
import com.example.data.model.WalletKind
import com.example.data.remote.GoogleBookItem
import com.example.data.remote.SpiritualApiClient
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
import com.example.ui.viewmodel.JubaDashboardData
import com.example.ui.viewmodel.JubaOsViewModel

@Composable
fun WealthEngineModule(
    data: JubaDashboardData,
    viewModel: JubaOsViewModel
) {
    val context = LocalContext.current
    var manualTitle by remember { mutableStateOf("") }
    var manualAmount by remember { mutableStateOf("") }
    var manualPlace by remember { mutableStateOf("") }
    var selectedKind by remember { mutableStateOf(WalletKind.SAVING) }
    var hexGoalAmount by remember { mutableStateOf("") }
    var hexFairExchange by remember { mutableStateOf("") }

    val income = data.transactions.filter { it.kind == WalletKind.INCOME.code }.sumOf { it.amount }
    val expense = data.transactions.filter { it.kind == WalletKind.EXPENSE.code }.sumOf { it.amount }
    val saved = data.transactions.filter {
        it.kind == WalletKind.SAVING.code || it.kind == WalletKind.INVESTMENT.code || it.kind == WalletKind.EMERGENCY.code
    }.sumOf { it.amount }

    SectionHeader("الأعمدة الستة والمحرك السداسي للثروة", "${data.transactions.size} حركة")
    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        MiniStat("الدخل", String.format("%.0f", income), EmeraldSuccess)
        MiniStat("الإنفاق", String.format("%.0f", expense), AmberAlert)
        MiniStat("ادخار/استثمار", String.format("%.0f", saved), CyanElectric)
    }

    Spacer(modifier = Modifier.height(12.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(WalletKind.entries) { kind ->
            FilterChip(
                selected = selectedKind == kind,
                onClick = { selectedKind = kind },
                label = { Text(kind.labelAr, style = MaterialTheme.typography.bodySmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CyanElectric.copy(alpha = 0.2f),
                    selectedLabelColor = CyanElectric
                )
            )
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = manualTitle,
            onValueChange = { manualTitle = it },
            placeholder = { Text("البند", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            modifier = Modifier.weight(1.3f),
            colors = jubaFieldColors()
        )
        OutlinedTextField(
            value = manualAmount,
            onValueChange = { manualAmount = it.filter { ch -> ch.isDigit() || ch == '.' } },
            placeholder = { Text("المبلغ", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            modifier = Modifier.weight(0.9f),
            colors = jubaFieldColors()
        )
    }
    Spacer(modifier = Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = manualPlace,
            onValueChange = { manualPlace = it },
            placeholder = { Text("المكان (لخريطة المصروفات — اختياري)", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            colors = jubaFieldColors()
        )
        Button(
            onClick = {
                val amt = manualAmount.toDoubleOrNull() ?: 0.0
                if (manualTitle.isNotBlank() && amt > 0.0) {
                    viewModel.addWalletEntry(
                        title = manualTitle,
                        amount = amt,
                        kind = selectedKind.code,
                        pillar = selectedKind.defaultPillar,
                        placeName = manualPlace
                    )
                    manualTitle = ""
                    manualAmount = ""
                    manualPlace = ""
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
            modifier = Modifier
                .height(50.dp)
                .testTag("manual_wallet_add_btn")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "إضافة حركة مالية")
        }
    }

    Spacer(modifier = Modifier.height(12.dp))
    if (data.transactions.isNotEmpty()) {
        data.transactions.take(5).forEach { tx ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tx.title, style = MaterialTheme.typography.bodyMedium, color = TextPure)
                    Text(
                        text = "${tx.pillar}${if (tx.placeName.isNotBlank()) " • ${tx.placeName}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
                if (tx.placeName.isNotBlank()) {
                    IconButton(
                        onClick = {
                            LocationHelper.openInGoogleMaps(context, 30.0444, 31.2357, tx.placeName)
                        }
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = "عرض المكان على الخريطة", tint = CyanMint, modifier = Modifier.size(18.dp))
                    }
                }
                Text(
                    text = String.format("%.1f", tx.amount),
                    style = JubaMonoStyle.copy(fontSize = 14.sp),
                    color = if (tx.kind == "EXPENSE") AmberAlert else EmeraldSuccess
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))
    SectionHeader("وثيقة المحرك السداسي للثروة", "مبلغ + مقايضة عادلة", EmeraldSuccess)
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(
        value = hexGoalAmount,
        onValueChange = { hexGoalAmount = it },
        placeholder = { Text("المبلغ المستهدف والموعد النهائي...", style = MaterialTheme.typography.bodySmall) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = jubaFieldColors()
    )
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(
        value = hexFairExchange,
        onValueChange = { hexFairExchange = it },
        placeholder = { Text("المقايضة العادلة (القيمة والمهارة التي ستقدمها مقابل الثروة)...", style = MaterialTheme.typography.bodySmall) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = jubaFieldColors()
    )
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedButton(
        onClick = {
            if (hexGoalAmount.isNotBlank()) {
                viewModel.addLifeLog(
                    kind = "VISION",
                    domain = LifeDomain.FINANCE.code,
                    title = "وثيقة المحرك السداسي للثروة",
                    detail = "الهدف والموعد: $hexGoalAmount | المقايضة العادلة: $hexFairExchange"
                )
                hexGoalAmount = ""
                hexFairExchange = ""
            }
        },
        border = BorderStroke(1.dp, EmeraldSuccess),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("save_wealth_hex_btn")
    ) {
        Text("توثيق وثيقة الثروة المكتوبة", color = EmeraldSuccess)
    }
}

@Composable
fun DeepLearningLibraryModule(
    books: List<GoogleBookItem>,
    booksLoading: Boolean,
    studyPrompt: String,
    onStudyPromptChange: (String) -> Unit,
    onPickStudyPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    viewModel: JubaOsViewModel
) {
    var bookQuery by remember { mutableStateOf("") }

    SectionHeader("محرك التعلم العميق و Google Books", "Layer 4 • فاينمان")
    Spacer(modifier = Modifier.height(8.dp))

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = bookQuery,
            onValueChange = { bookQuery = it },
            placeholder = { Text("ابحث عن كتاب في Google Books...", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .testTag("google_books_search_input"),
            colors = jubaFieldColors()
        )
        Button(
            onClick = { viewModel.searchGoogleBooks(bookQuery) },
            colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
            modifier = Modifier
                .height(50.dp)
                .testTag("google_books_search_btn")
        ) {
            if (booksLoading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = NavyDeep, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.Search, contentDescription = "بحث في مكتبة Google Books")
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
    books.take(4).forEach { book ->
        Surface(
            color = NavyElevated,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!book.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = book.thumbnailUrl,
                        contentDescription = book.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 48.dp, height = 66.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 66.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(NavyDeep),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, tint = CyanMint)
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(book.title, style = MaterialTheme.typography.titleSmall, color = TextPure, maxLines = 1)
                    Text(
                        text = "${book.authors}${if (book.pageCount > 0) " • ${book.pageCount} ص" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { viewModel.generateBookRecallDeck(book) },
                        border = BorderStroke(1.dp, CyanMint.copy(alpha = 0.7f)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CyanMint, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("بطاقات فاينمان والاسترجاع", color = CyanMint, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
    OutlinedTextField(
        value = studyPrompt,
        onValueChange = onStudyPromptChange,
        label = { Text("تعليمات التحليل البصري (صفحة كتاب أو فيديو)") },
        modifier = Modifier.fillMaxWidth(),
        colors = jubaFieldColors()
    )
    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onPickStudyPhoto,
            colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("analyze_book_photo_btn")
        ) {
            Icon(Icons.Filled.PhotoCamera, contentDescription = stringResource(R.string.cd_pick_image), modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("تحليل صورة")
        }
        OutlinedButton(
            onClick = onPickVideo,
            border = BorderStroke(1.dp, CyanMint),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("analyze_video_btn")
        ) {
            Icon(Icons.Filled.VideoLibrary, contentDescription = stringResource(R.string.cd_pick_video), tint = CyanMint, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("تحليل فيديو", color = CyanMint)
        }
    }
}

@Composable
fun WellbeingJohariEnergyModule(
    data: JubaDashboardData,
    viewModel: JubaOsViewModel
) {
    var phys by remember(data.profile.energyPhysical) { mutableFloatStateOf(data.profile.energyPhysical.toFloat()) }
    var emot by remember(data.profile.energyEmotional) { mutableFloatStateOf(data.profile.energyEmotional.toFloat()) }
    var ment by remember(data.profile.energyMental) { mutableFloatStateOf(data.profile.energyMental.toFloat()) }
    var spir by remember(data.profile.energySpiritual) { mutableFloatStateOf(data.profile.energySpiritual.toFloat()) }

    var pVal by remember(data.profile.permaP) { mutableFloatStateOf(data.profile.permaP.toFloat()) }
    var eVal by remember(data.profile.permaE) { mutableFloatStateOf(data.profile.permaE.toFloat()) }
    var rVal by remember(data.profile.permaR) { mutableFloatStateOf(data.profile.permaR.toFloat()) }
    var mVal by remember(data.profile.permaM) { mutableFloatStateOf(data.profile.permaM.toFloat()) }
    var aVal by remember(data.profile.permaA) { mutableFloatStateOf(data.profile.permaA.toFloat()) }

    var johariOpen by remember(data.profile.johariOpen) { mutableStateOf(data.profile.johariOpen) }
    var johariBlind by remember(data.profile.johariBlind) { mutableStateOf(data.profile.johariBlind) }
    var johariHidden by remember(data.profile.johariHidden) { mutableStateOf(data.profile.johariHidden) }
    var johariUnknown by remember(data.profile.johariUnknown) { mutableStateOf(data.profile.johariUnknown) }
    var boundaryNote by remember { mutableStateOf("") }

    SectionHeader("إدارة الطاقة الرباعية ومقياس PERMA", "Layer 1 & 6")
    Spacer(modifier = Modifier.height(8.dp))

    EnergySliderRow("جسدية", phys, CyanElectric) { phys = it }
    EnergySliderRow("عاطفية", emot, CyanMint) { emot = it }
    EnergySliderRow("ذهنية", ment, EmeraldSuccess) { ment = it }
    EnergySliderRow("روحية", spir, AmberAlert) { spir = it }

    Spacer(modifier = Modifier.height(6.dp))
    Text("مقياس الرفاه PERMA (0–10):", style = MaterialTheme.typography.titleSmall, color = CyanMint)
    PermaRow("مشاعر إيجابية (P)", pVal) { pVal = it }
    PermaRow("اندماج وتدفق (E)", eVal) { eVal = it }
    PermaRow("علاقات صحية (R)", rVal) { rVal = it }
    PermaRow("معنى ورسالة (M)", mVal) { mVal = it }
    PermaRow("إنجاز وكفاءة (A)", aVal) { aVal = it }

    Spacer(modifier = Modifier.height(8.dp))
    Text("نافذة جوهاري الرباعية:", style = MaterialTheme.typography.titleSmall, color = CyanElectric)
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(value = johariOpen, onValueChange = { johariOpen = it }, label = { Text("المنطقة المفتوحة") }, modifier = Modifier.fillMaxWidth(), colors = jubaFieldColors())
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(value = johariBlind, onValueChange = { johariBlind = it }, label = { Text("المنطقة العمياء") }, modifier = Modifier.fillMaxWidth(), colors = jubaFieldColors())
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(value = johariHidden, onValueChange = { johariHidden = it }, label = { Text("المنطقة المخفية (القناع)") }, modifier = Modifier.fillMaxWidth(), colors = jubaFieldColors())
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(value = johariUnknown, onValueChange = { johariUnknown = it }, label = { Text("المنطقة المجهولة (الإمكانات)") }, modifier = Modifier.fillMaxWidth(), colors = jubaFieldColors())

    Spacer(modifier = Modifier.height(10.dp))
    Button(
        onClick = {
            viewModel.updateEnergy(phys.toLong(), emot.toLong(), ment.toLong(), spir.toLong())
            viewModel.updateWellbeing(
                pVal.toLong(), eVal.toLong(), rVal.toLong(), mVal.toLong(), aVal.toLong(), data.profile.hawkinsLevel
            )
            viewModel.updateJohari(johariOpen, johariBlind, johariHidden, johariUnknown)
        },
        colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = NavyDeep),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("save_wellbeing_johari_btn")
    ) {
        Text("حفظ الطاقة وPERMA ونافذة جوهاري")
    }

    Spacer(modifier = Modifier.height(12.dp))
    SectionHeader("مرآة العلاقات والحدود الصحية", "Layer 1")
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(
        value = boundaryNote,
        onValueChange = { boundaryNote = it },
        placeholder = { Text("حدّ صحي تلتزم به اليوم لحماية سلامك النفسي وعلاقاتك...", style = MaterialTheme.typography.bodySmall) },
        modifier = Modifier.fillMaxWidth(),
        colors = jubaFieldColors()
    )
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedButton(
        onClick = {
            if (boundaryNote.isNotBlank()) {
                viewModel.addLifeLog(
                    kind = "CLOSING",
                    domain = LifeDomain.FAMILY.code,
                    title = "حد صحي / مرآة العلاقات",
                    detail = boundaryNote
                )
                boundaryNote = ""
            }
        },
        border = BorderStroke(1.dp, CyanMint),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Text("توثيق الحد الصحي في السجل", color = CyanMint)
    }
}

@Composable
fun TimeAuditAndSpiritualModule(
    data: JubaDashboardData,
    viewModel: JubaOsViewModel
) {
    var auditCategory by remember { mutableStateOf("عمل عميق (تدفق)") }
    var auditMinutes by remember { mutableFloatStateOf(45f) }
    var auditNote by remember { mutableStateOf("") }

    SectionHeader("رادار التدقيق الزمني (Time Audit)", "كشف الساعات المتسربة", AmberAlert)
    Spacer(modifier = Modifier.height(8.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("عمل عميق (تدفق)", "تشتت / شاشات (تسرّب)", "صيانة وروتين", "استشفاء وعائلة").forEach { cat ->
            item {
                FilterChip(
                    selected = auditCategory == cat,
                    onClick = { auditCategory = cat },
                    label = { Text(cat, style = MaterialTheme.typography.bodySmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (cat.contains("تسرّب")) AmberAlert.copy(alpha = 0.22f) else CyanElectric.copy(alpha = 0.2f),
                        selectedLabelColor = if (cat.contains("تسرّب")) AmberAlert else CyanElectric
                    )
                )
            }
        }
    }
    Text("المدة المسجلة: ${auditMinutes.toInt()} دقيقة", style = JubaMonoStyle.copy(fontSize = 13.sp), color = CyanMint)
    Slider(
        value = auditMinutes,
        onValueChange = { auditMinutes = it },
        valueRange = 15f..120f,
        steps = 6,
        colors = SliderDefaults.colors(thumbColor = AmberAlert, activeTrackColor = AmberAlert)
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = auditNote,
            onValueChange = { auditNote = it },
            placeholder = { Text("ماذا فعلت في هذه الكتلة الزمنية؟", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            colors = jubaFieldColors()
        )
        Button(
            onClick = {
                viewModel.addLifeLog(
                    kind = "STUDY",
                    domain = if (auditCategory.contains("استشفاء")) LifeDomain.LEISURE.code else LifeDomain.CAREER.code,
                    title = "رادار الوقت (${auditMinutes.toInt()} د): $auditCategory",
                    detail = auditNote.ifBlank { auditCategory }
                )
                auditNote = ""
            },
            colors = ButtonDefaults.buttonColors(containerColor = AmberAlert, contentColor = NavyDeep),
            modifier = Modifier
                .height(50.dp)
                .testTag("log_time_audit_btn")
        ) {
            Icon(Icons.Filled.Timer, contentDescription = "تسجيل كتلة رادار الوقت")
        }
    }

    Spacer(modifier = Modifier.height(14.dp))
    SectionHeader("الورد القرآني وأذكار المسلم", "صفحة ${data.profile.quranPage}/604", EmeraldSuccess)
    Spacer(modifier = Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "مجموع الأذكار: ${data.profile.adhkarCount}",
            style = JubaMonoStyle.copy(fontSize = 15.sp),
            color = EmeraldSuccess
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { viewModel.updateQuranPage(data.profile.quranPage + 1L) },
                border = BorderStroke(1.dp, CyanMint),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Filled.MenuBook, contentDescription = null, tint = CyanMint, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("+1 صفحة", color = CyanMint)
            }
            Button(
                onClick = { viewModel.incrementAdhkar(1L) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = NavyDeep),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("adhkar_increment_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "زيادة عداد الذكر", modifier = Modifier.size(18.dp))
                Text("ذكر")
            }
        }
    }
    Spacer(modifier = Modifier.height(10.dp))
    SpiritualApiClient.morningEveningAdhkar.forEach { (dhikr, repeat) ->
        Surface(
            color = NavyElevated,
            shape = RoundedCornerShape(12.dp),
            onClick = { viewModel.incrementAdhkar(1L) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(dhikr, style = MaterialTheme.typography.bodySmall, color = TextPure, modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(8.dp))
                Text("×$repeat", style = JubaMonoStyle.copy(fontSize = 12.sp), color = CyanElectric)
            }
        }
    }
}

@Composable
private fun EnergySliderRow(
    label: String,
    value: Float,
    color: androidx.compose.ui.graphics.Color,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("$label ${value.toInt()}%", style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.width(88.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..100f,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color)
        )
    }
}

@Composable
private fun PermaRow(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("$label: ${value.toInt()}", style = MaterialTheme.typography.bodySmall, color = TextMuted, modifier = Modifier.width(125.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..10f,
            steps = 9,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = CyanMint, activeTrackColor = CyanMint)
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = JubaMonoStyle.copy(fontSize = 17.sp), color = color)
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextMuted)
    }
}

@Composable
private fun jubaFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CyanElectric,
    unfocusedBorderColor = NavyOutline,
    focusedTextColor = TextPure,
    unfocusedTextColor = TextPure
)
