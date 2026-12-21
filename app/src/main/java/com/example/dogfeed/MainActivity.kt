package com.example.dogfeed

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.dogfeed.ui.navigation.DogFeedApp
import com.example.dogfeed.ui.theme.DogFeedTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DogFeedTheme {
                DogFeedApp()
            }
        }
    }
}
