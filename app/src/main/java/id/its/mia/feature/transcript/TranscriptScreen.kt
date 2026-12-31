package id.its.mia.feature.transcript

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.its.mia.core.database.entity.TranscriptCourseEntity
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
        topBar = {
            TopAppBar(
                title = { Text("Nilai & Transkrip", style = MaterialTheme.typography.titleLarge) },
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.isSessionExpired) {
                    item { SessionExpiredBanner(onReloginClick = onReloginClick) }
                }

                if (state.isOffline && state.lastSyncedAt != null) {
                    item { OfflineStatusChip(lastSyncedLabel = formatRelativeSync(state.lastSyncedAt)) }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("IPK Transkrip", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = state.ipk?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                style = MaterialTheme.typography.displayLarge,
                            )
                            Text(
                                text = "SKS Lulus ${state.sksLulus ?: "—"} / Tempuh ${state.sksTempuh ?: "—"}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (state.tahapKuliah.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(state.tahapKuliah, key = { it.idTahapKuliah }) { tahap ->
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                        ) {
                                            Text(
                                                text = "${tahap.nama}: ${tahap.ip?.let { String.format(Locale.US, "%.2f", it) } ?: "—"} (${tahap.totalSks} SKS)",
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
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
                                )
                            }
                        }
                    }
                }

                if (state.availableGrades.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.availableGrades, key = { it }) { grade ->
                                FilterChip(
                                    selected = state.selectedGrade == grade,
                                    onClick = { viewModel.onSelectGrade(grade) },
                                    label = { Text(grade) },
                                )
                            }
                        }
                    }
                }

                if (state.filteredCourses.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        ) {
                            Text(
                                text = "Belum ada mata kuliah yang cocok.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp),
                            )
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
    val pointColor = MaterialTheme.colorScheme.secondary
    val guideColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Estimasi IPS (berdasarkan transkrip)",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Dihitung lokal dari sum(sxn)/sum(sks) untuk mata kuliah bernilai valid.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
            ) {
                val width = size.width
                val height = size.height
                val minY = 0f
                val maxY = 4.0f
                val paddingH = 16f
                val paddingV = 12f
                val usableW = (width - paddingH * 2).coerceAtLeast(1f)
                val usableH = (height - paddingV * 2).coerceAtLeast(1f)

                // Horizontal reference lines for 2.0, 3.0, 4.0
                listOf(2.0f, 3.0f, 4.0f).forEach { ref ->
                    val y = paddingV + usableH * (1f - (ref - minY) / (maxY - minY))
                    drawLine(
                        color = guideColor,
                        start = Offset(paddingH, y),
                        end = Offset(width - paddingH, y),
                        strokeWidth = 2f,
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
                    val path = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(width = 6f, cap = StrokeCap.Round),
                    )
                }

                points.forEach { p ->
                    drawCircle(color = pointColor, radius = 9f, center = p)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(estimates, key = { it.idSmt }) { item ->
                    Column {
                        Text(
                            text = item.idSmt,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f", item.ips),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TranscriptCourseCard(course: TranscriptCourseEntity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${course.kodeMk} · ${course.sks} SKS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (course.isNew) {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = "Baru",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = course.nama,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    text = course.semester ?: course.idSmt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = course.nilaiHuruf ?: "—",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = course.nilaiAngka?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
