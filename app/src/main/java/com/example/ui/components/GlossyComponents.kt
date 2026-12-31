package com.example.ui.components

import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.BloodRed
import com.example.ui.theme.ChromeDark
import com.example.ui.theme.ChromeLight
import com.example.ui.theme.ChromeMid
import com.example.ui.theme.Coral
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.DeepAbyss
import com.example.ui.theme.ElevatedNavy
import com.example.ui.theme.FireOrange
import com.example.ui.theme.LampAmberDeep
import com.example.ui.theme.LampShadowBrown
import com.example.ui.theme.LampYellow
import com.example.ui.theme.LampYellowLight
import com.example.ui.theme.MetalManiaFontFamily
import com.example.ui.theme.NightIndigo
import com.example.ui.theme.SoftBlueGrey
import com.example.ui.theme.SurfacePoster
import com.example.ui.theme.Tosca
import com.example.ui.theme.ToscaDeep
import com.example.ui.theme.ToscaLight
import com.example.ui.theme.UnboundedFontFamily
import com.example.ui.theme.WarmWhite

/**
 * Optional callback invoked on every button press to play crisp button feedback SFX.
 */
val LocalButtonClickSfx = compositionLocalOf<() -> Unit> { {} }

enum class GlossyVariant { GOLD, TOSCA, CORAL, NIGHT }

/**
 * Metal Storm 3D steel-rimmed capsule button with bottom shadow lip and sheen highlight.
 */
@Composable
fun GlossyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: GlossyVariant = GlossyVariant.GOLD,
    icon: ELFlowIconType? = null,
    enabled: Boolean = true,
    testTag: String = "",
    minHeight: Dp = 54.dp,
) {
    val playClickSfx = LocalButtonClickSfx.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (pressed && enabled) 5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "btn_offset",
    )

    val colors = when (variant) {
        GlossyVariant.GOLD -> ButtonColors(LampYellow, LampAmberDeep, LampShadowBrown, DeepAbyss, LampYellowLight)
        GlossyVariant.TOSCA -> ButtonColors(ToscaLight, Tosca, ToscaDeep, DeepAbyss, ChromeLight)
        GlossyVariant.CORAL -> ButtonColors(Coral, BloodRed, CoralDeep, WarmWhite, ChromeLight)
        GlossyVariant.NIGHT -> ButtonColors(ElevatedNavy, NightIndigo, DeepAbyss, WarmWhite, ChromeMid)
    }

    val shape = RoundedCornerShape(26.dp)
    val alpha = if (enabled) 1f else 0.45f

    Box(
        modifier = modifier
            .heightIn(min = minHeight + 5.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = {
                    playClickSfx()
                    onClick()
                },
            ),
    ) {
        // 3D base lip shadow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .offset(y = 5.dp)
                .clip(shape)
                .background(colors.shadow.copy(alpha = alpha)),
        )
        // Main chrome-bordered button face
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .offset(y = pressOffset)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        0f to colors.top.copy(alpha = alpha),
                        1f to colors.bot.copy(alpha = alpha),
                    ),
                )
                .border(
                    width = 1.6.dp,
                    brush = Brush.verticalGradient(
                        listOf(colors.border.copy(alpha = 0.85f * alpha), ChromeDark.copy(alpha = alpha)),
                    ),
                    shape = shape,
                )
                .drawBehind {
                    val sheenX = size.width * 0.08f
                    val sheenW = size.width * 0.84f
                    val sheenY = size.height * 0.10f
                    val sheenH = size.height * 0.17f
                    val sheenAlpha = if (variant == GlossyVariant.NIGHT) 0.14f else 0.36f
                    drawRoundRect(
                        color = Color.White.copy(alpha = sheenAlpha * alpha),
                        topLeft = Offset(sheenX, sheenY),
                        size = Size(sheenW, sheenH),
                        cornerRadius = CornerRadius(sheenH / 2f, sheenH / 2f),
                    )
                }
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (icon != null) {
                    ELFlowIcon(type = icon, size = 20.dp, tint = colors.content.copy(alpha = alpha))
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.content.copy(alpha = alpha),
                    maxLines = 1,
                )
            }
        }
    }
}

private data class ButtonColors(
    val top: Color,
    val bot: Color,
    val shadow: Color,
    val content: Color,
    val border: Color,
)

/**
 * Circular chrome-rimmed icon button (>= 48dp touch target).
 */
@Composable
fun GlossyIconButton(
    icon: ELFlowIconType,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = WarmWhite,
    containerColor: Color = NightIndigo.copy(alpha = 0.92f),
    testTag: String = "",
) {
    val playClickSfx = LocalButtonClickSfx.current
    Surface(
        onClick = {
            playClickSfx()
            onClick()
        },
        modifier = modifier
            .size(48.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.5.dp, ChromeMid.copy(alpha = 0.8f)),
        shadowElevation = 6.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            ELFlowIcon(
                type = icon,
                size = 22.dp,
                tint = tint,
            )
        }
    }
}

/**
 * Metal Storm steel card panel with chrome edge.
 */
@Composable
fun PosterPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = ChromeDark,
    backgroundColor: Color = SurfacePoster.copy(alpha = 0.92f),
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    0f to backgroundColor.copy(alpha = 0.95f),
                    1f to DeepAbyss.copy(alpha = 0.94f),
                ),
            )
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    listOf(borderColor.copy(alpha = 0.95f), ChromeDark.copy(alpha = 0.65f)),
                ),
                shape = shape,
            )
            .padding(16.dp),
    ) {
        content()
    }
}

/**
 * Metal Storm Settings Dialog accessible from Title & Song Select:
 * - "Aktifkan kedip di mode sentuh" (default OFF)
 * - "Kurangi kilatan" (accessibility flash reduction)
 * - "Uji ritme" (click track on every note) + manual offset slider (-250 to +250 ms)
 * - Suara & menu SFX toggle
 */
@Composable
fun MetalStormSettingsDialog(
    soundEnabled: Boolean,
    blinkInTouchMode: Boolean,
    reduceFlashes: Boolean,
    rhythmTestMode: Boolean,
    manualOffsetMs: Int,
    onToggleSound: () -> Unit,
    onToggleBlinkInTouch: (Boolean) -> Unit,
    onToggleReduceFlashes: (Boolean) -> Unit,
    onToggleRhythmTest: (Boolean) -> Unit,
    onManualOffsetChange: (Int) -> Unit,
    onOpenCalibration: () -> Unit,
    onDismiss: () -> Unit,
    volume: Float = 1f,
    onVolume: (Float) -> Unit = {},
    sfxVolume: Float = 1f,
    onSfxVolume: (Float) -> Unit = {},
    onOpenGamepad: () -> Unit = {},
) {
    Dialog(onDismissRequest = onDismiss) {
        PosterPanel(
            borderColor = ChromeLight,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.heightIn(max = 560.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "PENGATURAN",
                        fontFamily = MetalManiaFontFamily,
                        fontSize = 26.sp,
                        color = LampYellow,
                        letterSpacing = 1.2.sp,
                    )
                    GlossyIconButton(
                        icon = ELFlowIconType.CLOSE,
                        contentDescription = "Tutup pengaturan",
                        onClick = onDismiss,
                        containerColor = ElevatedNavy,
                        testTag = "settings_close_button",
                    )
                }

                Text("Audio", color = WarmWhite, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                Text("Musik ${(volume * 100).toInt()}%", color = SoftBlueGrey)
                androidx.compose.material3.Slider(value = volume, onValueChange = onVolume)
                Text("Efek Suara ${(sfxVolume * 100).toInt()}%", color = SoftBlueGrey)
                androidx.compose.material3.Slider(value = sfxVolume, onValueChange = onSfxVolume)

                SettingSwitchRow(
                    title = "Suara & Musik Menu",
                    subtitle = "Musik latar hanya di menu",
                    checked = soundEnabled,
                    onCheckedChange = { onToggleSound() },
                    testTag = "setting_sound_switch",
                )

                SettingSwitchRow(
                    title = "Aktifkan kedip di mode sentuh",
                    subtitle = "Nyalakan kamera & panduan mata saat sentuh",
                    checked = blinkInTouchMode,
                    onCheckedChange = onToggleBlinkInTouch,
                    testTag = "setting_blink_in_touch_switch",
                )

                SettingSwitchRow(
                    title = "Kurangi kilatan",
                    subtitle = "Redupkan petir dan getaran layar",
                    checked = reduceFlashes,
                    onCheckedChange = onToggleReduceFlashes,
                    testTag = "setting_reduce_flashes_switch",
                )

                SettingSwitchRow(
                    title = "Uji ritme",
                    subtitle = "Bunyi klik di setiap not untuk cek sinkron",
                    checked = rhythmTestMode,
                    onCheckedChange = onToggleRhythmTest,
                    testTag = "setting_rhythm_test_switch",
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NightIndigo.copy(alpha = 0.85f))
                        .border(1.dp, ChromeDark, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Geser Offset Manual",
                            style = MaterialTheme.typography.labelMedium,
                            color = WarmWhite,
                        )
                        Text(
                            text = "${if (manualOffsetMs > 0) "+" else ""}$manualOffsetMs ms",
                            fontFamily = UnboundedFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Tosca,
                        )
                    }
                    Slider(
                        value = manualOffsetMs.toFloat(),
                        onValueChange = { onManualOffsetChange(it.toInt()) },
                        valueRange = -250f..250f,
                        colors = SliderDefaults.colors(
                            thumbColor = LampYellow,
                            activeTrackColor = FireOrange,
                            inactiveTrackColor = ChromeDark,
                        ),
                        modifier = Modifier.testTag("settings_offset_slider"),
                    )
                }

                Spacer(Modifier.height(2.dp))
                GlossyButton(
                    text = "Kalibrasi Mata & Latensi",
                    icon = ELFlowIconType.CALIBRATE,
                    variant = GlossyVariant.TOSCA,
                    minHeight = 48.dp,
                    onClick = {
                        onDismiss()
                        onOpenCalibration()
                    },
                    testTag = "settings_calibrate_button",
                )

                androidx.compose.material3.TextButton(
                    onClick = {
                        onDismiss()
                        onOpenGamepad()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Atur Gamepad", color = LampYellow) }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NightIndigo.copy(alpha = 0.72f))
            .border(1.dp, if (checked) Tosca.copy(alpha = 0.65f) else ChromeDark.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = WarmWhite,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = SoftBlueGrey,
                lineHeight = 14.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DeepAbyss,
                checkedTrackColor = Tosca,
                uncheckedThumbColor = ChromeLight,
                uncheckedTrackColor = ElevatedNavy,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}
