package com.aextube.tv.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.aextube.tv.ui.AexTubeApp
import com.aextube.tv.ui.theme.AexTubeTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AexTubeTheme {
                AexTubeApp()
            }
        }
    }
}
