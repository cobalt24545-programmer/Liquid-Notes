package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.FolderIconKey
import com.example.data.NoteItem
import com.example.data.PaperStyle
import com.example.data.displayTitle
import com.example.data.toMarkdown
import com.example.ui.theme.NotesTheme
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.GlassSurfaceStyle
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioCard
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioSearchBar

fun folderIconVector(key: FolderIconKey): ImageVector = when (key) {
    FolderIconKey.FOLDER -> Icons.Outlined.Folder
    FolderIconKey.WORK -> Icons.Outlined.WorkOutline
    FolderIconKey.PERSONAL -> Icons.Outlined.Person
    FolderIconKey.IDEAS -> Icons.Outlined.Lightbulb
    FolderIconKey.TRAVEL -> Icons.Outlined.Luggage
    FolderIconKey.CHECKLIST -> Icons.Outlined.Checklist
    FolderIconKey.STAR -> Icons.Outlined.StarOutline
    FolderIconKey.BOOK -> Icons.Outlined.MenuBook
}

fun parseColorHex(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

fun shareNoteAsMarkdown(context: Context, note: NoteItem) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, note.displayTitle())
        putExtra(Intent.EXTRA_TEXT, note.toMarkdown())
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share Note"))
}

@Composable
fun GlassCircleActionButton(
    onClick: () -> Unit,
    contentDescription: String,
    icon: ImageVector,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    tint: Color? = null,
    surfaceTint: Color? = null,
    emphasis: GlassEmphasis = GlassEmphasis.Regular,
    enabled: Boolean = true,
    iconSize: Dp = 22.dp,
    visualSize: Dp = 48.dp,
) {
    val palette = NotesTheme.palette
    val iconColor = (tint ?: palette.label).let { if (enabled) it else it.copy(alpha = 0.38f) }
    val tagModifier = if (testTag != null) modifier.testTag(testTag) else modifier

    GlasmioIconButton(
        onClick = onClick,
        modifier = tagModifier.minimumInteractiveComponentSize(),
        backdrop = backdrop ?: LocalGlassBackdrop.current,
        style = GlassSurfaceStyle.Navigation,
        navigationSurfaceColor = surfaceTint,
        enabled = enabled,
        emphasis = emphasis,
        size = visualSize,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconColor,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun GlassCapsuleContainer(
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    material: NavigationGlassMaterial = NavigationGlassMaterial.RegularSmall,
    surfaceTint: Color? = null,
    emphasis: GlassEmphasis = GlassEmphasis.Regular,
    content: @Composable BoxScope.() -> Unit,
) {
    GlassSurface(
        modifier = modifier,
        backdrop = backdrop ?: LocalGlassBackdrop.current,
        shape = ContinuousRoundedRectangle(cornerRadius),
        style = GlassSurfaceStyle.Navigation,
        navigationSurfaceColor = surfaceTint,
        emphasis = emphasis,
        material = material,
        content = content,
    )
}

@Composable
fun GlassPillRow(
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(4.dp),
    content: @Composable RowScope.() -> Unit,
) {
    GlassCapsuleContainer(
        backdrop = backdrop,
        modifier = modifier.heightIn(min = 48.dp),
        cornerRadius = 26.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = horizontalArrangement,
            content = content,
        )
    }
}

@Composable
fun GlassSearchCapsule(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    testTag: String = "search_input",
    onClear: (() -> Unit)? = null,
) {
    var fieldValue by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    var active by remember { mutableStateOf(query.isNotEmpty()) }

    LaunchedEffect(query) {
        if (fieldValue.text != query) {
            fieldValue = TextFieldValue(query, TextRange(query.length))
        }
        if (query.isNotEmpty() && !active) {
            active = true
        }
    }

    GlasmioSearchBar(
        query = fieldValue,
        onQueryChange = { next ->
            fieldValue = next
            if (next.text != query) {
                onQueryChange(next.text)
            }
        },
        active = active,
        onActiveChange = { active = it },
        onClose = {
            fieldValue = TextFieldValue("")
            active = false
            onQueryChange("")
            onClear?.invoke()
        },
        placeholder = placeholder,
        closeContentDescription = "Clear search",
        modifier = modifier
            .height(48.dp)
            .testTag(testTag),
        backdrop = backdrop ?: LocalGlassBackdrop.current,
        style = GlassSurfaceStyle.Navigation,
        controlHeight = 48.dp,
        searchIconSize = 18.dp,
    )
}

@Composable
fun GlassTextActionButton(
    label: String,
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    tint: Color? = null,
    surfaceTint: Color? = null,
    emphasis: GlassEmphasis = GlassEmphasis.Regular,
    destructive: Boolean = false,
) {
    val palette = NotesTheme.palette
    val textColor = when {
        destructive -> palette.destructive
        tint != null -> tint
        else -> palette.accent
    }
    val base = if (testTag != null) modifier.testTag(testTag) else modifier
    GlasmioButton(
        onClick = onClick,
        modifier = base
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp),
        backdrop = backdrop ?: LocalGlassBackdrop.current,
        style = GlassSurfaceStyle.Navigation,
        navigationSurfaceColor = surfaceTint,
        emphasis = emphasis,
        size = GlasmioButtonSize.Medium,
        destructive = destructive,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GlassActionButton(
    label: String,
    onClick: () -> Unit,
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    contentColor: Color? = null,
    surfaceTint: Color? = null,
    emphasis: GlassEmphasis = GlassEmphasis.Regular,
    destructive: Boolean = false,
    enabled: Boolean = true,
    size: GlasmioButtonSize = GlasmioButtonSize.Large,
    testTag: String? = null,
) {
    val palette = NotesTheme.palette
    val resolvedContentColor = when {
        contentColor != null -> contentColor
        destructive -> palette.destructive
        emphasis == GlassEmphasis.Prominent && surfaceTint != null ->
            if (palette.isDark) Color(0xFF1C1600) else Color.White
        else -> palette.label
    }
    val resolvedModifier = (if (testTag != null) modifier.testTag(testTag) else modifier)
        .minimumInteractiveComponentSize()
        .heightIn(min = 48.dp)

    GlasmioButton(
        onClick = onClick,
        modifier = resolvedModifier,
        backdrop = backdrop ?: LocalGlassBackdrop.current,
        style = GlassSurfaceStyle.Navigation,
        navigationSurfaceColor = surfaceTint,
        enabled = enabled,
        emphasis = emphasis,
        size = size,
        destructive = destructive,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint ?: resolvedContentColor,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = resolvedContentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PaperStyleBackdrop(
    paperStyle: PaperStyle,
    modifier: Modifier = Modifier,
    topOffsetDp: Dp = 0.dp,
) {
    val palette = NotesTheme.palette
    Box(modifier = modifier.background(palette.paper)) {
        if (paperStyle != PaperStyle.PLAIN) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val lineColor = palette.ruledLine.copy(alpha = if (palette.isDark) 0.55f else 0.72f)
                val stroke = 1.dp.toPx()
                val startY = topOffsetDp.toPx()
                val spacing = when (paperStyle) {
                    PaperStyle.RULED_NARROW -> 24.dp.toPx()
                    PaperStyle.RULED_MEDIUM -> 32.dp.toPx()
                    PaperStyle.RULED_WIDE -> 42.dp.toPx()
                    PaperStyle.GRID_SMALL -> 20.dp.toPx()
                    PaperStyle.GRID_MEDIUM -> 30.dp.toPx()
                    PaperStyle.PLAIN -> 0f
                }
                if (spacing > 0f) {
                    var y = startY
                    while (y < size.height) {
                        drawLine(
                            color = lineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke,
                        )
                        y += spacing
                    }
                    if (paperStyle == PaperStyle.GRID_SMALL || paperStyle == PaperStyle.GRID_MEDIUM) {
                        var x = spacing
                        while (x < size.width) {
                            drawLine(
                                color = lineColor,
                                start = Offset(x, startY.coerceAtLeast(0f)),
                                end = Offset(x, size.height),
                                strokeWidth = stroke,
                            )
                            x += spacing
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoteRowIconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(ContinuousRoundedRectangle(8.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun GlassStatusBanner(
    message: String,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = NotesTheme.palette
    val bannerContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.label,
            )
        }
    }
    if (backdrop != null) {
        GlasmioCard(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .testTag("status_banner"),
            backdrop = backdrop,
            onClick = onDismiss,
        ) {
            bannerContent()
        }
    } else {
        androidx.compose.material3.Surface(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .testTag("status_banner"),
            shape = ContinuousRoundedRectangle(22.dp),
            color = palette.elevatedCard.copy(alpha = 0.96f),
            shadowElevation = 10.dp,
            onClick = onDismiss,
        ) {
            bannerContent()
        }
    }
}
