package com.example.vms.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SansFontFamily
import com.example.ui.theme.VmsColors
import com.example.vms.reports.AiPlate
import com.example.vms.reports.AiReportsEngine

enum class AiPillTone {
    Ok,
    Warn,
    Danger,
    Neutral,
}

@Composable
fun AiEngineGlyph(
    engineId: String,
    tint: Color = AiReportsEngine.ENGINE_BY_ID[engineId]?.color ?: VmsColors.PrimaryBright,
    size: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    val icon = when (engineId) {
        "face" -> Icons.Rounded.FaceRetouchingNatural
        "vehicle" -> Icons.Rounded.DirectionsCar
        "object" -> Icons.Rounded.Category
        "ppe" -> Icons.Rounded.HealthAndSafety
        "area" -> Icons.Rounded.GppMaybe
        "count" -> Icons.Rounded.FormatListNumbered
        "fire" -> Icons.Rounded.LocalFireDepartment
        else -> Icons.Rounded.Category
    }
    Icon(
        imageVector = icon,
        contentDescription = AiReportsEngine.ENGINE_BY_ID[engineId]?.name ?: engineId,
        tint = tint,
        modifier = modifier.size(size),
    )
}

@Composable
fun AiStatusPill(
    text: String,
    tone: AiPillTone,
    modifier: Modifier = Modifier,
) {
    val (bg, border, fg) = when (tone) {
        AiPillTone.Ok -> Triple(
            Color(0x2610B981),
            Color(0x5C34D399),
            VmsColors.Emerald300,
        )
        AiPillTone.Warn -> Triple(
            Color(0x26F5A623),
            Color(0x61F5A623),
            VmsColors.Amber300,
        )
        AiPillTone.Danger -> Triple(
            Color(0x2EEF3A47),
            Color(0x66FF5B66),
            VmsColors.OnPrimaryContainer,
        )
        AiPillTone.Neutral -> Triple(
            Color(0x0FFFFFFF),
            Color(0x1FFFFFFF),
            VmsColors.PillNeutralText,
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(99.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(99.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = fg,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun AiIranPlatePill(
    plate: AiPlate,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(VmsColors.PlateBg)
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = plate.n2,
            color = VmsColors.OnSurface,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
        )
        Text(
            text = plate.letter,
            color = VmsColors.PlateLetter,
            fontFamily = SansFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
        Text(
            text = plate.n3,
            color = VmsColors.OnSurface,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(14.dp)
                .background(Color.White.copy(alpha = 0.14f)),
        )
        Text(
            text = plate.region,
            color = VmsColors.OnSurfaceVariant,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
        )
    }
}

@Composable
fun AiPpeMeter(
    missingCount: Int,
    modifier: Modifier = Modifier,
) {
    val worn = (4 - missingCount).coerceIn(0, 4)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(4) { idx ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (idx < worn) VmsColors.PpeDotOn else Color.White.copy(alpha = 0.14f),
                        ),
                )
            }
        }
        Text(
            text = "$worn/4",
            color = VmsColors.OnSurfaceVariant,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
        )
    }
}
