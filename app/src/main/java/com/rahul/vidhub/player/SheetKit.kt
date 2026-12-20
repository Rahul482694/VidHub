package com.rahul.vidhub.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.mpv.MpvEngine
import com.rahul.vidhub.ui.LabeledSlider
import com.rahul.vidhub.ui.SwitchRow
import java.util.Locale

/** Scrollable sheet body with a title. */
@Composable
internal fun SheetColumn(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        content()
    }
}

@Composable
internal fun MenuRow(icon: ImageVector, title: String, subtitle: String? = null, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = if (subtitle != null) {
            { Text(subtitle) }
        } else {
            null
        },
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

/** Slider bound to an mpv property. Values go through the string form so int and double options both work. */
@Composable
internal fun PropSlider(
    engine: MpvEngine,
    label: String,
    prop: String,
    range: ClosedFloatingPointRange<Float>,
    default: Float,
    isInt: Boolean = false,
    unit: String = "",
    steps: Int = 0
) {
    var v by remember(prop) {
        mutableFloatStateOf(engine.getString(prop)?.toFloatOrNull() ?: default)
    }
    LabeledSlider(
        label = label,
        valueText = (if (isInt) "${v.toInt()}" else String.format(Locale.US, "%.2f", v)) + unit,
        value = v.coerceIn(range),
        range = range,
        onChange = {
            v = it
            engine.setString(
                prop,
                if (isInt) it.toInt().toString() else String.format(Locale.US, "%.3f", it)
            )
        },
        steps = steps
    )
}

@Composable
internal fun PropSwitch(engine: MpvEngine, label: String, prop: String, subtitle: String? = null) {
    var on by remember(prop) {
        mutableStateOf(engine.getString(prop).let { it == "yes" || it == "true" })
    }
    SwitchRow(label, subtitle, on) {
        on = it
        engine.setString(prop, if (it) "yes" else "no")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Choices(options: List<String>, selected: String?, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(o) })
        }
    }
}

/** Chips bound to an mpv property; each option is the literal value sent to mpv. */
@Composable
internal fun PropChoices(engine: MpvEngine, label: String, prop: String, options: List<String>) {
    var cur by remember(prop) { mutableStateOf(engine.getString(prop)) }
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Choices(options, cur) {
        cur = it
        engine.setString(prop, it)
    }
}

@Composable
internal fun Section(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp)
    )
}

/** Writes the current value of each property into mpv.conf so it becomes the default next time. */
internal fun saveDefaults(engine: MpvEngine, prefs: Prefs, props: List<String>): Int {
    val lines = prefs.mpvConf.lines().toMutableList()
    var saved = 0
    for (p in props) {
        val v = engine.getString(p)?.takeIf { it.isNotBlank() } ?: continue
        lines.removeAll { it.trim().substringBefore('=').trim() == p }
        lines += "$p=$v"
        saved++
    }
    prefs.mpvConf = lines.joinToString("\n").trim() + "\n"
    return saved
}
