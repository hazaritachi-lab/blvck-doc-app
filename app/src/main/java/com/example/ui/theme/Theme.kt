package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentColor: Color = Color(0xFF2563EB), // Default Blue 600
    content: @Composable () -> Unit,
) {
    // Generate a cohesive color scheme dynamically based on the accent color
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = Color(0xFF00E5FF), // Neon teal/blue glow
            onPrimary = Color.Black,
            primaryContainer = Color(0xFF00E5FF).copy(alpha = 0.2f),
            onPrimaryContainer = Color.White,
            secondary = Color(0xFF00E5FF).copy(alpha = 0.8f),
            onSecondary = Color.Black,
            tertiary = Color(0xFF38BDF8),
            onTertiary = Color.Black,
            background = Color(0xFF000000), // Deep black background
            onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF121212), // Very dark gray for capsules
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF1E1E1E),
            onSurfaceVariant = Color(0xFFCBD5E1),
            outline = Color(0xFF475569)
        )
    } else {
        lightColorScheme(
            primary = accentColor,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD3E3FD),
            onPrimaryContainer = Color(0xFF041E49),
            secondary = Color(0xFFC2E7FF),
            onSecondary = Color(0xFF001D35),
            tertiary = Color(0xFFC4EED0),
            onTertiary = Color(0xFF072711),
            background = Color(0xFFF8FAFC), // Clean background
            onBackground = Color(0xFF0F172A),
            surface = Color.White,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFEEF3FA),
            onSurfaceVariant = Color(0xFF64748B),
            outline = Color(0xFFF1F5F9)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

fun Modifier.neonCapsule(isDarkTheme: Boolean): Modifier = composed {
    val glowColor = if (isDarkTheme) Color(0xFF00E5FF) else Color(0xFF2563EB)
    val bgColor = if (isDarkTheme) Color(0xFF121212) else Color(0xFFFFFFFF)
    val shape = RoundedCornerShape(32.dp)
    
    this
        .shadow(
            elevation = if (isDarkTheme) 20.dp else 16.dp,
            shape = shape,
            ambientColor = glowColor,
            spotColor = glowColor
        )
        .background(bgColor, shape)
        .border(
            width = if (isDarkTheme) 2.dp else 1.dp,
            color = glowColor.copy(alpha = if (isDarkTheme) 0.6f else 0.3f),
            shape = shape
        )
}
