package id.its.mia.feature.attendance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.its.mia.core.database.entity.ClassMeetingEntity
import id.its.mia.core.designsystem.ExpressiveSectionHeader
import id.its.mia.core.designsystem.ExpressiveShimmerCard
import id.its.mia.core.designsystem.HeroGradientCard
import id.its.mia.core.designsystem.OfflineStatusChip
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassDetailScreen(
    idKelas: String,
    onBackClick: () -> Unit,
    viewModel: AttendanceDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(idKelas) {
        viewModel.load(idKelas)
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Text(
                        text = state.activeClass?.namaMk ?: "Detail Kelas",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh(idKelas) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (state.isOffline) {
                    item {
                        OfflineStatusChip(lastSyncedLabel = "data cache")
                    }
                }

                item {
                    SummaryRingCard(summary = state.summary)
                }

                if (state.lecturers.isNotEmpty()) {
                    item {
                        LecturersCard(lecturers = state.lecturers)
                    }
                }

                item {
                    ExpressiveSectionHeader(title = "Riwayat Tatap Muka")
                }

                if (state.meetings.isEmpty() && state.isRefreshing) {
                    items(3) {
                        ExpressiveShimmerCard(height = 96.dp)
                    }
                } else if (state.meetings.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Text(
                                text = "Belum ada riwayat pertemuan untuk kelas ini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    items(state.meetings, key = { it.idTatapMuka }) { meeting ->
                        MeetingItemCard(meeting = meeting)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRingCard(summary: AttendanceSummary) {
    val onHero = androidx.compose.ui.graphics.Color.White
    val targetProgress = ((summary.hadirPercentage ?: 0f) / 100f).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 700),
        label = "attendanceRing",
    )

    HeroGradientCard {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                val pctText = summary.hadirPercentage?.let { String.format(Locale.US, "%.0f%%", it) } ?: "—"
                val ringDescription = "Kehadiran $pctText dari ${summary.recordedTotal} pertemuan tercatat"
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .semantics { contentDescription = ringDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 20f
                        drawArc(
                            color = onHero.copy(alpha = 0.22f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = onHero,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                    Text(
                        text = summary.hadirPercentage?.let { String.format(Locale.US, "%.0f%%", it) } ?: "—",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = onHero,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ringkasan Kehadiran",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = onHero,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${summary.recordedTotal} pertemuan tercatat",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onHero.copy(alpha = 0.85f),
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CountChip(label = "Hadir", count = summary.hadirCount, modifier = Modifier.weight(1f))
                CountChip(label = "Izin/Sakit", count = summary.izinSakitCount, modifier = Modifier.weight(1f))
                CountChip(label = "Alpa/Lain", count = summary.alpaOtherCount, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CountChip(label: String, count: Int, modifier: Modifier = Modifier) {
    val onHero = androidx.compose.ui.graphics.Color.White
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = onHero.copy(alpha = 0.14f),
        contentColor = onHero,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = onHero.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun MeetingItemCard(meeting: ClassMeetingEntity) {
    var expanded by remember(meeting.idTatapMuka) { mutableStateOf(false) }

    val rawStatus = meeting.jenisHadir?.takeIf(String::isNotBlank)
        ?: meeting.status?.takeIf(String::isNotBlank)
        ?: "Belum tercatat"
    val (statusLabel, badgeBg, badgeFg) = when (rawStatus.trim().lowercase()) {
        "h", "hadir", "present" -> Triple(
            "Hadir",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )
        "i", "izin", "excused" -> Triple(
            "Izin",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        "s", "sakit", "sick" -> Triple(
            "Sakit",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        "a", "alpa", "absen" -> Triple(
            "Alpa",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )
        else -> Triple(
            rawStatus,
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Card(
        onClick = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Pertemuan ${meeting.pertemuanKe}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = badgeBg,
                        contentColor = badgeFg,
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Tutup detail" else "Lihat detail",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            val dateLine = listOfNotNull(meeting.hari, meeting.tanggal).joinToString(", ")
            if (dateLine.isNotEmpty()) {
                Text(
                    text = dateLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            meeting.topikKuliah?.takeIf(String::isNotBlank)?.let { topik ->
                Text(
                    text = topik,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            val meta = listOfNotNull(
                meeting.via?.takeIf(String::isNotBlank)?.let { formatViaShort(it) },
                meeting.jamCatat?.takeIf(String::isNotBlank)?.let { "Dicatat ${formatShortTime(it)}" },
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(2.dp))
                    meeting.status?.takeIf(String::isNotBlank)?.let {
                        MeetingDetailRow("Status Sesi", it.replaceFirstChar(Char::uppercase))
                    }
                    meeting.jenisHadir?.takeIf(String::isNotBlank)?.let {
                        MeetingDetailRow("Kehadiran", "$statusLabel ($it)")
                    }
                    meeting.jenisHadirTm?.takeIf(String::isNotBlank)?.let {
                        MeetingDetailRow("Tipe TM", it)
                    }
                    meeting.via?.takeIf(String::isNotBlank)?.let {
                        MeetingDetailRow("Metode Presensi", formatViaLabel(it))
                    }
                    meeting.pencatat?.takeIf(String::isNotBlank)?.let {
                        MeetingDetailRow("Pencatat Presensi", it)
                    }
                    meeting.userAgent?.takeIf(String::isNotBlank)?.let {
                        MeetingDetailRow("Perangkat", it)
                    }
                    meeting.ipAddress?.takeIf(String::isNotBlank)?.let {
                        MeetingDetailRow("Alamat IP", it)
                    }
                    meeting.jamCatat?.takeIf(String::isNotBlank)?.let {
                        MeetingDetailRow("Waktu Tercatat", formatFullTimestamp(it))
                    }
                    val scheduleRange = listOfNotNull(
                        meeting.jamMulai?.takeIf(String::isNotBlank),
                        meeting.jamSelesai?.takeIf(String::isNotBlank),
                    ).joinToString(" – ")
                    if (scheduleRange.isNotEmpty()) {
                        MeetingDetailRow("Jam Jadwal", scheduleRange)
                    }
                    val actualRange = listOfNotNull(
                        meeting.tmMulai?.takeIf(String::isNotBlank)?.let(::formatShortTime),
                        meeting.tmSelesai?.takeIf(String::isNotBlank)?.let(::formatShortTime),
                    ).joinToString(" – ")
                    if (actualRange.isNotEmpty()) {
                        MeetingDetailRow("Pelaksanaan", actualRange)
                    }
                    meeting.ruangan?.takeIf(String::isNotBlank)?.let {
                        MeetingDetailRow("Ruangan", it)
                    }
                    meeting.dosen?.takeIf(String::isNotBlank)?.let { raw ->
                        val formatted = splitLecturerNames(listOf(raw)).joinToString("\n")
                        if (formatted.isNotEmpty()) {
                            MeetingDetailRow("Dosen", formatted)
                        }
                    }
                    meeting.jenisIzin?.takeIf(String::isNotBlank)?.let { izin ->
                        MeetingDetailRow("Jenis Izin", izin)
                    }
                    meeting.alasan?.takeIf(String::isNotBlank)?.let {
                        MeetingDetailRow("Alasan", it)
                    }
                    meeting.isIzinDisetujui?.let { approved ->
                        MeetingDetailRow("Status Izin", if (approved) "Disetujui" else "Menunggu")
                    }
                    meeting.disetujuiOleh?.takeIf(String::isNotBlank)?.let {
                        MeetingDetailRow("Disetujui Oleh", it)
                    }
                    meeting.buktiDokumen?.takeIf(String::isNotBlank)?.let {
                        MeetingDetailRow("Bukti Dokumen", "Tersedia")
                    }
                    if (meeting.latitude != null && meeting.longitude != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        AttendanceMapCard(
                            latitude = meeting.latitude,
                            longitude = meeting.longitude,
                            label = meeting.ruangan?.takeIf(String::isNotBlank)
                                ?: "Pertemuan ${meeting.pertemuanKe}",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeetingDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun formatViaShort(via: String): String = when (via.trim().uppercase()) {
    "W" -> "Via Web"
    "M", "APP" -> "Via Mobile"
    "QR" -> "Via QR"
    "MHS" -> "Mandiri"
    else -> "Via $via"
}

private fun formatViaLabel(via: String): String = when (via.trim().uppercase()) {
    "W" -> "Web / Portal (W)"
    "M", "APP" -> "Aplikasi Mobile ($via)"
    "QR" -> "QR Code (QR)"
    "MHS" -> "Mandiri Mahasiswa (MHS)"
    else -> via
}

private fun formatShortTime(raw: String): String {
    val tIndex = raw.indexOf('T')
    return if (tIndex >= 0 && raw.length >= tIndex + 6) {
        raw.substring(tIndex + 1, tIndex + 6)
    } else if (raw.length >= 5) {
        raw.take(5)
    } else {
        raw
    }
}

private fun formatFullTimestamp(raw: String): String {
    val tIndex = raw.indexOf('T')
    if (tIndex > 0 && raw.length >= tIndex + 9) {
        val date = raw.substring(0, tIndex)
        val time = raw.substring(tIndex + 1, tIndex + 9)
        return "$date · $time"
    }
    return raw
}

@Composable
fun LecturersCard(
    lecturers: List<String>,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(
                text = if (lecturers.size > 1) "Dosen Pengajar (${lecturers.size})" else "Dosen Pengajar",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            lecturers.forEachIndexed { index, lecturer ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = lecturer,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (index < lecturers.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}
