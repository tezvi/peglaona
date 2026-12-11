package com.peglaona.radio.ui.player

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun StreamTitleText(
    title: String?,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign: TextAlign? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    val text = title ?: return
    val interactionModifier = if (onLongClick == null) {
        Modifier
    } else {
        Modifier.combinedClickable(
            onClick = {},
            onLongClick = onLongClick,
            onLongClickLabel = onLongClickLabel,
        )
    }
    Text(
        text = text,
        modifier = modifier
            .basicMarquee(iterations = Int.MAX_VALUE)
            .then(interactionModifier),
        maxLines = 1,
        overflow = TextOverflow.Clip,
        style = style,
        color = color,
        textAlign = textAlign,
    )
}
