package id.its.mia.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.graphics.vector.ImageVector

enum class StartDestination {
    MAIN,
    LOGIN,
}

fun resolveStartDestination(
    hasSessionCookie: Boolean,
    hasCachedProfile: Boolean,
): StartDestination = if (hasSessionCookie || hasCachedProfile) {
    StartDestination.MAIN
} else {
    StartDestination.LOGIN
}

object MiaRoutes {
    const val LOGIN = "login"
    const val HOME = "home"
    const val TRANSCRIPT = "transcript"
    const val ATTENDANCE = "attendance"
    const val PROFILE = "profile"
    const val CLASS_DETAIL = "attendance/{idKelas}"
    const val BIODATA = "profile/biodata"
    const val CUTI = "profile/cuti"
    const val SETTINGS = "profile/settings"

    fun classDetail(idKelas: String): String = "attendance/$idKelas"
}

data class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

val MiaTopLevelDestinations = listOf(
    TopLevelDestination(MiaRoutes.HOME, "Beranda", Icons.Rounded.Home),
    TopLevelDestination(MiaRoutes.TRANSCRIPT, "Nilai", Icons.Rounded.Grade),
    TopLevelDestination(MiaRoutes.ATTENDANCE, "Presensi", Icons.Rounded.CalendarMonth),
    TopLevelDestination(MiaRoutes.PROFILE, "Profil", Icons.Rounded.Person),
)
