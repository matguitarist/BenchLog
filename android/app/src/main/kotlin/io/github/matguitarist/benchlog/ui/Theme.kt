package io.github.matguitarist.benchlog.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.matguitarist.benchlog.R
import io.github.matguitarist.benchlog.model.RepairStatus

/**
 * Shared accent palette matching BenchLog/Sources/BenchLog/UI/Theme.swift.
 */
enum class Accent(
    val id: String,
    val labelRes: Int,
    val light: Long,
    val base: Long,
    val deep: Long,
    val darkTextOnBase: Boolean = false
) {
    TEAL("teal", R.string.accent_teal, 0xFF8BE9F5, 0xFF0E7490, 0xFF0B5F75),
    BLUE("blue", R.string.accent_blue, 0xFF7CC0FF, 0xFF0A84FF, 0xFF0064D2),
    INDIGO("indigo", R.string.accent_indigo, 0xFFA5ADFF, 0xFF5E6AD2, 0xFF4650B8),
    VIOLET("violet", R.string.accent_violet, 0xFFB9A6FF, 0xFF7B5CFF, 0xFF6342E6),
    PINK("pink", R.string.accent_pink, 0xFFFF9CCB, 0xFFE84A93, 0xFFC0306F),
    RED("red", R.string.accent_red, 0xFFFF8A9A, 0xFFE11D48, 0xFFBE123C),
    ORANGE("orange", R.string.accent_orange, 0xFFFFB87A, 0xFFF97316, 0xFFC2410C),
    YELLOW("yellow", R.string.accent_yellow, 0xFFFFE17A, 0xFFF5B800, 0xFF946800, darkTextOnBase = true),
    MINT("mint", R.string.accent_mint, 0xFF8EEBC4, 0xFF2BC48A, 0xFF0F7A55, darkTextOnBase = true),
    GRAPHITE("graphite", R.string.accent_graphite, 0xFFC7C7CC, 0xFF7C7C84, 0xFF55555C);

    companion object {
        fun byId(id: String): Accent = entries.firstOrNull { it.id == id } ?: TEAL
    }
}

/**
 * Status colours matching BenchLog/docs/BRIEF.md (grey / yellow / teal / green) with
 * 4.5:1+ readable text on soft washes in both light and dark mode.
 */
object StatusInk {
    data class Style(val background: Color, val foreground: Color)

    @Composable
    fun forStatus(status: RepairStatus, dark: Boolean = isSystemInDarkTheme()): Style = when (status) {
        RepairStatus.INTAKE -> if (dark) Style(Color(0xFF2E3136), Color(0xFFD1D5DB)) else Style(Color(0xFFECEFF3), Color(0xFF3F4650))
        RepairStatus.DIAGNOSING,
        RepairStatus.AWAITING_APPROVAL,
        RepairStatus.WAITING_ON_PARTS -> if (dark) Style(Color(0xFF3D3114), Color(0xFFFCD34D)) else Style(Color(0xFFFEF3C7), Color(0xFF92400E))
        RepairStatus.IN_PROGRESS -> if (dark) Style(Color(0xFF133640), Color(0xFF67E8F9)) else Style(Color(0xFFDDF5FA), Color(0xFF0E6075))
        RepairStatus.READY -> if (dark) Style(Color(0xFF143828), Color(0xFF6EE7B7)) else Style(Color(0xFFDCFCE7), Color(0xFF166534))
        RepairStatus.PICKED_UP -> if (dark) Style(Color(0xFF2A2C30), Color(0xFFA1A1AA)) else Style(Color(0xFFF1F2F4), Color(0xFF52525B))
        RepairStatus.CANCELLED -> if (dark) Style(Color(0xFF3F1D24), Color(0xFFFCA5A5)) else Style(Color(0xFFFEE2E2), Color(0xFF991B1B))
    }

    @Composable
    fun overdue(dark: Boolean = isSystemInDarkTheme()): Style =
        if (dark) Style(Color(0xFF451A1D), Color(0xFFFCA5A5)) else Style(Color(0xFFFEE2E2), Color(0xFF991B1B))
}

@Composable
fun BenchLogTheme(
    accentId: String = "teal",
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val accent = Accent.byId(accentId)
    val scheme = if (darkTheme) {
        val primary = Color(accent.light)
        val container = primary.copy(alpha = 0.22f)
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF111316),
            primaryContainer = container,
            onPrimaryContainer = primary,
            secondary = primary,
            onSecondary = Color(0xFF111316),
            secondaryContainer = container,
            onSecondaryContainer = primary,
            background = Color(0xFF121316),
            onBackground = Color(0xFFF3F4F6),
            surface = Color(0xFF121316),
            onSurface = Color(0xFFF3F4F6),
            surfaceVariant = Color(0xFF24262B),
            onSurfaceVariant = Color(0xFFA1A6B0),
            surfaceContainerLowest = Color(0xFF0D0E10),
            surfaceContainerLow = Color(0xFF181A1E),
            surfaceContainer = Color(0xFF1E2025),
            surfaceContainerHigh = Color(0xFF25282E),
            surfaceContainerHighest = Color(0xFF2E3138),
            outline = Color(0xFF3D414A),
            outlineVariant = Color(0xFF2A2D34),
            error = Color(0xFFF87171),
            onError = Color(0xFF1C0A0A)
        )
    } else {
        val primary = Color(accent.deep)
        val container = Color(accent.base).copy(alpha = 0.14f)
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = container,
            onPrimaryContainer = primary,
            secondary = primary,
            onSecondary = Color.White,
            secondaryContainer = container,
            onSecondaryContainer = primary,
            background = Color(0xFFF6F7F9),
            onBackground = Color(0xFF14171C),
            surface = Color(0xFFF6F7F9),
            onSurface = Color(0xFF14171C),
            surfaceVariant = Color(0xFFEAECEF),
            onSurfaceVariant = Color(0xFF565D68),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFFFFFFF),
            surfaceContainer = Color(0xFFF0F2F5),
            surfaceContainerHigh = Color(0xFFE7EAEE),
            surfaceContainerHighest = Color(0xFFDFE3E8),
            outline = Color(0xFFC2C8D0),
            outlineVariant = Color(0xFFE1E4E8),
            error = Color(0xFFB91C1C),
            onError = Color.White
        )
    }

    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
