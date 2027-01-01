package id.its.mia.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.its.mia.core.database.entity.StudentProfileEntity
import id.its.mia.core.designsystem.ExpressiveSectionHeader
import id.its.mia.core.designsystem.ExpressiveShimmerCard
import id.its.mia.core.designsystem.HeroGradientCard
import id.its.mia.core.designsystem.InitialsAvatar
import id.its.mia.core.designsystem.OfflineStatusChip
import id.its.mia.core.designsystem.SessionExpiredBanner
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onClassClick: (String) -> Unit,
    onReloginClick: () -> Unit,
    isDarkTheme: Boolean = false,
    onToggleDarkTheme: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val fullName = state.profile?.nama?.ifBlank { "Mahasiswa" } ?: "Mahasiswa"
    val firstName = fullName.split(" ").firstOrNull().orEmpty().ifBlank { "Mahasiswa" }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InitialsAvatar(name = fullName, size = 42.dp)
                        Column {
                            Text(
                                text = "Halo, $firstName",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            state.profile?.semesterAktif?.let { smt ->
                                Text(
                                    text = smt,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onToggleDarkTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = if (isDarkTheme) "Mode terang" else "Mode gelap",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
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
                        ExpressiveShimmerCard(height = 200.dp)
                    } else {
                        HeroAcademicCard(
                            profile = state.profile,
                            isInLecturePeriod = state.isInLecturePeriod,
                            hideIpk = state.hideIpk,
                            onToggleHideIpk = viewModel::toggleHideIpk,
                        )
                    }
                }

                item {
                    val activeCourseCount = state.weeklySchedule.values
                        .flatten()
                        .map { it.idKelas }
                        .distinct()
                        .size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        QuickStatTile(
                            icon = Icons.Rounded.EventAvailable,
                            label = "Hari Ini",
                            value = if (!state.isInLecturePeriod) "Libur" else "${state.todaySlots.size} Kelas",
                            iconBg = MaterialTheme.colorScheme.secondaryContainer,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                        QuickStatTile(
                            icon = Icons.Rounded.School,
                            label = "Kelas Aktif",
                            value = "$activeCourseCount Mata Kuliah",
                            iconBg = MaterialTheme.colorScheme.primaryContainer,
                            iconTint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item {
                    ExpressiveSectionHeader(
                        title = if (state.showWeekly) "Jadwal Mingguan" else "Jadwal Hari Ini",
                        trailing = {
                            FilledTonalButton(
                                onClick = viewModel::toggleWeeklySchedule,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = if (state.showWeekly) "Hari ini" else "Mingguan",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        },
                    )
                }

                item {
                    AnimatedContent(
                        targetState = state.showWeekly,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "scheduleToggle",
                    ) { showWeekly ->
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (!showWeekly) {
                                if (!state.isInLecturePeriod) {
                                    EmptyScheduleCard(
                                        state.lecturePeriodNote
                                            ?: "Sedang di luar masa perkuliahan / libur semester.",
                                    )
                                } else if (state.todaySlots.isEmpty()) {
                                    EmptyScheduleCard("Tidak ada jadwal kuliah hari ini. Selamat beristirahat!")
                                } else {
                                    state.todaySlots.forEach { slot ->
                                        ScheduleSlotCard(slot = slot, onClick = { onClassClick(slot.idKelas) })
                                    }
                                }
                            } else {
                                val nonEmptyDays = state.weeklySchedule.entries.filter { it.value.isNotEmpty() }
                                if (nonEmptyDays.isEmpty()) {
                                    EmptyScheduleCard("Jadwal mingguan belum tersedia.")
                                } else {
                                    nonEmptyDays.forEach { (day, slots) ->
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            ) {
                                                Text(
                                                    text = ScheduleMapper.dayLabel(day),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                                )
                                            }
                                            slots.forEach { slot ->
                                                ScheduleSlotCard(
                                                    slot = slot,
                                                    onClick = { onClassClick(slot.idKelas) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                state.lastSyncedAt?.let { synced ->
                    item {
                        Text(
                            text = "Terakhir diperbarui · ${formatRelativeSync(synced)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroAcademicCard(
    profile: StudentProfileEntity?,
    isInLecturePeriod: Boolean,
    hideIpk: Boolean = false,
    onToggleHideIpk: () -> Unit = {},
) {
    val onHero = androidx.compose.ui.graphics.Color.White
    HeroGradientCard {
        Column(modifier = Modifier.padding(22.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = onHero.copy(alpha = 0.9f),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "IPK Kumulatif",
                        style = MaterialTheme.typography.labelLarge,
                        color = onHero.copy(alpha = 0.9f),
                    )
                }
                profile?.mingguKe?.let { week ->
                    val badgeLabel = if (!isInLecturePeriod || week <= 0) "Masa Libur" else "Minggu ke-$week"
                    Surface(
                        shape = CircleShape,
                        color = onHero.copy(alpha = 0.18f),
                        contentColor = onHero,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AnimatedContent(
                    targetState = hideIpk,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "ipkVisibility",
                ) { hidden ->
                    Text(
                        text = if (hidden) "••••" else (profile?.ipk?.let { String.format(Locale.US, "%.2f", it) } ?: "—"),
                        style = MaterialTheme.typography.displayLarge,
                        color = onHero,
                    )
                }
                IconButton(
                    onClick = onToggleHideIpk,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (hideIpk) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = if (hideIpk) "Tampilkan IPK" else "Sembunyikan IPK",
                        tint = onHero.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HeroInnerStat(
                    label = "SKS Lulus / Tempuh",
                    value = "${profile?.sksLulus ?: "—"} / ${profile?.sksTempuh ?: "—"}",
                    modifier = Modifier.weight(1f),
                )
                HeroInnerStat(
                    label = "Status Akademik",
                    value = profile?.statusAktif ?: "—",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HeroInnerStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val onHero = androidx.compose.ui.graphics.Color.White
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = onHero.copy(alpha = 0.14f),
        contentColor = onHero,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = onHero.copy(alpha = 0.8f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun QuickStatTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    iconBg: androidx.compose.ui.graphics.Color,
    iconTint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ScheduleSlotCard(
    slot: ScheduleSlot,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Column(
                    modifier = Modifier
                        .width(66.dp)
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = slot.jamMulai,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = slot.jamSelesai,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Text(
                        text = "${slot.kodeMk} · Kelas ${slot.namaKelas}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = slot.namaMk,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MeetingRoom,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = slot.ruangan,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyScheduleCard(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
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
