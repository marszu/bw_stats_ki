package com.bwstats.parking.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.bwstats.parking.domain.model.GeoPoint
import com.bwstats.parking.domain.model.OccupancyTier
import com.google.android.gms.maps.model.LatLng

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F4C5C),
    onPrimary = Color.White,
    secondary = Color(0xFF2B6CB0),
    tertiary = Color(0xFFD97706),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF67C6DF),
    onPrimary = Color(0xFF003642),
    secondary = Color(0xFF90CDF4),
    tertiary = Color(0xFFFBBF24),
)

object ParkingColors {
    val NoData = Color(0xFF94A3B8)
    val Low = Color(0xFF16A34A)
    val Medium = Color(0xFFF59E0B)
    val High = Color(0xFFEA580C)
    val Overloaded = Color(0xFFB91C1C)
    val GarageAccent = Color(0xFF1D4ED8)
    val CatchmentStroke = Color(0xFF1D4ED8)
    val CatchmentFill = Color(0x1F1D4ED8)
    val ConnectorLine = Color(0xFF7C3AED)
    val Highlight = Color(0xFF0284C7)
}

fun OccupancyTier.toColor(): Color = when (this) {
    OccupancyTier.NO_DATA -> ParkingColors.NoData
    OccupancyTier.LOW -> ParkingColors.Low
    OccupancyTier.MEDIUM -> ParkingColors.Medium
    OccupancyTier.HIGH -> ParkingColors.High
    OccupancyTier.OVERLOADED -> ParkingColors.Overloaded
}

fun GeoPoint.toLatLng(): LatLng = LatLng(latitude, longitude)

@Composable
fun BadCannstattParkingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
