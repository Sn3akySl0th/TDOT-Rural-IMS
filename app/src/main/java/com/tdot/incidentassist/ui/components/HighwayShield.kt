package com.tdot.incidentassist.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class ShieldKind { INTERSTATE, US, STATE }

private data class ParsedRoute(val kind: ShieldKind, val number: String)

private fun parseRoute(routeName: String): ParsedRoute? {
    val trimmed = routeName.trim()
    if (trimmed.isBlank()) return null
    val num = Regex("\\d+").find(trimmed)?.value ?: return null
    val upper = trimmed.uppercase()
    val kind = when {
        upper.startsWith("INTERSTATE") || upper.startsWith("I-") || upper.startsWith("I ") -> ShieldKind.INTERSTATE
        upper.startsWith("US") -> ShieldKind.US
        upper.startsWith("STATE ROUTE") || upper.startsWith("SR") || upper.startsWith("TN") -> ShieldKind.STATE
        else -> return null
    }
    return ParsedRoute(kind, num)
}

/**
 * Draws an authentic Interstate shield (red crown + blue body), US Route shield,
 * or Tennessee State Route marker dynamically for any route name.
 */
@Composable
fun HighwayShield(
    routeName: String,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val parsed = parseRoute(routeName) ?: return
    val isThreeDigit = parsed.number.length >= 3
    val widthDp = if (isThreeDigit) size * 1.12f else size

    when (parsed.kind) {
        ShieldKind.INTERSTATE -> InterstateShield(
            number = parsed.number,
            modifier = modifier.width(widthDp).height(size),
            isThreeDigit = isThreeDigit
        )
        ShieldKind.US -> UsRouteShield(
            number = parsed.number,
            modifier = modifier.width(widthDp).height(size),
            isThreeDigit = isThreeDigit
        )
        ShieldKind.STATE -> TnStateShield(
            number = parsed.number,
            modifier = modifier.width(widthDp).height(size * 0.88f),
            isThreeDigit = isThreeDigit
        )
    }
}

@Composable
private fun InterstateShield(
    number: String,
    modifier: Modifier,
    isThreeDigit: Boolean
) {
    val interstateRed = Color(0xFFAF1E2D)
    val interstateBlue = Color(0xFF003F87)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val shieldPath = Path().apply {
                moveTo(w * 0.50f, h * 0.04f)
                quadraticTo(w * 0.30f, h * 0.13f, w * 0.15f, h * 0.05f)
                cubicTo(w * 0.02f, h * 0.28f, w * 0.02f, h * 0.72f, w * 0.50f, h * 0.96f)
                cubicTo(w * 0.98f, h * 0.72f, w * 0.98f, h * 0.28f, w * 0.85f, h * 0.05f)
                quadraticTo(w * 0.70f, h * 0.13f, w * 0.50f, h * 0.04f)
                close()
            }

            clipPath(shieldPath) {
                drawRect(color = interstateBlue, topLeft = Offset.Zero, size = size)
                drawRect(
                    color = interstateRed,
                    topLeft = Offset.Zero,
                    size = Size(w, h * 0.32f)
                )
                drawLine(
                    color = Color.White,
                    start = Offset(0f, h * 0.32f),
                    end = Offset(w, h * 0.32f),
                    strokeWidth = h * 0.028f
                )
            }

            drawPath(
                path = shieldPath,
                color = Color.White,
                style = Stroke(width = h * 0.036f)
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Red crown label (top 32% of shield)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(0.32f)
                    .padding(top = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "INTERSTATE",
                    color = Color.White,
                    fontSize = if (isThreeDigit) 6.5.sp else 7.sp,
                    lineHeight = if (isThreeDigit) 7.sp else 7.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.2.sp,
                    maxLines = 1
                )
            }
            // Route number centered inside blue body (bottom 68% of shield)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(0.68f)
                    .offset(y = (-3).dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = number,
                    color = Color.White,
                    fontSize = if (isThreeDigit) 22.sp else 28.sp,
                    lineHeight = if (isThreeDigit) 22.sp else 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun UsRouteShield(
    number: String,
    modifier: Modifier,
    isThreeDigit: Boolean
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pad = w * 0.04f
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(pad, pad),
                size = Size(w - pad * 2, h - pad * 2),
                cornerRadius = CornerRadius(w * 0.24f, w * 0.24f)
            )
            drawRoundRect(
                color = Color.Black,
                topLeft = Offset(pad, pad),
                size = Size(w - pad * 2, h - pad * 2),
                cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
                style = Stroke(width = w * 0.055f)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("US", color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                text = number,
                color = Color.Black,
                fontSize = if (isThreeDigit) 20.sp else 24.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TnStateShield(
    number: String,
    modifier: Modifier,
    isThreeDigit: Boolean
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pad = w * 0.04f
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(pad, pad),
                size = Size(w - pad * 2, h - pad * 2),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
            )
            drawRoundRect(
                color = Color.Black,
                topLeft = Offset(pad, pad),
                size = Size(w - pad * 2, h - pad * 2),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                style = Stroke(width = w * 0.055f)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("TN", color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                text = number,
                color = Color.Black,
                fontSize = if (isThreeDigit) 19.sp else 23.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}
