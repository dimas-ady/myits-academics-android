package id.its.mia.feature.attendance

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.crossfade
import id.its.mia.core.designsystem.ItsBlueSeed
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

data class OsmTilePosition(
    val zoom: Int,
    val tileX: Int,
    val tileY: Int,
    val fractionX: Double,
    val fractionY: Double,
) {
    val tileUrl: String
        get() = "https://tile.openstreetmap.org/$zoom/$tileX/$tileY.png"
}

object OsmTileMath {
    fun latLngToTile(lat: Double, lng: Double, zoom: Int = 17): OsmTilePosition {
        val safeZoom = zoom.coerceIn(1, 19)
        val n = 2.0.pow(safeZoom)
        val clampedLat = lat.coerceIn(-85.0511, 85.0511)
        val radLat = clampedLat * PI / 180.0
        val exactX = ((lng + 180.0) / 360.0) * n
        val exactY = (1.0 - ln(tan(radLat) + 1.0 / cos(radLat)) / PI) / 2.0 * n
        val tileX = floor(exactX).toInt()
        val tileY = floor(exactY).toInt()
        return OsmTilePosition(
            zoom = safeZoom,
            tileX = tileX,
            tileY = tileY,
            fractionX = (exactX - tileX).coerceIn(0.0, 1.0),
            fractionY = (exactY - tileY).coerceIn(0.0, 1.0),
        )
    }
}

@Composable
fun AttendanceMapCard(
    latitude: Double,
    longitude: Double,
    label: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tile = remember(latitude, longitude) {
        OsmTileMath.latLngToTile(latitude, longitude, zoom = 17)
    }
    val imageRequest = remember(tile.tileUrl) {
        ImageRequest.Builder(context)
            .data(tile.tileUrl)
            .httpHeaders(
                NetworkHeaders.Builder()
                    .set("User-Agent", "myITS-Academics-Companion/1.0 (Android)")
                    .build(),
            )
            .crossfade(true)
            .build()
    }
    val openMap = {
        openExternalMap(context, latitude, longitude, label)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            var mapLoadFailed by remember(tile.tileUrl) { mutableStateOf(false) }
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = openMap),
            ) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = "Peta lokasi presensi $label",
                    contentScale = ContentScale.Crop,
                    onError = { mapLoadFailed = true },
                    onSuccess = { mapLoadFailed = false },
                    modifier = Modifier.fillMaxSize(),
                )

                if (mapLoadFailed) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Map,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Peta tidak tersedia offline",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Ketuk Buka Peta untuk membuka di aplikasi peta",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        )
                    }
                } else {

                val boxW = constraints.maxWidth.toDouble()
                val boxH = constraints.maxHeight.toDouble()
                val tileSize = 256.0
                val cropScale = maxOf(boxW / tileSize, boxH / tileSize)
                val drawnW = tileSize * cropScale
                val drawnH = tileSize * cropScale
                val offsetX = (boxW - drawnW) / 2.0
                val offsetY = (boxH - drawnH) / 2.0

                val pinSizePx = with(androidx.compose.ui.platform.LocalDensity.current) { 36.dp.roundToPx() }
                val pinX = (offsetX + tile.fractionX * drawnW).toInt() - (pinSizePx / 2)
                val pinY = (offsetY + tile.fractionY * drawnH).toInt() - pinSizePx

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = pinX.coerceIn(0, (constraints.maxWidth - pinSizePx).coerceAtLeast(0)),
                                y = pinY.coerceIn(0, (constraints.maxHeight - pinSizePx).coerceAtLeast(0)),
                            )
                        }
                        .size(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(ItsBlueSeed.copy(alpha = 0.20f)),
                    )
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = ItsBlueSeed,
                        modifier = Modifier.size(34.dp),
                    )
                }
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    contentColor = Color.White,
                ) {
                    Text(
                        text = "© OpenStreetMap",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lokasi Presensi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = String.format(Locale.US, "%.5f, %.5f", latitude, longitude),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.size(8.dp))
                FilledTonalButton(onClick = openMap) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(text = "Buka Peta", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private fun openExternalMap(
    context: Context,
    latitude: Double,
    longitude: Double,
    label: String,
) {
    val encodedLabel = Uri.encode(label)
    val geoIntent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)"),
    )
    val opened = runCatching { context.startActivity(geoIntent) }.isSuccess
    if (!opened) {
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.openstreetmap.org/?mlat=$latitude&mlon=$longitude#map=17/$latitude/$longitude"),
        )
        runCatching { context.startActivity(webIntent) }
    }
}
