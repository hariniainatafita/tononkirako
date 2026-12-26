package com.tonokira.voromahery.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

data class SongGradient(
    val start: Color,
    val end: Color,
    val accent: Color
)

object SongGradients {
    val palette: List<SongGradient> = listOf(
        SongGradient(Color(0xFF7C3AED), Color(0xFF4C1D95), Color(0xFFB794F6)),
        SongGradient(Color(0xFFEC4899), Color(0xFF9D174D), Color(0xFFF472B6)),
        SongGradient(Color(0xFF06B6D4), Color(0xFF155E75), Color(0xFF67E8F9)),
        SongGradient(Color(0xFF10B981), Color(0xFF065F46), Color(0xFF34D399)),
        SongGradient(Color(0xFFF59E0B), Color(0xFF92400E), Color(0xFFFCD34D)),
        SongGradient(Color(0xFFA78BFA), Color(0xFF5B21B6), Color(0xFFDDD6FE)),
        SongGradient(Color(0xFFFB7185), Color(0xFF9F1239), Color(0xFFFDA4AF)),
        SongGradient(Color(0xFF818CF8), Color(0xFF3730A3), Color(0xFFA5B4FC)),
        SongGradient(Color(0xFF14B8A6), Color(0xFF115E59), Color(0xFF5EEAD4)),
        SongGradient(Color(0xFFD946EF), Color(0xFF701A75), Color(0xFFF0ABFC)),
        SongGradient(Color(0xFF38BDF8), Color(0xFF075985), Color(0xFF7DD3FC)),
        SongGradient(Color(0xFFF97316), Color(0xFF9A3412), Color(0xFFFDBA74)),
        SongGradient(Color(0xFF34D399), Color(0xFF047857), Color(0xFF6EE7B7)),
        SongGradient(Color(0xFF6366F1), Color(0xFF312E81), Color(0xFFC4B5FD))
    )

    fun forId(id: String): SongGradient {
        val index = abs(id.hashCode()) % palette.size
        return palette[index]
    }
}

@Composable
fun GradientArt(
    id: String,
    size: Dp,
    cornerRadius: Dp = 18.dp,
    showIcon: Boolean = true,
    modifier: Modifier = Modifier
) {
    val g = SongGradients.forId(id)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(listOf(g.start, g.end))),
        contentAlignment = Alignment.Center
    ) {
        if (showIcon) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(size * 0.45f)
            )
        }
    }
}
