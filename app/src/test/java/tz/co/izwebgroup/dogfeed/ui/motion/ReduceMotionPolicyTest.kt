package tz.co.izwebgroup.dogfeed.ui.motion

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reduce-motion decisions behind the TASK-20 motion layer. Pure JVM: the
 * composable side ([ProvideDogFeedMotion]) only feeds these three inputs in.
 */
class ReduceMotionPolicyTest {

    @Test
    fun `default scales keep animations on`() {
        assertFalse(
            ReduceMotionPolicy.isReduceMotionEnabled(
                windowAnimationScale = 1f,
                transitionAnimationScale = 1f,
                animatorDurationScale = 1f,
            ),
        )
    }

    @Test
    fun `any zeroed animation scale reduces motion`() {
        // Android has no public "remove animations" flag to read; the
        // accessibility Motion toggle works by zeroing these scales, and so
        // do developer options. A zeroed scale means the user asked for
        // instant motion — Compose ignores the scales, so we honour them.
        val zeroed = listOf(
            Triple(0f, 1f, 1f),
            Triple(1f, 0f, 1f),
            Triple(1f, 1f, 0f),
            Triple(0f, 0f, 0f),
        )
        for ((window, transition, animator) in zeroed) {
            assertTrue(
                "scale ($window, $transition, $animator) should reduce motion",
                ReduceMotionPolicy.isReduceMotionEnabled(window, transition, animator),
            )
        }
    }

    @Test
    fun `scales slowed but not zeroed keep animations on`() {
        assertFalse(
            ReduceMotionPolicy.isReduceMotionEnabled(
                windowAnimationScale = 0.5f,
                transitionAnimationScale = 0.5f,
                animatorDurationScale = 0.5f,
            ),
        )
    }

    @Test
    fun `negative scales reduce motion`() {
        assertTrue(
            ReduceMotionPolicy.isReduceMotionEnabled(
                windowAnimationScale = -1f,
                transitionAnimationScale = 1f,
                animatorDurationScale = 1f,
            ),
        )
    }
}
