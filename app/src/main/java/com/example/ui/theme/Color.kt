package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
// Sim8051 Accessible Blue Design System — "Blueprint Azure & Midnight Navy"
// Target: Engineering & CS Students | Mood: Trustworthy, Cohesive Blue, Crisp
// Contrast: All text/foreground pairs meet WCAG 2.1 AA (>= 4.5:1) or AAA (>= 7:1)
// =============================================================================

// -----------------------------------------------------------------------------
// LIGHT THEME ("Daylight Azure Blueprint")
// -----------------------------------------------------------------------------
val LightPrimary = Color(0xFF0E4EB5)             // Sapphire Blue (7.56:1 on white)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFD3E3FD)
val LightOnPrimaryContainer = Color(0xFF041E49)  // 12.5:1 on container

val LightSecondary = Color(0xFF00639B)           // Cerulean Steel Blue (6.44:1 on white)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFCDE7FF)
val LightOnSecondaryContainer = Color(0xFF001E32)// 13.4:1 on container

val LightTertiary = Color(0xFF2D429E)            // Royal Indigo-Blue (7.95:1 on white)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFDCE3FF)
val LightOnTertiaryContainer = Color(0xFF0B1A5C) // 13.1:1 on container

val LightError = Color(0xFFB31B1B)               // Diagnostic Crimson (6.86:1 on white)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF410002)    // 13.4:1 on container

val LightBackground = Color(0xFFF2F6FF)          // Ice-tinted blueprint paper
val LightOnBackground = Color(0xFF0A192F)        // Deep Navy (16.4:1)
val LightSurface = Color(0xFFFAFCFF)
val LightOnSurface = Color(0xFF0A192F)           // 17.2:1
val LightSurfaceVariant = Color(0xFFE3ECFA)
val LightOnSurfaceVariant = Color(0xFF2C4263)    // 9.4:1 on surface, 7.9:1 on variant
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF0F5FF)
val LightSurfaceContainer = Color(0xFFE7EFFD)
val LightSurfaceContainerHigh = Color(0xFFDCE7FA)
val LightSurfaceContainerHighest = Color(0xFFD0DFF7)

val LightOutline = Color(0xFF4A6388)             // 5.7:1 UI border contrast
val LightOutlineVariant = Color(0xFFBBD0EE)
val LightInverseSurface = Color(0xFF10203A)
val LightInverseOnSurface = Color(0xFFEEF4FF)
val LightInversePrimary = Color(0xFF70B0FF)

// Light Extended Lab Semantic Tokens
val LightSuccess = Color(0xFF156E3F)             // 6.3:1 on white
val LightOnSuccess = Color(0xFFFFFFFF)
val LightSuccessContainer = Color(0xFFD3F4E0)
val LightOnSuccessContainer = Color(0xFF042915)
val LightWarning = Color(0xFF8F4E00)             // 6.0:1 on white
val LightOnWarning = Color(0xFFFFFFFF)
val LightWarningContainer = Color(0xFFFFEBCC)
val LightOnWarningContainer = Color(0xFF331B00)

// -----------------------------------------------------------------------------
// DARK THEME ("Midnight Navy Bench")
// -----------------------------------------------------------------------------
val DarkPrimary = Color(0xFF70B0FF)              // Luminous Azure Blue (8.1:1 on surface)
val DarkOnPrimary = Color(0xFF002552)            // 8.3:1 on primary
val DarkPrimaryContainer = Color(0xFF114084)
val DarkOnPrimaryContainer = Color(0xFFD6E6FF)   // 8.4:1 on container

val DarkSecondary = Color(0xFF5EC9FF)            // Electric Sky Blue (9.5:1 on surface)
val DarkOnSecondary = Color(0xFF002B42)          // 9.0:1 on secondary
val DarkSecondaryContainer = Color(0xFF0B466B)
val DarkOnSecondaryContainer = Color(0xFFC8EAFF) // 8.8:1 on container

val DarkTertiary = Color(0xFF9EB4FF)             // Ice Periwinkle Blue (8.5:1 on surface)
val DarkOnTertiary = Color(0xFF0C2266)           // 8.2:1 on tertiary
val DarkTertiaryContainer = Color(0xFF23387D)
val DarkOnTertiaryContainer = Color(0xFFDFE6FF)  // 8.9:1 on container

val DarkError = Color(0xFFFF8A8A)                // Accessible Soft Crimson (8.0:1 on surface)
val DarkOnError = Color(0xFF4F0409)              // 7.5:1 on error
val DarkErrorContainer = Color(0xFF731218)
val DarkOnErrorContainer = Color(0xFFFFDAD6)     // 7.7:1 on container

val DarkBackground = Color(0xFF061021)           // Deep Navy Night
val DarkOnBackground = Color(0xFFECF3FF)         // 16.5:1
val DarkSurface = Color(0xFF0B172B)
val DarkOnSurface = Color(0xFFECF3FF)            // 15.6:1
val DarkSurfaceVariant = Color(0xFF132440)
val DarkOnSurfaceVariant = Color(0xFFABC3E6)     // 9.1:1 on surface, 7.8:1 on variant
val DarkSurfaceContainerLowest = Color(0xFF040B17)
val DarkSurfaceContainerLow = Color(0xFF0B172B)
val DarkSurfaceContainer = Color(0xFF10203A)
val DarkSurfaceContainerHigh = Color(0xFF172B4D)
val DarkSurfaceContainerHighest = Color(0xFF1F3861)

val DarkOutline = Color(0xFF7192C2)              // 5.5:1 UI border contrast
val DarkOutlineVariant = Color(0xFF243B63)
val DarkInverseSurface = Color(0xFFE4EEFF)
val DarkInverseOnSurface = Color(0xFF0B172B)
val DarkInversePrimary = Color(0xFF0E4EB5)

// Dark Extended Lab Semantic Tokens
val DarkSuccess = Color(0xFF5AE096)              // 10.7:1 on surface
val DarkOnSuccess = Color(0xFF002E17)
val DarkSuccessContainer = Color(0xFF0D4D2B)
val DarkOnSuccessContainer = Color(0xFFC8F9DC)
val DarkWarning = Color(0xFFFFC166)              // 10.8:1 on surface
val DarkOnWarning = Color(0xFF331B00)
val DarkWarningContainer = Color(0xFF523000)
val DarkOnWarningContainer = Color(0xFFFFE8C2)
