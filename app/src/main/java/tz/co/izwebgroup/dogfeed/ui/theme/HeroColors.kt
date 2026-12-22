package tz.co.izwebgroup.dogfeed.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Color set for the home screen's next-feeding hero card. The mockup draws
 * it as a solid primary card with white title, cream secondary text and a
 * two-tone countdown ring; the mockups only define the light scheme, so the
 * dark values map the same structure onto M3's dark container ramp: the card
 * fills with primaryContainer (a large colored surface stays a container,
 * not the saturated primary, in dark) and keeps the mockup's ring track, so
 * the ring reads with the same contrast ratios in both schemes.
 */
data class DogFeedHeroColors(
    val container: Color,
    val onContainer: Color,
    val secondaryText: Color,
    val ringTrack: Color,
    val ringProgress: Color,
)

/**
 * The mockup's ring track (gen_mockups.py: 0xA98A4A). Deliberately faint
 * against the card in both schemes — the mockup's own track sits ~2:1 on
 * the light card; on the dark container it is more visible (~2.8:1).
 */
private val HeroRingTrack = Color(0xFFA98A4A)

/** Light scheme: exact mockup values (PRIMARY card, ON_PRIMARY title,
 * PRIMARY_CONT label/detail and ring arc). */
val LightHeroColors = DogFeedHeroColors(
    container = MdPrimary,
    onContainer = MdOnPrimary,
    secondaryText = MdPrimaryContainer,
    ringTrack = HeroRingTrack,
    ringProgress = MdPrimaryContainer,
)

/** Dark scheme: the same structure on the dark container ramp. All pairs
 * clear 4.5:1 against the card; arc-vs-track keeps the light scheme's ~2.6:1. */
val DarkHeroColors = DogFeedHeroColors(
    container = MdDarkPrimaryContainer,
    onContainer = MdDarkOnPrimaryContainer,
    secondaryText = MdDarkSecondary,
    ringTrack = HeroRingTrack,
    ringProgress = MdDarkOnPrimaryContainer,
)

/**
 * Provided by [DogFeedTheme] next to [LocalDogFeedStatusColors]; the default
 * is the light palette so previews and tests work without a parent theme.
 */
val LocalDogFeedHeroColors = staticCompositionLocalOf { LightHeroColors }
