package com.uwu.animex.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NarrationCard(
    text: String,
    fullText: String,
    isAtmospheric: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val containerColor =
        if (isAtmospheric) {
            Color.Black.copy(alpha = 0.64f)
        } else {
            cs.surfaceContainerHigh.copy(alpha = 0.92f)
        }
    val borderColor =
        if (isAtmospheric) {
            Color.White.copy(alpha = 0.16f)
        } else {
            cs.primary.copy(alpha = 0.42f)
        }
    val textColor = if (isAtmospheric) Color.White else cs.onSurface
    val textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp)
    val fontStyle = if (isAtmospheric) FontStyle.Italic else FontStyle.Normal

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.2.dp, borderColor),
        shadowElevation = if (isAtmospheric) 4.dp else 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp)) {
            Text(
                text = fullText,
                style = textStyle,
                fontStyle = fontStyle,
                color = textColor,
                modifier = Modifier.alpha(0f),
            )
            Text(
                text = text,
                style = textStyle,
                fontStyle = fontStyle,
                color = textColor,
            )
        }
    }
}
