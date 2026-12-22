package tz.co.izwebgroup.dogfeed.ui.motion

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable

/**
 * Spring-driven navigation transitions for the app's two navigation shapes:
 *
 * - **Bottom tabs** switch with a soft fade plus a barely-there rise, so the
 *   persistent bottom bar never appears to jump.
 * - **The schedule editor** is a full-screen push: it slides in from the
 *   right on a spring while the previous screen stays put, and slides back
 *   out on pop.
 *
 * Every transition returns `null` when motion is reduced, which makes
 * Navigation swap destinations instantly.
 */
object DogFeedNavTransitions {

    /** Tab switch in: fade + subtle spring rise (~25dp), no directional meaning. */
    @Composable
    fun tabEnter(): EnterTransition? =
        if (!LocalDogFeedMotion.current.animationsEnabled) null
        else fadeIn(DogFeedMotionSpecs.enterTween) +
            slideInVertically(
                initialOffsetY = { fullHeight -> fullHeight / 30 },
                animationSpec = DogFeedMotionSpecs.slideSpring,
            )

    /** Tab switch out / pop out: quick fade. */
    @Composable
    fun tabExit(): ExitTransition? =
        if (!LocalDogFeedMotion.current.animationsEnabled) null
        else fadeOut(DogFeedMotionSpecs.exitTween)

    /** Tab switch re-entering from a pop: same soft fade + rise. */
    @Composable
    fun tabPopEnter(): EnterTransition? = tabEnter()

    /**
     * Tab switch leaving via `popUpTo` (what [tz.co.izwebgroup.dogfeed.ui.navigation.navigateToTab]
     * does): Navigation treats it as a pop, so wire this to the pop-exit slot too.
     */
    @Composable
    fun tabPopExit(): ExitTransition? = tabExit()

    /** Detail push in: horizontal slide on a spring + a short fade to hide the seam. */
    @Composable
    fun detailEnter(): EnterTransition? =
        if (!LocalDogFeedMotion.current.animationsEnabled) null
        else slideInHorizontally(
            initialOffsetX = { fullWidth -> fullWidth },
            animationSpec = DogFeedMotionSpecs.slideSpring,
        ) + fadeIn(tween(durationMillis = 120))

    /** Detail push out: the incoming screen covers it, so only a short fade. */
    @Composable
    fun detailExit(): ExitTransition? =
        if (!LocalDogFeedMotion.current.animationsEnabled) null
        else fadeOut(tween(durationMillis = 120))

    /** Detail pop out: slide back to the right on the same spring. */
    @Composable
    fun detailPopExit(): ExitTransition? =
        if (!LocalDogFeedMotion.current.animationsEnabled) null
        else slideOutHorizontally(
            targetOffsetX = { fullWidth -> fullWidth },
            animationSpec = DogFeedMotionSpecs.slideSpring,
        )
}
