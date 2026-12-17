package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// "Midnight Night-Market Neon on Matte Ceramic" Palette
val CharredUbe = Color(0xFF14111D)
val CharredUbeDeep = Color(0xFF0E0B16)
val SmokedSlate = Color(0xFF1F1B2E)
val SmokedSlateElevated = Color(0xFF29243B)
val SmokedSlateBorder = Color(0xFF36304D)

// Verdict & Score Semantics
val ElectricYuzu = Color(0xFFB8FF3B)
val ElectricYuzuDark = Color(0xFF182604)
val ElectricYuzuContainer = Color(0xFF283A10)
val CrackTealGlow = Color(0xFF2CE8C6)

val HotDragonfruit = Color(0xFFFF4D6D)
val HotDragonfruitDark = Color(0xFF3B0813)
val HotDragonfruitContainer = Color(0xFF471422)

val ToastedMango = Color(0xFFFF9F1C)
val ToastedMangoDark = Color(0xFF331D00)
val ToastedMangoContainer = Color(0xFF3E2709)

// Typography Neutrals
val RicePaper = Color(0xFFF8F7FC)
val SesameMist = Color(0xFFA5A0B8)
val MutedCeramic = Color(0xFF6E6882)

fun scoreAccentColor(score: Double): Color = when {
    score >= 7.5 -> ElectricYuzu
    score >= 5.0 -> ToastedMango
    else -> HotDragonfruit
}

fun scoreOnAccentColor(score: Double): Color = when {
    score >= 7.5 -> CharredUbeDeep
    score >= 5.0 -> CharredUbeDeep
    else -> RicePaper
}

fun scoreContainerColor(score: Double): Color = when {
    score >= 7.5 -> ElectricYuzuContainer
    score >= 5.0 -> ToastedMangoContainer
    else -> HotDragonfruitContainer
}
