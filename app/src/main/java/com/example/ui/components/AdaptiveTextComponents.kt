package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val AdaptiveButtonMinHeight = 48.dp
val AdaptiveButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
val AdaptiveTextButtonPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)

/**
 * Shared auto-sizing text component that shrinks font size (and scales lineHeight proportionally)
 * within [minFontSize]..[maxFontSize] to fit available container width/height before falling back
 * to [overflow] (default [TextOverflow.Ellipsis]).
 *
 * Uses standard [Text] (no SubcomposeLayout), so it is safe inside [IntrinsicSize.Max] rows,
 * buttons, chips, segmented controls, and dialogs.
 */
@Composable
fun AutoSizeText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    maxFontSize: TextUnit = style.fontSize,
    minFontSize: TextUnit = 10.sp,
    stepFactor: Float = 0.92f,
    maxLines: Int = 1,
    softWrap: Boolean = maxLines > 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    textAlign: TextAlign? = null,
    fontWeight: FontWeight? = null
) {
    val resolvedMax = if (maxFontSize.isSp) maxFontSize else 14.sp
    val resolvedMin = if (minFontSize.isSp) {
        minOf(minFontSize.value, resolvedMax.value).sp
    } else {
        resolvedMax
    }
    val lineHeightRatio = if (style.lineHeight.isSp && resolvedMax.value > 0f) {
        (style.lineHeight.value / resolvedMax.value).coerceIn(1.20f, 1.55f)
    } else {
        1.28f
    }

    var currentFontSize by remember(text, resolvedMax, resolvedMin, maxLines) {
        mutableStateOf(resolvedMax)
    }
    var readyToDraw by remember(text, resolvedMax, resolvedMin, maxLines) {
        mutableStateOf(false)
    }
    var lastMeasuredWidth by remember(text, resolvedMax, resolvedMin, maxLines) {
        mutableIntStateOf(0)
    }
    var maxOverflowedWidth by remember(text, resolvedMax, resolvedMin, maxLines) {
        mutableIntStateOf(0)
    }

    val effectiveStyle = style.copy(
        fontSize = currentFontSize,
        lineHeight = (currentFontSize.value * lineHeightRatio).sp,
        fontWeight = fontWeight ?: style.fontWeight
    )

    Text(
        text = text,
        style = effectiveStyle,
        color = color,
        textAlign = textAlign,
        maxLines = maxLines,
        softWrap = softWrap,
        overflow = overflow,
        onTextLayout = { result ->
            val hasOverflow = result.hasVisualOverflow || result.didOverflowWidth || result.didOverflowHeight
            if (hasOverflow && currentFontSize.value > resolvedMin.value + 0.1f) {
                if (result.size.width > maxOverflowedWidth) {
                    maxOverflowedWidth = result.size.width
                }
                val nextSize = (currentFontSize.value * stepFactor).coerceAtLeast(resolvedMin.value)
                if (nextSize < currentFontSize.value - 0.1f) {
                    currentFontSize = nextSize.sp
                } else {
                    currentFontSize = resolvedMin
                    readyToDraw = true
                }
            } else {
                readyToDraw = true
            }
        },
        modifier = modifier
            .onSizeChanged { newSize ->
                if (
                    lastMeasuredWidth > 0 &&
                    newSize.width > lastMeasuredWidth + 4 &&
                    newSize.width > maxOverflowedWidth + 4 &&
                    currentFontSize.value < resolvedMax.value
                ) {
                    currentFontSize = resolvedMax
                    readyToDraw = false
                }
                lastMeasuredWidth = newSize.width
            }
            .drawWithContent {
                if (readyToDraw) drawContent()
            }
    )
}

/**
 * Equal-height horizontal container for sibling buttons or metric tiles.
 * Children should apply `Modifier.weight(1f).fillMaxHeight()` to stay identically aligned.
 */
@Composable
fun EqualHeightButtonRow(
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 10.dp,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun AdaptiveButtonContent(
    text: String,
    textColor: Color = Color.Unspecified,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    iconTint: Color = Color.Unspecified,
    iconSize: Dp = 18.dp,
    isLoading: Boolean = false,
    loadingColor: Color = Color.Unspecified,
    minFontSize: TextUnit = 11.sp
) {
    val hasAdornment = isLoading || leadingIcon != null || trailingIcon != null
    if (!hasAdornment) {
        AutoSizeText(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            minFontSize = minFontSize,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        return
    }

    val resolvedIconTint = if (iconTint != Color.Unspecified) iconTint else LocalContentColor.current
    val resolvedLoadingColor = if (loadingColor != Color.Unspecified) loadingColor else LocalContentColor.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(iconSize),
                strokeWidth = 2.dp,
                color = resolvedLoadingColor
            )
            Spacer(modifier = Modifier.width(6.dp))
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = resolvedIconTint,
                modifier = Modifier.size(iconSize)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        AutoSizeText(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            minFontSize = minFontSize,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = resolvedIconTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Single-line, auto-sizing filled M3 [Button] with uniform minimum height and centered icon+label.
 */
@Composable
fun AdaptiveButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    isLoading: Boolean = false,
    iconSize: Dp = 18.dp,
    minFontSize: TextUnit = 11.sp,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = AdaptiveButtonPadding
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        contentPadding = contentPadding,
        modifier = modifier.heightIn(min = AdaptiveButtonMinHeight)
    ) {
        AdaptiveButtonContent(
            text = text,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            iconSize = iconSize,
            isLoading = isLoading,
            minFontSize = minFontSize
        )
    }
}

/**
 * Single-line, auto-sizing M3 [OutlinedButton] matching [AdaptiveButton] height and padding.
 */
@Composable
fun AdaptiveOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    iconTint: Color = Color.Unspecified,
    textColor: Color = Color.Unspecified,
    iconSize: Dp = 18.dp,
    minFontSize: TextUnit = 11.sp,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    contentPadding: PaddingValues = AdaptiveButtonPadding
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        contentPadding = contentPadding,
        modifier = modifier.heightIn(min = AdaptiveButtonMinHeight)
    ) {
        AdaptiveButtonContent(
            text = text,
            textColor = textColor,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            iconTint = iconTint,
            iconSize = iconSize,
            minFontSize = minFontSize
        )
    }
}

/**
 * Single-line, auto-sizing M3 [TextButton] with 48.dp minimum touch height and consistent padding.
 */
@Composable
fun AdaptiveTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textColor: Color = Color.Unspecified,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    iconTint: Color = textColor,
    iconSize: Dp = 16.dp,
    minFontSize: TextUnit = 11.sp,
    contentPadding: PaddingValues = AdaptiveTextButtonPadding
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = contentPadding,
        modifier = modifier.defaultMinSize(minHeight = AdaptiveButtonMinHeight)
    ) {
        AdaptiveButtonContent(
            text = text,
            textColor = textColor,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            iconTint = iconTint,
            iconSize = iconSize,
            minFontSize = minFontSize
        )
    }
}

/**
 * Single-line, auto-sizing M3 [FilterChip] that avoids vertical clipping or line-wrapping.
 */
@Composable
fun AdaptiveFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingIconDescription: String? = null,
    minFontSize: TextUnit = 10.sp
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            AutoSizeText(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                minFontSize = minFontSize,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = leadingIcon?.let { icon ->
            {
                Icon(
                    imageVector = icon,
                    contentDescription = leadingIconDescription,
                    modifier = Modifier.size(16.dp)
                )
            }
        },
        modifier = modifier
    )
}

/**
 * Single-line, auto-sizing label for M3 [SegmentedButton] items so sibling tabs stay equal height.
 */
@Composable
fun SegmentedButtonLabel(
    text: String,
    modifier: Modifier = Modifier,
    minFontSize: TextUnit = 9.5.sp
) {
    AutoSizeText(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        minFontSize = minFontSize,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = modifier
    )
}

/**
 * Non-clipping single-line pill/tag badge with optional leading icon and balanced vertical padding.
 */
@Composable
fun SingleLineBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    shape: Shape = RoundedCornerShape(8.dp),
    border: BorderStroke? = null,
    horizontalPadding: Dp = 9.dp,
    verticalPadding: Dp = 4.dp,
    minFontSize: TextUnit = 10.sp,
    textStyle: TextStyle = MaterialTheme.typography.labelSmall
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = shape,
        border = border
    ) {
        Row(
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            AutoSizeText(
                text = text,
                style = textStyle,
                color = contentColor,
                minFontSize = minFontSize,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
