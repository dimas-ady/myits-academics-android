package id.its.mia.feature.home

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.its.mia.core.database.entity.StudentProfileEntity
import id.its.mia.core.designsystem.ExpressiveShimmerCard
import id.its.mia.core.designsystem.OfflineStatusChip
import id.its.mia.core.designsystem.SessionExpiredBanner
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onClassClick: (String) -> Unit,
    onReloginClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = state.profile?.nama?.ifBlank { "Beranda" } ?: "Beranda",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        state.profile?.semesterAktif?.let { smt ->
                            Text(
                                text = smt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (state.isSessionExpired) {
                    item {
                        SessionExpiredBanner(onReloginClick = onReloginClick)
                    }
                }

                if (state.isOffline && state.lastSyncedAt != null) {
                    item {
                        OfflineStatusChip(lastSyncedLabel = formatRelativeSync(state.lastSyncedAt))
                    }
                }

                item {
                    if (state.profile == null && state.isRefreshing) {
                        ExpressiveShimmerCard(height = 176.dp)
                    } else {
                        HeroAcademicCard(profile = state.profile)
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (state.showWeekly) "Jadwal Mingguan" else "Jadwal Hari Ini",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        TextButton(onClick = viewModel::toggleWeeklySchedule) {
                            Text(if (state.showWeekly) "Hari ini" else "Lihat mingguan")
                        }
                    }
                }

                if (!state.showWeekly) {
                    if (state.todaySlots.isEmpty()) {
                        item {
                            EmptyScheduleCard("Tidak ada jadwal kuliah hari ini.")
                        }
                    } else {
                        items(state.todaySlots, key = { "${it.idKelas}_${it.jamMulai}" }) { slot ->
                            ScheduleSlotCard(slot = slot, onClick = { onClassClick(slot.idKelas) })
                        }
                    }
                } else {
                    if (state.weeklySchedule.isEmpty()) {
                        item {
                            EmptyScheduleCard("Belum ada data jadwal semester aktif.")
                        }
                    } else {
                        state.weeklySchedule.forEach { (day, slots) ->
                            item(key = "day_${day.name}") {
                                Text(
                                    text = ScheduleMapper.dayLabel(day),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            items(slots, key = { "${day.name}_${it.idKelas}_${it.jamMulai}" }) { slot ->
                                ScheduleSlotCard(slot = slot, onClick = { onClassClick(slot.idKelas) })
                            }
                        }
                    }
                }

                state.lastSyncedAt?.let { ts ->
                    item {
                        Text(
                            text = "Terakhir diperbarui: ${formatRelativeSync(ts)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroAcademicCard(profile: StudentProfileEntity?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "IPK Kumulatif",
                    style = MaterialTheme.typography.labelLarge,
                )
                profile?.mingguKe?.let { week ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Text(
                            text = "Minggu ke-$week",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = profile?.ipk?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                style = MaterialTheme.typography.displayLarge,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                HeroStatItem(
                    label = "SKS Lulus / Tempuh",
                    value = "${profile?.sksLulus ?: "—"} / ${profile?.sksTempuh ?: "—"}",
                )
                HeroStatItem(
                    label = "Status",
                    value = profile?.statusAktif ?: "—",
                )
            }
        }
    }
}

@Composable
private fun HeroStatItem(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun ScheduleSlotCard(
    slot: ScheduleSlot,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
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
                Text(
                    text = "${slot.kodeMk} · Kelas ${slot.namaKelas}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = slot.namaMk,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    text = slot.ruangan,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = slot.jamMulai,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = slot.jamSelesai,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyScheduleCard(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
        )
    }
}

internal fun formatRelativeSync(timestampMs: Long?): String {
    if (timestampMs == null) return "belum pernah"
    val diffMinutes = TimeUnit.MILLISECONDS.toMinutes((System.currentTimeMillis() - timestampMs).coerceAtLeast(0L))
    return when {
        diffMinutes < 1 -> "baru saja"
        diffMinutes < 60 -> "$diffMinutes menit lalu"
        diffMinutes < 1440 -> "${diffMinutes / 60} jam lalu"
        else -> "${diffMinutes / 1440} hari lalu"
    }
}
