package com.bwstats.mapapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bwstats.mapapp.ui.MapScreen
import com.bwstats.mapapp.ui.theme.BwStatsMapTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BwStatsMapTheme {
                MapScreen()
            }
        }
    }
}
