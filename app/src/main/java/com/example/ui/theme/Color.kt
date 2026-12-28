package com.example.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

// Default Pixiv Signature Colors
val DefaultPixivBlue = Color(0xFF0096FA)
val DefaultPixivBlueLight = Color(0xFF4DB5FF)
val DefaultPixivCyan = Color(0xFF00D2FF)
val DefaultPixivPink = Color(0xFFFF4081)
val PixivGold = Color(0xFFFFB300)

// Reactive Theme Accent Tokens (automatically updated by PxViewTheme so every screen follows user colors!)
var PixivBlue by mutableStateOf(DefaultPixivBlue)
    internal set
var PixivBlueLight by mutableStateOf(DefaultPixivBlueLight)
    internal set
var PixivCyan by mutableStateOf(DefaultPixivCyan)
    internal set
var PixivPink by mutableStateOf(DefaultPixivPink)
    internal set
var PixivPinkLight by mutableStateOf(Color(0xFFFF79B0))
    internal set

// Dark Theme Colors (Deep space navy for artwork immersion)
val DarkBackground = Color(0xFF0C101A)
val DarkSurface = Color(0xFF131A29)
val DarkSurfaceVariant = Color(0xFF1D263B)
val DarkCard = Color(0xFF182236)
val DarkOnBackground = Color(0xFFE2E8F0)
val DarkOnSurface = Color(0xFFE2E8F0)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF334155)

// Light Theme Colors
val LightBackground = Color(0xFFF8FAFC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F5F9)
val LightCard = Color(0xFFFFFFFF)
val LightOnBackground = Color(0xFF0F172A)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF64748B)
val LightOutline = Color(0xFFCBD5E1)
