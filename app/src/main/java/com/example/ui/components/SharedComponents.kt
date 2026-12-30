package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.AvatarPreset
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.CreamSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SageGreen
import com.example.ui.theme.TomatoApricot
import com.example.ui.theme.TomatoDeep
import com.example.ui.theme.TomatoRed
import com.example.ui.theme.TomatoWarm

/**
 * Expressionless twin-tomato emblem (strictly NO eyes, NO mouth, NO facial features).
 * Two overlapping warm tomatoes with minimal sage green stems representing two study partners.
 */
@Composable
fun TwinTomatoEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Work Together 双人番茄图标" }
    ) {
        val w = this.size.width
        val h = this.size.height

        // Left tomato (slightly behind, warmer apricot-coral hue)
        val leftCenter = Offset(w * 0.36f, h * 0.58f)
        val leftRadiusX = w * 0.28f
        val leftRadiusY = h * 0.26f
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(TomatoWarm, TomatoRed),
                center = Offset(leftCenter.x - leftRadiusX * 0.2f, leftCenter.y - leftRadiusY * 0.2f),
                radius = leftRadiusX * 1.5f
            ),
            topLeft = Offset(leftCenter.x - leftRadiusX, leftCenter.y - leftRadiusY),
            size = Size(leftRadiusX * 2f, leftRadiusY * 2f)
        )

        // Subtle cream gap stroke separating overlapping tomatoes cleanly
        val rightCenter = Offset(w * 0.63f, h * 0.60f)
        val rightRadiusX = w * 0.30f
        val rightRadiusY = h * 0.28f
        drawOval(
            color = CreamBackground,
            topLeft = Offset(rightCenter.x - rightRadiusX - w * 0.032f, rightCenter.y - rightRadiusY - h * 0.032f),
            size = Size((rightRadiusX + w * 0.032f) * 2f, (rightRadiusY + h * 0.032f) * 2f)
        )

        // Right tomato (primary tomato red)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(TomatoRed, TomatoDeep),
                center = Offset(rightCenter.x - rightRadiusX * 0.18f, rightCenter.y - rightRadiusY * 0.22f),
                radius = rightRadiusX * 1.6f
            ),
            topLeft = Offset(rightCenter.x - rightRadiusX, rightCenter.y - rightRadiusY),
            size = Size(rightRadiusX * 2f, rightRadiusY * 2f)
        )

        // Soft glossy highlight arcs (pure geometric polish, zero face features)
        drawArc(
            color = Color.White.copy(alpha = 0.26f),
            startAngle = 205f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = Offset(leftCenter.x - leftRadiusX * 0.72f, leftCenter.y - leftRadiusY * 0.72f),
            size = Size(leftRadiusX * 1.44f, leftRadiusY * 1.44f),
            style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color.White.copy(alpha = 0.28f),
            startAngle = 205f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = Offset(rightCenter.x - rightRadiusX * 0.72f, rightCenter.y - rightRadiusY * 0.72f),
            size = Size(rightRadiusX * 1.44f, rightRadiusY * 1.44f),
            style = Stroke(width = w * 0.034f, cap = StrokeCap.Round)
        )

        // Left leafy stem
        val leftStem = Path().apply {
            moveTo(leftCenter.x, leftCenter.y - leftRadiusY * 0.85f)
            quadraticTo(leftCenter.x - w * 0.10f, leftCenter.y - leftRadiusY * 1.32f, leftCenter.x - w * 0.15f, leftCenter.y - leftRadiusY * 0.92f)
            quadraticTo(leftCenter.x - w * 0.05f, leftCenter.y - leftRadiusY * 0.80f, leftCenter.x, leftCenter.y - leftRadiusY * 0.85f)
            moveTo(leftCenter.x, leftCenter.y - leftRadiusY * 0.85f)
            quadraticTo(leftCenter.x + w * 0.08f, leftCenter.y - leftRadiusY * 1.35f, leftCenter.x + w * 0.13f, leftCenter.y - leftRadiusY * 0.95f)
            quadraticTo(leftCenter.x + w * 0.04f, leftCenter.y - leftRadiusY * 0.82f, leftCenter.x, leftCenter.y - leftRadiusY * 0.85f)
        }
        drawPath(leftStem, color = SageGreen)
        drawLine(
            color = SageGreen,
            start = Offset(leftCenter.x, leftCenter.y - leftRadiusY * 0.88f),
            end = Offset(leftCenter.x - w * 0.02f, leftCenter.y - leftRadiusY * 1.34f),
            strokeWidth = w * 0.04f,
            cap = StrokeCap.Round
        )

        // Right leafy stem
        val rightStem = Path().apply {
            moveTo(rightCenter.x, rightCenter.y - rightRadiusY * 0.85f)
            quadraticTo(rightCenter.x - w * 0.11f, rightCenter.y - rightRadiusY * 1.32f, rightCenter.x - w * 0.16f, rightCenter.y - rightRadiusY * 0.92f)
            quadraticTo(rightCenter.x - w * 0.05f, rightCenter.y - rightRadiusY * 0.80f, rightCenter.x, rightCenter.y - rightRadiusY * 0.85f)
            moveTo(rightCenter.x, rightCenter.y - rightRadiusY * 0.85f)
            quadraticTo(rightCenter.x + w * 0.10f, rightCenter.y - rightRadiusY * 1.34f, rightCenter.x + w * 0.16f, rightCenter.y - rightRadiusY * 0.92f)
            quadraticTo(rightCenter.x + w * 0.05f, rightCenter.y - rightRadiusY * 0.80f, rightCenter.x, rightCenter.y - rightRadiusY * 0.85f)
        }
        drawPath(rightStem, color = SageGreen)
        drawLine(
            color = SageGreen,
            start = Offset(rightCenter.x, rightCenter.y - rightRadiusY * 0.88f),
            end = Offset(rightCenter.x + w * 0.025f, rightCenter.y - rightRadiusY * 1.34f),
            strokeWidth = w * 0.042f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Full-span horizontal gradient "Work Together" title with generous vertical/horizontal padding
 * so letter edges and the descender of 'g' are never clipped.
 */
@Composable
fun WorkTogetherGradientTitle(modifier: Modifier = Modifier) {
    val gradientBrush = Brush.linearGradient(
        colors = listOf(TomatoRed, TomatoWarm, TomatoApricot)
    )
    Box(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Work Together",
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 36.sp,
                lineHeight = 52.sp,
                letterSpacing = 0.2.sp,
                brush = gradientBrush,
                platformStyle = PlatformTextStyle(includeFontPadding = true)
            ),
            modifier = Modifier
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("login_brand_title")
        )
    }
}

/**
 * Circular top-bar icon button with strict 48dp touch target and warm cream pill fill.
 */
@Composable
fun CircularTopActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    containerColor: Color = CreamSurface,
    iconTint: Color = InkPrimary
) {
    val taggedModifier = if (testTag != null) modifier.testTag(testTag) else modifier
    IconButton(
        onClick = onClick,
        modifier = taggedModifier
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(containerColor)
                .border(1.dp, HairlineBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun CreamCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    cornerRadius: Dp = 24.dp,
    borderColor: Color = HairlineBorder,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun AvatarBadge(
    presetId: String,
    localUri: String? = null,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val preset = AvatarPreset.fromId(presetId)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(preset.bgHex))
            .border(1.5.dp, Color(preset.fgHex).copy(alpha = 0.25f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!localUri.isNullOrBlank()) {
            AsyncImage(
                model = localUri,
                contentDescription = "用户头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = preset.symbol,
                fontSize = (size.value * 0.46f).sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
