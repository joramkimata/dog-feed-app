package tz.co.izwebgroup.dogfeed.ui.theme

import androidx.compose.ui.graphics.Color

// Tokens extracted from the DogFeed mockups (gen_mockups.py palette).
// Values marked "derived" are not in the mockups; they are plausible M3
// counterparts chosen so unused slots never render as baseline purple.
// The dark scheme went through the T4.1 contrast pass: every text pair
// clears WCAG AA 4.5:1 on its surface (the hero card's own palette lives
// in HeroColors.kt).

// ---------- Light scheme: exact mockup values ----------
val MdPrimary = Color(0xFF7C5800)
val MdOnPrimary = Color(0xFFFFFFFF)
val MdPrimaryContainer = Color(0xFFFFDFA6)
val MdOnPrimaryContainer = Color(0xFF261A00)

val MdSecondary = Color(0xFF6F5B40) // derived (neutral warm)
val MdOnSecondary = Color(0xFFFFFFFF)
val MdSecondaryContainer = Color(0xFFFFDDB7) // mockup value
val MdOnSecondaryContainer = Color(0xFF2A1800)

val MdTertiary = Color(0xFF6C5E44) // derived (unused by DogFeed components)
val MdOnTertiary = Color(0xFFFFFFFF)
val MdTertiaryContainer = Color(0xFFF4E1C1) // derived
val MdOnTertiaryContainer = Color(0xFF261A00)

val MdError = Color(0xFFBA1A1A) // mockup RED
val MdOnError = Color(0xFFFFFFFF)
val MdErrorContainer = Color(0xFFFFD9D6) // mockup RED_CONT
val MdOnErrorContainer = Color(0xFF410002)

val MdBackground = Color(0xFFFFFBF3) // mockup BG / surface
val MdOnBackground = Color(0xFF1E1B16)
val MdSurface = Color(0xFFFFFBF3)
val MdOnSurface = Color(0xFF1E1B16)
val MdSurfaceVariant = Color(0xFFF3EFE4) // mockup SURFACE_VAR
val MdOnSurfaceVariant = Color(0xFF514535)

val MdSurfaceContainerLowest = Color(0xFFFFFFFF)
val MdSurfaceContainerLow = Color(0xFFFBF4E7) // derived
val MdSurfaceContainer = Color(0xFFF5EEE0) // derived
val MdSurfaceContainerHigh = Color(0xFFEFE8DA) // derived
val MdSurfaceContainerHighest = Color(0xFFE9E2D3) // derived

val MdOutline = Color(0xFF85745A) // mockup OUTLINE
val MdOutlineVariant = Color(0xFFD3C4AE) // mockup OUTLINE_VAR

val MdInverseSurface = Color(0xFF332F28) // derived
val MdInverseOnSurface = Color(0xFFF5EFE6) // derived
val MdInversePrimary = Color(0xFFEFC050) // derived
val MdScrim = Color(0xFF000000)

// ---------- Dark scheme: derived from the same brand ramp ----------
val MdDarkPrimary = Color(0xFFFFB950)
val MdDarkOnPrimary = Color(0xFF412D00)
val MdDarkPrimaryContainer = Color(0xFF5E4200)
val MdDarkOnPrimaryContainer = Color(0xFFFFDFA6)

val MdDarkSecondary = Color(0xFFD6C7B0) // derived
val MdDarkOnSecondary = Color(0xFF38301F)
val MdDarkSecondaryContainer = Color(0xFF4F3F24)
val MdDarkOnSecondaryContainer = Color(0xFFFFDDB7)

val MdDarkTertiary = Color(0xFFD3C3A5) // derived
val MdDarkOnTertiary = Color(0xFF38301C)
val MdDarkTertiaryContainer = Color(0xFF4F4632)
val MdDarkOnTertiaryContainer = Color(0xFFF4E1C1)

val MdDarkError = Color(0xFFFFB4AB) // M3 dark error standard
val MdDarkOnError = Color(0xFF690005)
val MdDarkErrorContainer = Color(0xFF93000A)
val MdDarkOnErrorContainer = Color(0xFFFFD9D6)

val MdDarkBackground = Color(0xFF1E1B16) // mirrors light onSurface
val MdDarkOnBackground = Color(0xFFE8E1D9)
val MdDarkSurface = Color(0xFF1E1B16)
val MdDarkOnSurface = Color(0xFFE8E1D9)
val MdDarkSurfaceVariant = Color(0xFF514535) // mirrors light onSurfaceVariant
val MdDarkOnSurfaceVariant = Color(0xFFD4C8B7)

val MdDarkSurfaceContainerLowest = Color(0xFF12100B)
val MdDarkSurfaceContainerLow = Color(0xFF211E17)
val MdDarkSurfaceContainer = Color(0xFF26221B)
val MdDarkSurfaceContainerHigh = Color(0xFF312C24)
val MdDarkSurfaceContainerHighest = Color(0xFF3C362D)

val MdDarkOutline = Color(0xFF9C8C74)
val MdDarkOutlineVariant = Color(0xFF4A4132)

val MdDarkInverseSurface = Color(0xFFE8E1D9)
val MdDarkInverseOnSurface = Color(0xFF312D27)
val MdDarkInversePrimary = Color(0xFF7C5800) // light primary
val MdDarkScrim = Color(0xFF000000)

// ---------- Status trio (Fed / Skipped+Late / Upcoming) ----------
// Light values are the mockup GREEN/AMBER/SURFACE_VAR pairs.
val StatusFedLight = Color(0xFF2E7D32)
val StatusFedContainerLight = Color(0xFFC8E6C9)
val StatusSkippedLight = Color(0xFFB26A00)
val StatusSkippedContainerLight = Color(0xFFFFE0B2)
val StatusUpcomingLight = Color(0xFF514535)
val StatusUpcomingContainerLight = Color(0xFFF3EFE4)

// Dark: derived lighter content tones on muted containers.
val StatusFedDark = Color(0xFF81C784)
val StatusFedContainerDark = Color(0xFF1E4620)
val StatusSkippedDark = Color(0xFFFFB74D)
val StatusSkippedContainerDark = Color(0xFF4A3610)
val StatusUpcomingDark = Color(0xFFC4B8A5)
val StatusUpcomingContainerDark = Color(0xFF332E26)
