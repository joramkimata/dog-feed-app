package tz.co.izwebgroup.dogfeed

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import tz.co.izwebgroup.dogfeed.ui.navigation.DogFeedApp
import tz.co.izwebgroup.dogfeed.ui.theme.DogFeedTheme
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
