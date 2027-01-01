package id.its.mia.feature.transcript

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.its.mia.core.database.entity.TranscriptCourseEntity
import id.its.mia.core.designsystem.HeroGradientCard
import id.its.mia.core.designsystem.OfflineStatusChip
import id.its.mia.core.designsystem.SessionExpiredBanner
import id.its.mia.feature.home.formatRelativeSync
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranscriptScreen(
    onReloginClick: () -> Unit,
    viewModel: TranscriptViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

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
                        text = "Nilai & Transkrip",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                },
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (state.isSessionExpired) {
                    item { SessionExpiredBanner(onReloginClick = onReloginClick) }
                }

                if (state.isOffline && state.lastSyncedAt != null) {
                    item { OfflineStatusChip(lastSyncedLabel = formatRelativeSync(state.lastSyncedAt)) }
                }

                item {
                    val onHero = Color.White
                    HeroGradientCard {
                        Column(modifier = Modifier.padding(22.dp)) {
                            Text(
                                text = "IPK Transkrip",
                                style = MaterialTheme.typography.labelLarge,
                                color = onHero.copy(alpha = 0.88f),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                AnimatedContent(
                                    targetState = state.hideIpk,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "transcriptIpkVisibility",
                                ) { hidden ->
                                    Text(
                                        text = if (hidden) "••••" else (state.ipk?.let { String.format(Locale.US, "%.2f", it) } ?: "—"),
                                        style = MaterialTheme.typography.displayLarge,
                                        color = onHero,
                                    )
                                }
                                IconButton(
                                    onClick = viewModel::toggleHideIpk,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = if (state.hideIpk) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        contentDescription = if (state.hideIpk) "Tampilkan IPK" else "Sembunyikan IPK",
                                        tint = onHero.copy(alpha = 0.85f),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            val sksLulus = state.sksLulus ?: 0
                            val sksTempuh = (state.sksTempuh ?: 0).coerceAtLeast(1)
                            val progress = (sksLulus.toFloat() / sksTempuh.toFloat()).coerceIn(0f, 1f)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "SKS Lulus ${state.sksLulus ?: "—"} / Tempuh ${state.sksTempuh ?: "—"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = onHero.copy(alpha = 0.9f),
                                )
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = onHero,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = onHero,
                                trackColor = onHero.copy(alpha = 0.25f),
                            )
                            if (state.tahapKuliah.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(state.tahapKuliah, key = { it.idTahapKuliah }) { tahap ->
                                        val ipText = if (state.hideIpk) {
                                            "••••"
                                        } else {
                                            tahap.ip?.let { String.format(Locale.US, "%.2f", it) } ?: "—"
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = onHero.copy(alpha = 0.16f),
                                            contentColor = onHero,
                                        ) {
                                            Text(
                                                text = "${tahap.nama}: $ipText · ${tahap.totalSks ?: 0} SKS",
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.semesterIpsEstimates.isNotEmpty()) {
                    item {
                        IpsTrendCard(estimates = state.semesterIpsEstimates)
                    }
                }

                item {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Cari mata kuliah atau kode MK") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus pencarian",
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                    )
                }

                if (state.availableSemesters.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.availableSemesters, key = { it.first }) { (id, label) ->
                                FilterChip(
                                    selected = state.selectedSemesterId == id,
                                    onClick = { viewModel.onSelectSemester(id) },
                                    label = { Text(label) },
                                    shape = CircleShape,
                                )
                            }
                        }
                    }
                }

                if (state.filteredCourses.isEmpty()) {
                    item {
                        val hasActiveFilter = state.searchQuery.isNotBlank() || state.selectedSemesterId != null
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (hasActiveFilter) {
                                        "Tidak ada mata kuliah yang cocok dengan filter."
                                    } else {
                                        "Belum ada data mata kuliah."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (hasActiveFilter) {
                                    TextButton(
                                        onClick = {
                                            viewModel.onSearchQueryChange("")
                                            if (state.selectedSemesterId != null) {
                                                viewModel.onSelectSemester(state.selectedSemesterId)
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = "Reset filter & pencarian",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(
                        state.filteredCourses,
                        key = { "${it.idMk}_${it.idSmt}_${it.kodeMk}" },
                    ) { course ->
                        TranscriptCourseCard(course = course)
                    }
                }
            }
        }
    }
}

@Composable
private fun IpsTrendCard(estimates: List<SemesterIpsEstimate>) {
    val lineColor = MaterialTheme.colorScheme.primary
    val fillTop = lineColor.copy(alpha = 0.22f)
    val fillBottom = lineColor.copy(alpha = 0.01f)
    val pointOuter = MaterialTheme.colorScheme.surface
    val pointInner = MaterialTheme.colorScheme.primary
    val guideColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoGraph,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Estimasi IPS",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
                val summaryText = buildString {
                    append("Grafik tren estimasi IPS untuk ${estimates.size} semester. ")
                    val first = estimates.first()
                    val last = estimates.last()
                    append("Awal ${first.idSmt}: ${String.format(Locale.US, "%.2f", first.ips)}. ")
                    if (estimates.size > 1) {
                        append("Terakhir ${last.idSmt}: ${String.format(Locale.US, "%.2f", last.ips)}.")
                    }
                }
                val isScrollable = estimates.size > 4
                val scrollState = rememberScrollState()
                val chartContent: @Composable (Modifier) -> Unit = { contentMod ->
                    Column(modifier = contentMod) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .semantics { contentDescription = summaryText },
                        ) {
                            val width = size.width
                            val height = size.height
                            val minY = 2.0f
                            val maxY = 4.0f
                            val paddingH = 28f
                            val paddingV = 14f
                            val usableW = (width - paddingH * 2).coerceAtLeast(1f)
                            val usableH = (height - paddingV * 2).coerceAtLeast(1f)

                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                            listOf(2.0f, 3.0f, 4.0f).forEach { ref ->
                                val y = paddingV + usableH * (1f - (ref - minY) / (maxY - minY))
                                drawLine(
                                    color = guideColor,
                                    start = Offset(paddingH, y),
                                    end = Offset(width - paddingH, y),
                                    strokeWidth = 2f,
                                    pathEffect = dashEffect,
                                )
                            }

                            val stepX = if (estimates.size > 1) usableW / (estimates.size - 1) else 0f
                            val points = estimates.mapIndexed { idx, item ->
                                val x = if (estimates.size > 1) paddingH + idx * stepX else width / 2f
                                val clamped = item.ips.toFloat().coerceIn(minY, maxY)
                                val y = paddingV + usableH * (1f - (clamped - minY) / (maxY - minY))
                                Offset(x, y)
                            }

                            if (points.size > 1) {
                                val linePath = Path().apply {
                                    moveTo(points.first().x, points.first().y)
                                    points.drop(1).forEach { lineTo(it.x, it.y) }
                                }
                                val fillPath = Path().apply {
                                    moveTo(points.first().x, height - paddingV)
                                    lineTo(points.first().x, points.first().y)
                                    points.drop(1).forEach { lineTo(it.x, it.y) }
                                    lineTo(points.last().x, height - paddingV)
                                    close()
                                }
                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(fillTop, fillBottom),
                                        startY = paddingV,
                                        endY = height - paddingV,
                                    ),
                                )
                                drawPath(
                                    path = linePath,
                                    color = lineColor,
                                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                )
                            }

                            points.forEach { p ->
                                drawCircle(color = pointOuter, radius = 14f, center = p)
                                drawCircle(color = pointInner, radius = 9f, center = p)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (estimates.size == 1) {
                                Arrangement.Center
                            } else {
                                Arrangement.SpaceBetween
                            },
                        ) {
                            estimates.forEach { item ->
                                IpsLabelItem(item)
                            }
                        }
                    }
                }
                if (isScrollable) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(scrollState),
                    ) {
                        chartContent(Modifier.width((estimates.size * 72).dp))
                    }
                } else {
                    chartContent(Modifier.fillMaxWidth())
                }
            }
        }
    }

@Composable
private fun IpsLabelItem(item: SemesterIpsEstimate) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = item.idSmt,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = String.format(Locale.US, "%.2f", item.ips),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun TranscriptCourseCard(course: TranscriptCourseEntity) {
    val grade = course.nilaiHuruf?.uppercase().orEmpty()
    val (badgeBg, badgeFg) = when {
        grade == "A" || grade == "AB" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        grade == "B" || grade == "BC" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        grade == "C" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        grade == "D" || grade == "E" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(16.dp),
                    color = badgeBg,
                    contentColor = badgeFg,
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val cleanLetter = course.nilaiHuruf?.trim()?.takeIf { it.isNotEmpty() && it != "-" && it != "_" }
                        Text(
                            text = cleanLetter ?: "—",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = if (cleanLetter != null) {
                                course.nilaiAngka?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
                            } else {
                                "—"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg.copy(alpha = 0.8f),
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${course.kodeMk} · ${course.sks} SKS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = course.nama,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    text = course.semester ?: course.idSmt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
