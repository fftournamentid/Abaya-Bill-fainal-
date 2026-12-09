package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.pdf.InvoiceCanvasRenderer
import com.example.pdf.InvoiceRenderModel
import com.example.ui.PdfExportUiState
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.LocalReducedMotion
import java.util.Calendar
import java.util.Locale

/**
 * Displays the exact attached Abaya Bill logo unchanged regardless of light/dark/accent theme.
 */
@Composable
fun AbayaLogo(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val base = modifier
        .size(size)
        .clip(RoundedCornerShape(size * 0.24f))
    val finalMod = if (onClick != null) base.clickable(onClick = onClick) else base
    Image(
        painter = painterResource(id = R.drawable.abaya_logo_img),
        contentDescription = "Abaya Bill logo",
        contentScale = ContentScale.Fit,
        modifier = finalMod,
    )
}

@Composable
fun FlatCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalAppColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = containerColor ?: c.surface,
        border = BorderStroke(1.dp, borderColor ?: c.outline),
        onClick = onClick ?: {},
        enabled = onClick != null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            content = content,
        )
    }
}

@Composable
fun LeftAccentRowCard(
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalAppColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
        onClick = onClick ?: {},
        enabled = onClick != null,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(64.dp)
                    .align(Alignment.CenterVertically)
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                content = content,
            )
        }
    }
}

/**
 * Primary flat button with subtle press scale (respects reduced motion) and readable disabled state.
 */
@Composable
fun AppPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color? = null,
    contentColor: Color? = null,
    leadingIcon: ImageVector? = null,
) {
    val c = LocalAppColors.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (!reducedMotion && pressed && enabled) 0.97f else 1f,
        label = "btn_scale",
    )
    val bg = containerColor ?: c.primary
    val fg = contentColor ?: c.onPrimary

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = fg,
            disabledContainerColor = c.disabledFill,
            disabledContentColor = c.disabledText,
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .scale(scale),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
    }
}

/**
 * Redesigned flat modal dialog per Section 3:
 * 20dp radius surface, 24dp padding, clear title + close icon, scrollable body for keyboard,
 * fixed bottom Cancel (left) + Primary Filled (right) row with readable disabled button.
 */
@Composable
fun AppFormDialog(
    title: String,
    confirmText: String,
    confirmEnabled: Boolean = true,
    isDanger: Boolean = false,
    confirmTestTag: String? = null,
    secondaryActionText: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalAppColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .imePadding(),
            shape = RoundedCornerShape(20.dp),
            color = c.surface,
            border = BorderStroke(1.dp, c.outline),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = c.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close dialog",
                            tint = c.mutedText,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = c.outline)
                Spacer(Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content,
                )

                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = c.outline)
                Spacer(Modifier.height(14.dp))

                if (secondaryActionText != null && onSecondaryAction != null) {
                    Button(
                        onClick = onSecondaryAction,
                        enabled = confirmEnabled,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.background,
                            contentColor = c.onBackground,
                            disabledContainerColor = c.disabledFill,
                            disabledContentColor = c.disabledText,
                        ),
                        border = BorderStroke(1.dp, c.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(secondaryActionText, style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Cancel", color = c.mutedText, style = MaterialTheme.typography.titleSmall)
                    }
                    AppPrimaryButton(
                        text = confirmText,
                        onClick = onConfirm,
                        enabled = confirmEnabled,
                        containerColor = if (isDanger) c.danger else c.primary,
                        contentColor = if (isDanger) c.onDanger else c.onPrimary,
                        modifier = if (confirmTestTag != null) Modifier.testTag(confirmTestTag) else Modifier,
                    )
                }
            }
        }
    }
}

/**
 * Redesigned 56dp form input per Section 3:
 * small label above with red *, background-tone fill, 1px neutral border,
 * orange border when focused, hint inside, red helper text on error.
 */
@Composable
fun AppTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    required: Boolean = false,
    errorText: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: (@Composable () -> Unit)? = null,
    testTag: String? = null,
) {
    val c = LocalAppColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = buildAnnotatedString {
                append(label)
                if (required) {
                    withStyle(SpanStyle(color = c.danger, fontWeight = FontWeight.Bold)) {
                        append(" *")
                    }
                }
            },
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (errorText != null) c.danger else c.onSurface,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                if (placeholder.isNotEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = c.mutedText)
                }
            },
            singleLine = singleLine,
            isError = errorText != null,
            keyboardOptions = keyboardOptions,
            trailingIcon = trailingIcon,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.background,
                unfocusedContainerColor = c.background,
                errorContainerColor = c.background,
                focusedBorderColor = c.primary,
                unfocusedBorderColor = c.outline,
                errorBorderColor = c.danger,
                focusedTextColor = c.onBackground,
                unfocusedTextColor = c.onBackground,
                errorTextColor = c.onBackground,
                cursorColor = c.primary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .let { if (testTag != null) it.testTag(testTag) else it },
        )
        if (!errorText.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = errorText,
                style = MaterialTheme.typography.labelSmall,
                color = c.danger,
            )
        }
    }
}

/**
 * Flat choice chip: filled primary (orange) with auto-contrast text when selected,
 * neutral outline when unselected.
 */
@Composable
fun AppChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) c.primary else c.background,
        border = BorderStroke(1.dp, if (selected) c.primary else c.outline),
        modifier = modifier.defaultMinSize(minHeight = 40.dp),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) c.onPrimary else c.onBackground,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun FlatSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag(testTag),
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = c.mutedText,
            )
        },
        leadingIcon = {
            Icon(Icons.Rounded.Search, contentDescription = "Search", tint = c.mutedText)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = c.mutedText)
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = c.surface,
            unfocusedContainerColor = c.surface,
            focusedBorderColor = c.primary,
            unfocusedBorderColor = c.outline,
            focusedTextColor = c.onSurface,
            unfocusedTextColor = c.onSurface,
            cursorColor = c.primary,
        ),
    )
}

@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = c.mutedText,
        modifier = modifier.padding(top = 6.dp, bottom = 4.dp),
    )
}

@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = c.mutedText,
        modifier = modifier.padding(top = 4.dp, bottom = 2.dp),
    )
}

@Composable
fun EmptyPanel(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    FlatCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(c.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = c.primary, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.onSurface, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(description, style = MaterialTheme.typography.bodySmall, color = c.mutedText, textAlign = TextAlign.Center)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                AppPrimaryButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDanger: Boolean = true,
) {
    val c = LocalAppColors.current
    AppFormDialog(
        title = title,
        confirmText = confirmText,
        isDanger = isDanger,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = c.onSurface)
    }
}

/**
 * Renders the full A4 invoice (794 x computedHeight) scaled cleanly to available width.
 * Zero clipping, zero cropping — works identically for both full preview AND Design/Color thumbnails!
 */
@Composable
fun InvoiceA4Canvas(
    model: InvoiceRenderModel,
    modifier: Modifier = Modifier,
    forceStandardA4Aspect: Boolean = false,
) {
    val context = LocalContext.current
    val typeface = remember(context) { InvoiceCanvasRenderer.devanagariTypeface(context) }
    val logicalHeight = remember(model, forceStandardA4Aspect) {
        if (forceStandardA4Aspect) InvoiceCanvasRenderer.BASE_A4_HEIGHT
        else InvoiceCanvasRenderer.computeLogicalHeight(model)
    }
    val aspect = InvoiceCanvasRenderer.LOGICAL_WIDTH / logicalHeight

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(6.dp))
    ) {
        val fullHeight = InvoiceCanvasRenderer.computeLogicalHeight(model)
        val scale = if (forceStandardA4Aspect) {
            minOf(size.width / InvoiceCanvasRenderer.LOGICAL_WIDTH, size.height / fullHeight)
        } else {
            size.width / InvoiceCanvasRenderer.LOGICAL_WIDTH
        }
        val dx = (size.width - InvoiceCanvasRenderer.LOGICAL_WIDTH * scale) / 2f
        drawIntoCanvas { composeCanvas ->
            val native = composeCanvas.nativeCanvas
            native.save()
            if (dx > 0f) native.translate(dx, 0f)
            native.scale(scale, scale)
            InvoiceCanvasRenderer.drawInvoice(native, model, typeface)
            native.restore()
        }
    }
}

@Composable
fun PdfProgressBanner(state: PdfExportUiState) {
    if (state == PdfExportUiState.IDLE) return
    val c = LocalAppColors.current
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = c.surface,
            border = BorderStroke(1.dp, c.outline),
            shadowElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state == PdfExportUiState.GENERATING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = c.primary,
                    )
                    Text("Creating PDF…", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "PDF ready",
                        tint = c.success,
                        modifier = Modifier.size(22.dp),
                    )
                    Text("PDF ready", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                }
            }
        }
    }
}

fun showIsoDatePicker(context: android.content.Context, currentIso: String, onPicked: (String) -> Unit) {
    val parts = currentIso.split("-")
    val cal = Calendar.getInstance()
    val year = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
    val month = (parts.getOrNull(1)?.toIntOrNull()?.minus(1)) ?: cal.get(Calendar.MONTH)
    val day = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)

    DatePickerDialog(
        context,
        { _, y, m, d ->
            onPicked(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d))
        },
        year,
        month,
        day,
    ).show()
}
