package tz.co.izwebgroup.dogfeed.ui.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Everything the app's animations consult before they run. When
 * [animationsEnabled] is false — any of the three system animation scales
 * (window / transition / animator) is 0, which is also how the accessibility
 * "remove animations" toggle works — every motion helper in this package
 * collapses to its end state: screens swap instantly, rows appear without
 * sliding, counters show their final number, the ring holds still and no
 * celebration plays.
 */
data class DogFeedMotion(val animationsEnabled: Boolean = true)

/**
 * Default is "animations enabled" so screens composed outside the app's
 * provider (previews, storybook, UI tests that skip [ProvideDogFeedMotion])
 * still see the full motion language.
 */
val LocalDogFeedMotion = staticCompositionLocalOf { DogFeedMotion() }

/**
 * Pure reduce-motion decision, unit-testable off-device.
 *
 * Compose animations ignore the system animation scales, so the app honours
 * them itself: reduce motion when **any** of the three scales (window /
 * transition / animator) is 0. Android has no public "remove animations"
 * flag to read — the accessibility Motion toggle works by zeroing exactly
 * these scales — so a zeroed scale covers both the developer options and
 * the accessibility setting.
 */
object ReduceMotionPolicy {
    fun isReduceMotionEnabled(
        windowAnimationScale: Float,
        transitionAnimationScale: Float,
        animatorDurationScale: Float,
    ): Boolean =
        windowAnimationScale <= 0f ||
            transitionAnimationScale <= 0f ||
            animatorDurationScale <= 0f
}

/** Reads the live system state once; the policy above stays pure. */
object SystemMotionSettings {
    fun isReduceMotionEnabled(context: Context): Boolean {
        fun scale(key: String): Float =
            Settings.Global.getFloat(context.contentResolver, key, 1f)
        return ReduceMotionPolicy.isReduceMotionEnabled(
            windowAnimationScale = scale(Settings.Global.WINDOW_ANIMATION_SCALE),
            transitionAnimationScale = scale(Settings.Global.TRANSITION_ANIMATION_SCALE),
            animatorDurationScale = scale(Settings.Global.ANIMATOR_DURATION_SCALE),
        )
    }
}

/**
 * Provides [LocalDogFeedMotion] from the live system settings. Changing the
 * accessibility "remove animations" toggle or an animation scale in system
 * settings takes effect the moment the app resumes — no relaunch needed —
 * because the value is re-read on every ON_RESUME, not just at composition.
 */
@Composable
fun ProvideDogFeedMotion(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var reduced by remember(context) {
        mutableStateOf(SystemMotionSettings.isReduceMotionEnabled(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reduced = SystemMotionSettings.isReduceMotionEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    CompositionLocalProvider(
        LocalDogFeedMotion provides DogFeedMotion(animationsEnabled = !reduced),
    ) {
        content()
    }
}
