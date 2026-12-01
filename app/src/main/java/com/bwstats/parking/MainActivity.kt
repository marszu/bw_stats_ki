package com.bwstats.parking

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bwstats.parking.ui.ParkingMapScreen
import com.bwstats.parking.ui.theme.BadCannstattParkingTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BadCannstattParkingTheme {
                ParkingMapScreen()
            }
        }
    }
}
