package tz.co.izwebgroup.dogfeed

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import tz.co.izwebgroup.dogfeed.ui.motion.ProvideDogFeedMotion
import tz.co.izwebgroup.dogfeed.ui.navigation.DogFeedApp
import tz.co.izwebgroup.dogfeed.ui.theme.DogFeedTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DogFeedTheme {
                // Motion layer: reads the system reduce-motion state and keeps
                // LocalDogFeedMotion in sync on every resume (TASK-20).
                ProvideDogFeedMotion {
                    DogFeedApp()
                }
            }
        }
    }
}
