package com.manbansanhe.app.ui.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 漫瓣三合 · 统一结构设计变量
 * 1. 尺寸档位：16 / 24 / 32 / 40 / 48dp
 * 2. 间距网格：4 / 8 / 12 / 16 / 20 / 24 / 32dp
 * 3. 同心圆角：内圆角 = max(0, 外圆角 - 内边距)
 * 4. 对齐基准：统一 16dp 页面左对齐线，设置分隔线缩进 60dp 对齐文字左边缘
 */
object ManbanSize {
    val Xs: Dp = 16.dp
    val Sm: Dp = 24.dp
    val Md: Dp = 32.dp
    val Lg: Dp = 40.dp
    val Xl: Dp = 48.dp
    val DockHeight: Dp = 64.dp
}

object ManbanSpace {
    val Xxs: Dp = 4.dp
    val Xs: Dp = 8.dp
    val Sm: Dp = 12.dp
    val Md: Dp = 16.dp
    val Lg: Dp = 20.dp
    val Xl: Dp = 24.dp
    val Xxl: Dp = 32.dp

    val PageHorizontal: Dp = Md
    val SettingsDividerStart: Dp = Md + ManbanSize.Md + Sm // 16 + 32 + 12 = 60dp
}

object ManbanRadius {
    val Xs: Dp = 8.dp
    val Sm: Dp = 12.dp
    val Md: Dp = 16.dp
    val Lg: Dp = 20.dp
    val Xl: Dp = 24.dp
    val Dock: Dp = 28.dp
    val Pill: Dp = 999.dp

    fun concentric(outer: Dp, inset: Dp): Dp = (outer - inset).coerceAtLeast(0.dp)

    fun concentricShape(outer: Dp, inset: Dp): RoundedCornerShape =
        RoundedCornerShape(concentric(outer, inset))
}
