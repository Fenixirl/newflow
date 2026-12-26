package com.aiworkflowstudio.core.designsystem

import androidx.compose.ui.graphics.Color

// Quiet graphite dark ramp inspired by drafting tables and technical control rooms.
val GraphiteDeepDark = Color(0xFF0F0F10)
val ObsidianBg = Color(0xFF141415)
val SlateSurface = Color(0xFF19191B)
val SlateSurfaceVariant = Color(0xFF232325)
val SlateOutline = Color(0xFF2E2E32)
val TextPrimaryDark = Color(0xFFEDEDED)
val TextSecondaryDark = Color(0xFFA1A1A6)
val TextMutedDark = Color(0xFF909097)
val HairlineDark = TextPrimaryDark.copy(alpha = 0.08f)

// Quiet graphite light ramp.
val LightBg = Color(0xFFFAFAFA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF4F4F5)
val LightOutline = Color(0xFFD4D4D8)
val TextPrimaryLight = Color(0xFF171717)
val TextSecondaryLight = Color(0xFF525252)
val TextMutedLight = Color(0xFF66666B)
val HairlineLight = TextPrimaryLight.copy(alpha = 0.08f)

// Brand accent (cool teal, non-purple) and WCAG-passing semantic tones.
val TealAccentDark = Color(0xFF2DD4BF)
val TealAccentLight = Color(0xFF0F766E)
val PositiveDark = Color(0xFF4CC38A)
val PositiveLight = Color(0xFF15803D)
val WarningDark = Color(0xFFF59E0B)
val WarningLight = Color(0xFFB45309)
val NegativeDark = Color(0xFFF06064)
val NegativeLight = Color(0xFFDC2626)

// Backward-compatible exported aliases kept for editor and shared components.
val IndigoPrimary = TealAccentDark
val IndigoPrimaryLight = TealAccentLight
val CyanAccent = TealAccentDark
val EmeraldSuccess = PositiveDark
val AmberWarning = WarningDark
val RoseError = NegativeLight

// Distinct node category colors (Categories A–H), reserved for canvas stripes and small dots.
val CatTriggers = Color(0xFFF59E0B)
val CatAi = Color(0xFF8B5CF6)
val CatLogic = Color(0xFF3B82F6)
val CatData = Color(0xFF06B6D4)
val CatApi = Color(0xFF10B981)
val CatCode = Color(0xFFEC4899)
val CatDatabase = Color(0xFFF97316)
val CatCommunication = Color(0xFF14B8A6)

fun semanticPositive(isDark: Boolean): Color = if (isDark) PositiveDark else PositiveLight
fun semanticWarning(isDark: Boolean): Color = if (isDark) WarningDark else WarningLight
fun semanticNegative(isDark: Boolean): Color = if (isDark) NegativeDark else NegativeLight
fun semanticMuted(isDark: Boolean): Color = if (isDark) TextMutedDark else TextMutedLight
