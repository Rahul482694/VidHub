package com.rahul.vidhub.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.mpv.MpvEngine
import com.rahul.vidhub.ui.AppearanceControls
import com.rahul.vidhub.ui.UiSettings
import com.rahul.vidhub.ui.displayNameFor
import java.io.File

// ---------------------------------------------------------------------- Video

@Composable
internal fun VideoSheet(
    engine: MpvEngine,
    prefs: Prefs,
    settings: UiSettings,
    aspectLabels: List<String>,
    aspectIndex: Int,
    onAspect: (Int) -> Unit,
    onScreenshot: (String) -> Unit
) {
    val context = LocalContext.current
    var resetKey by remember { mutableIntStateOf(0) }
    var rotate by remember { mutableIntStateOf(engine.getInt("video-rotate", 0)) }
    var aspect by remember { mutableIntStateOf(aspectIndex) }

    val pickShader = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            runCatching {
                val dir = File(context.filesDir, "mpv/shaders").apply { mkdirs() }
                val name = displayNameFor(context, u).ifBlank { "shader.glsl" }
                val out = File(dir, name)
                context.contentResolver.openInputStream(u)!!.use { i -> out.outputStream().use { i.copyTo(it) } }
                engine.cmd("change-list", "glsl-shaders", "append", out.path)
                Toast.makeText(context, "Shader added: $name", Toast.LENGTH_SHORT).show()
            }.onFailure { Toast.makeText(context, "Couldn't load that shader", Toast.LENGTH_SHORT).show() }
        }
    }

    SheetColumn("Video") {
        val vids = engine.tracks.filter { it.type == "video" }
        if (vids.size > 1) {
            Section("Video track")
            vids.forEach { t -> TrackRow(t.label, t.selected) { engine.selectVideo(t.id) } }
        }

        Section("Picture")
        key(resetKey) {
            PropSlider(engine, "Brightness", "brightness", -100f..100f, 0f, isInt = true)
            PropSlider(engine, "Contrast", "contrast", -100f..100f, 0f, isInt = true)
            PropSlider(engine, "Saturation", "saturation", -100f..100f, 0f, isInt = true)
            PropSlider(engine, "Gamma", "gamma", -100f..100f, 0f, isInt = true)
            PropSlider(engine, "Hue", "hue", -100f..100f, 0f, isInt = true)
        }
        TextButton(onClick = {
            listOf("brightness", "contrast", "saturation", "gamma", "hue").forEach { engine.setString(it, "0") }
            resetKey++
        }) { Text("Reset picture") }

        Section("Size and position")
        Text("Aspect ratio", style = MaterialTheme.typography.bodyMedium)
        Choices(aspectLabels, aspectLabels[aspect]) { aspect = aspectLabels.indexOf(it); onAspect(aspect) }
        key(resetKey) {
            PropSlider(engine, "Zoom", "video-zoom", -1f..3f, 0f)
            PropSlider(engine, "Pan horizontal", "video-pan-x", -1f..1f, 0f)
            PropSlider(engine, "Pan vertical", "video-pan-y", -1f..1f, 0f)
        }
        Text("Rotate", style = MaterialTheme.typography.bodyMedium)
        Choices(listOf("0°", "90°", "180°", "270°"), "${rotate}°") {
            rotate = it.removeSuffix("°").toInt()
            engine.setString("video-rotate", rotate.toString())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { engine.cmd("vf", "toggle", "hflip") }) { Text("Mirror") }
            OutlinedButton(onClick = { engine.cmd("vf", "toggle", "vflip") }) { Text("Flip") }
            OutlinedButton(onClick = {
                listOf("video-zoom", "video-pan-x", "video-pan-y").forEach { engine.setString(it, "0") }
                resetKey++
            }) { Text("Reset view") }
        }
        Text(
            "Mirror and flip are filters, so they need the Software decoder or MediaCodec copy mode.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Section("Quality")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { engine.cmd("apply-profile", "fast") }) { Text("Fast") }
            OutlinedButton(onClick = { engine.cmd("apply-profile", "default") }) { Text("Default") }
            OutlinedButton(onClick = { engine.cmd("apply-profile", "gpu-hq") }) { Text("High quality") }
        }
        val scalers = listOf("bilinear", "bicubic_fast", "spline36", "lanczos", "ewa_lanczos", "ewa_lanczossharp")
        PropChoices(engine, "Upscaling", "scale", scalers)
        PropChoices(engine, "Downscaling", "dscale", scalers)
        PropChoices(engine, "Chroma scaling", "cscale", scalers)
        PropSwitch(engine, "Debanding", "deband", "Smooths color banding in gradients")
        PropSwitch(engine, "Deinterlace", "deinterlace")
        PropSwitch(engine, "Smooth motion (interpolation)", "interpolation", "Needs video sync set to display-resample")
        PropChoices(engine, "Video sync", "video-sync", listOf("audio", "display-resample", "display-resample-vdrop", "desync"))
        PropChoices(engine, "Drop frames when slow", "framedrop", listOf("no", "vo", "decoder", "decoder+vo"))

        Section("Color and HDR")
        PropChoices(engine, "HDR tone mapping", "tone-mapping", listOf("auto", "bt.2390", "hable", "mobius", "reinhard", "spline", "clip"))
        PropChoices(engine, "Output levels", "video-output-levels", listOf("auto", "limited", "full"))
        PropSwitch(engine, "Detect HDR peak brightness", "hdr-compute-peak")
        PropSwitch(engine, "Tell the display about HDR", "target-colorspace-hint")

        Section("Shaders (GLSL)")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { pickShader.launch(arrayOf("*/*")) }) { Text("Add shader file") }
            OutlinedButton(onClick = { engine.cmd("change-list", "glsl-shaders", "clr", "") }) { Text("Remove all") }
        }
        Text(
            "Works with mpv .glsl / .hook shaders such as Anime4K or FSRCNNX.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Section("Capture")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onScreenshot("video") }) { Text("Screenshot") }
            OutlinedButton(onClick = { onScreenshot("subtitles") }) { Text("With subtitles") }
        }
        TextButton(onClick = {
            val n = saveDefaults(
                engine, prefs,
                listOf(
                    "brightness", "contrast", "saturation", "gamma", "hue", "scale", "dscale", "cscale", "deband",
                    "deinterlace", "interpolation", "video-sync", "framedrop", "tone-mapping", "video-output-levels"
                )
            )
            Toast.makeText(context, "Saved $n video defaults to mpv.conf", Toast.LENGTH_SHORT).show()
        }) { Text("Save video settings as defaults") }
    }
}

// ---------------------------------------------------------------------- Stats

@Composable
internal fun StatsSheet(engine: MpvEngine, sections: List<Pair<String, List<Pair<String, String>>>>) {
    val context = LocalContext.current
    val text = buildString {
        sections.forEach { (name, rows) ->
            appendLine(name.uppercase())
            rows.forEach { appendLine("${it.first}: ${it.second}") }
            appendLine()
        }
        appendLine("TRACKS")
        engine.tracks.forEach {
            appendLine(
                "${it.type} #${it.id}${if (it.selected) " *" else ""}: ${it.codec ?: "?"}" +
                    (if (it.width > 0) " ${it.width}x${it.height}" else "") +
                    (if (it.fps > 0) " ${"%.3f".format(it.fps)}fps" else "") +
                    (if (it.channels > 0) " ${it.channels}ch" else "") +
                    (if (it.sampleRate > 0) " ${it.sampleRate}Hz" else "") +
                    (if (it.bitrate > 0) " ${it.bitrate / 1000}kbps" else "") +
                    (it.lang?.let { l -> " [$l]" } ?: "") +
                    (it.title?.let { t -> " \"$t\"" } ?: "")
            )
        }
    }
    SheetColumn("Media info and stats") {
        OutlinedButton(onClick = {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("VidHub stats", text))
            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
        }) { Text("Copy all") }
        SelectionContainer {
            Text(
                text.ifBlank { "Nothing is playing yet." },
                style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp)
            )
        }
    }
}

// ---------------------------------------------------------------------- Console + mpv.conf

@Composable
internal fun ConsoleSheet(engine: MpvEngine, prefs: Prefs) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    var conf by remember { mutableStateOf(prefs.mpvConf) }

    SheetColumn("Console and mpv.conf") {
        Choices(listOf("Console", "Log", "mpv.conf"), listOf("Console", "Log", "mpv.conf")[tab]) {
            tab = listOf("Console", "Log", "mpv.conf").indexOf(it)
        }
        when (tab) {
            0 -> {
                Text(
                    "Any mpv command works. Examples: set brightness 20 · cycle pause · get video-codec · " +
                        "add speed 0.1 · show-text hello · vf toggle hflip",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("mpv command") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(onClick = {
                    out = "> $input\n" + engine.runConsole(input) + "\n" + out
                }, enabled = input.isNotBlank()) { Text("Run") }
                if (out.isNotBlank()) {
                    SelectionContainer {
                        Text(out.take(4000), style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp))
                    }
                }
            }

            1 -> {
                val log = (engine.logLines.takeLast(120).ifEmpty { engine.logTail(120) }).joinToString("\n")
                OutlinedButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("mpv log", engine.logTail(400).joinToString("\n")))
                    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                }) { Text("Copy log") }
                SelectionContainer {
                    Text(
                        log.ifBlank { "No log lines yet." },
                        style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 13.sp)
                    )
                }
            }

            else -> {
                Text(
                    "Same format as desktop mpv.conf. Save applies it now where mpv allows, and fully on the next start.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = conf,
                    onValueChange = { conf = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        prefs.mpvConf = conf
                        engine.applyConf(conf)
                        Toast.makeText(context, "mpv.conf saved", Toast.LENGTH_SHORT).show()
                    }) { Text("Save") }
                    OutlinedButton(onClick = { conf = Prefs.DEFAULT_CONF }) { Text("Reset") }
                }
            }
        }
    }
}

@Composable
internal fun AppearanceSheet(settings: UiSettings) {
    SheetColumn("Appearance") {
        Text(
            "Glass here tints the panels over the video. Live blur of the picture isn't possible with mpv's video surface; the library and sheets still blur.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        AppearanceControls(settings)
    }
}
