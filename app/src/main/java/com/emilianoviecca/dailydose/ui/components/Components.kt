package com.emilianoviecca.dailydose.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilianoviecca.dailydose.ui.theme.CardBorder
import com.emilianoviecca.dailydose.ui.theme.CoolMist
import com.emilianoviecca.dailydose.ui.theme.CyanGradient
import com.emilianoviecca.dailydose.ui.theme.DD
import com.emilianoviecca.dailydose.ui.theme.ElectricCyan
import com.emilianoviecca.dailydose.ui.theme.MidnightAbyss
import com.emilianoviecca.dailydose.ui.theme.PureIce
import com.emilianoviecca.dailydose.ui.theme.SlateNavy
import com.emilianoviecca.dailydose.ui.theme.SpaceGrotesk
import com.emilianoviecca.dailydose.ui.theme.SteelBlue
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

val itDate: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ITALY)
val itDayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ITALY)
val itLongDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALY)

fun LocalDate.it(): String = format(itDate)

/** Card "glass-tech": sfondo Slate Navy, bordo ciano sottile, angoli 20dp. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    border: Color = CardBorder,
    background: Color = SlateNavy,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(BorderStroke(1.dp, border), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

/** CTA principale full-width con gradiente ciano → blu e testo scuro. */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(shape)
            .background(if (enabled) CyanGradient else Brush.linearGradient(listOf(SteelBlue, SteelBlue)))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) { leading(); Spacer(Modifier.width(8.dp)) }
            Text(text, color = if (enabled) MidnightAbyss else CoolMist, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = DD.h2, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun ddFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = SlateNavy,
    unfocusedContainerColor = SlateNavy,
    disabledContainerColor = SlateNavy,
    errorContainerColor = SlateNavy,
    focusedBorderColor = ElectricCyan,
    unfocusedBorderColor = Color.Transparent,
    disabledBorderColor = Color.Transparent,
    focusedLabelColor = ElectricCyan,
    unfocusedLabelColor = CoolMist,
    disabledLabelColor = CoolMist,
    disabledTextColor = PureIce,
    cursorColor = ElectricCyan,
    disabledTrailingIconColor = CoolMist,
    unfocusedTrailingIconColor = CoolMist,
)

/** Campo di testo con lo stile di DailyDose (altezza 52dp+, sfondo Slate Navy, focus ciano). */
@Composable
fun DDTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    supporting: String? = null,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    singleLine: Boolean = true,
    placeholder: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        isError = isError,
        singleLine = singleLine,
        shape = RoundedCornerShape(14.dp),
        colors = ddFieldColors(),
        keyboardOptions = keyboardOptions,
        placeholder = if (placeholder != null) ({ Text(placeholder, color = CoolMist) }) else null,
        supportingText = if (supporting != null) ({ Text(supporting) }) else null,
        trailingIcon = trailing,
        textStyle = DD.body.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
    )
}

/** Campo data in sola lettura che apre il DatePicker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    date: LocalDate?,
    onDate: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    clearable: Boolean = false,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = date?.it() ?: "",
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text(label) },
            isError = isError,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = ddFieldColors(),
            textStyle = DD.body.copy(fontFeatureSettings = "tnum"),
            trailingIcon = {
                if (clearable && date != null) {
                    IconButton(onClick = { onDate(null) }) { Icon(Icons.Filled.Close, contentDescription = "Cancella $label") }
                } else Icon(Icons.Filled.CalendarMonth, contentDescription = null)
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                .semantics { contentDescription = "$label: ${date?.it() ?: "non impostata"}. Tocca per scegliere" },
        )
        // Strato cliccabile sopra il campo disabilitato
        Box(
            Modifier.matchParentSize()
                .padding(end = if (clearable && date != null) 52.dp else 0.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClickLabel = "Scegli $label") { open = true }
        )
    }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (date ?: LocalDate.now()).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Annulla") } },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun Modifier.matchParentSize(): Modifier = this.then(Modifier.fillMaxWidth().height(58.dp))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(initial: LocalTime, title: String, onDismiss: () -> Unit, onConfirm: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SteelBlue,
        title = { Text(title, style = DD.h2) },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

/** Chip-pillola selezionabile (giorni, momenti, filtri). */
@Composable
fun PillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 0.dp,
    leading: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(50)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (selected) CyanGradient else Brush.linearGradient(listOf(SlateNavy, SlateNavy)))
            .border(1.dp, if (selected) Color.Transparent else SteelBlue, shape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = "$text, ${if (selected) "selezionato" else "non selezionato"}" }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.then(if (minWidth > 0.dp) Modifier.width(minWidth) else Modifier), horizontalArrangement = Arrangement.Center) {
            leading?.invoke()
            Text(text, color = if (selected) MidnightAbyss else PureIce, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

/** Avatar: foto profilo oppure iniziale su gradiente. */
@Composable
fun Avatar(photoPath: String?, name: String, size: Dp, modifier: Modifier = Modifier, version: Int = 0) {
    val bmp = remember(photoPath, version) {
        photoPath?.let { p -> runCatching { if (File(p).exists()) BitmapFactory.decodeFile(p)?.asImageBitmap() else null }.getOrNull() }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size).clip(CircleShape)
            .border(2.dp, ElectricCyan, CircleShape)
            .background(if (bmp == null) CyanGradient else Brush.linearGradient(listOf(SlateNavy, SlateNavy))),
    ) {
        if (bmp != null) Image(bmp, contentDescription = "Foto profilo", contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        else Text(
            name.trim().firstOrNull()?.uppercase() ?: "D",
            color = MidnightAbyss, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp,
        )
    }
}

@Composable
fun TimeChip(time: String, label: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(SteelBlue)
            .clickable(role = Role.Button, onClickLabel = "Cambia orario $label", onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(Icons.Filled.Schedule, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(time, style = DD.caption.copy(color = PureIce, fontWeight = FontWeight.SemiBold))
    }
}

@Composable
fun EmptyState(title: String, subtitle: String, modifier: Modifier = Modifier) {
    GlassCard(modifier.fillMaxWidth()) {
        Text(title, style = DD.body.copy(fontWeight = FontWeight.SemiBold))
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = DD.caption)
    }
}
