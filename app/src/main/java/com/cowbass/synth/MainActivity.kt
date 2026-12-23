package com.cowbass.synth

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.cowbass.synth.audio.DrumId
import com.cowbass.synth.audio.NativeSynth
import com.cowbass.synth.audio.ParamId
import com.cowbass.synth.model.FactoryPresets
import com.cowbass.synth.model.FunkDrumPatterns
import com.cowbass.synth.model.SequencerStep
import com.cowbass.synth.model.SynthParams
import com.cowbass.synth.update.UpdateChecker
import com.cowbass.synth.update.UpdateInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.random.Random

// Studio hardware palette
private val ChassisBg = Color(0xFF090B0E)
private val PanelSurface = Color(0xFF13171F)
private val WellDark = Color(0xFF0D1016)
private val CardSurface = Color(0xFF181D27)
private val BorderSubtle = Color(0xFF252C38)
private val BorderHighlight = Color(0xFF343E4F)

private val AccentAmber = Color(0xFFFFB020)
private val AccentCyan = Color(0xFF22D3EE)
private val AccentCoral = Color(0xFFFB7185)
private val AccentViolet = Color(0xFFA78BFA)

private val TextPrimary = Color(0xFFF1F5F9)
private val TextSecondary = Color(0xFF94A3B8)
private val TextDim = Color(0xFF5B6678)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemBars()
        NativeSynth.start()
        FactoryPresets.all.first().params.applyToEngine()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = ChassisBg, surface = PanelSurface)) {
                CowBassScreen()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onDestroy() {
        NativeSynth.allNotesOff()
        NativeSynth.stop()
        super.onDestroy()
    }
}

@Composable
fun CowBassScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableFloatStateOf(0f) }
    var updateError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        availableUpdate = UpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
    }

    var params by remember { mutableStateOf(FactoryPresets.all.first().params) }
    var selectedPreset by remember { mutableStateOf(FactoryPresets.all.first().name) }
    var baseOctave by remember { mutableIntStateOf(2) } // C2 = MIDI 36
    var activeTab by remember { mutableIntStateOf(0) } // 0=SYNTH, 1=ENV/LFO, 2=SEQUENCER
    var keyboardHeightDp by remember { mutableFloatStateOf(76f) }
    var isResizingKeyboard by remember { mutableStateOf(false) }

    var isPlaying by remember { mutableStateOf(false) }
    var seqEnabled by remember { mutableStateOf(false) }
    var selectedStep by remember { mutableIntStateOf(0) }
    var bpm by remember { mutableIntStateOf(122) }
    var currentStep by remember { mutableIntStateOf(-1) }
    var drumPatternIdx by remember { mutableIntStateOf(1) } // Default: P-Funk
    var drumVolume by remember { mutableFloatStateOf(0.72f) }
    var steps by remember {
        mutableStateOf(
            listOf(
                SequencerStep(true, 0, true),
                SequencerStep(false, 0),
                SequencerStep(true, 0),
                SequencerStep(false, 0),
                SequencerStep(true, 3),
                SequencerStep(false, 0),
                SequencerStep(true, 5),
                SequencerStep(false, 0),
                SequencerStep(true, 0, true),
                SequencerStep(false, 0),
                SequencerStep(true, 7),
                SequencerStep(false, 0),
                SequencerStep(true, 3),
                SequencerStep(false, 0),
                SequencerStep(true, 10),
                SequencerStep(false, 0),
            )
        )
    }

    // Tempo-locked 16th-note clock for both funky drum track and optional bass sequencer
    LaunchedEffect(isPlaying, bpm, baseOctave) {
        if (!isPlaying) {
            currentStep = -1
            NativeSynth.allNotesOff()
            return@LaunchedEffect
        }
        var idx = 0
        while (isPlaying) {
            currentStep = idx
            val step = steps[idx]
            val pattern = FunkDrumPatterns.all[drumPatternIdx]
            val stepMs = (60000f / bpm / 4f).toLong().coerceAtLeast(40L)

            if (pattern.kick[idx] > 0f) NativeSynth.triggerDrum(DrumId.KICK, pattern.kick[idx])
            if (pattern.snare[idx] > 0f) NativeSynth.triggerDrum(DrumId.SNARE, pattern.snare[idx])
            if (pattern.closedHat[idx] > 0f) NativeSynth.triggerDrum(DrumId.CLOSED_HAT, pattern.closedHat[idx])
            if (pattern.openHat[idx] > 0f) NativeSynth.triggerDrum(DrumId.OPEN_HAT, pattern.openHat[idx])

            if (seqEnabled && step.active) {
                val midi = (baseOctave + 1) * 12 + step.noteOffset
                val vel = if (step.accent) 1.0f else 0.72f
                NativeSynth.noteOn(midi, vel)
                delay((stepMs * 0.65f).toLong())
                NativeSynth.noteOff(midi)
                delay((stepMs * 0.35f).toLong())
            } else {
                delay(stepMs)
            }
            idx = (idx + 1) % 16
        }
    }

    fun updateParam(id: Int, value: Float, transform: (SynthParams) -> SynthParams) {
        params = transform(params)
        NativeSynth.setParam(id, value)
    }

    availableUpdate?.let { update ->
        AlertDialog(
            onDismissRequest = { if (!isDownloadingUpdate) availableUpdate = null },
            containerColor = CardSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(
                    "Update Available (${update.latestVersion})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (update.releaseNotes.isNotBlank()) update.releaseNotes
                        else "A newer version of CowSynthBass is available.",
                        fontSize = 12.sp
                    )
                    if (isDownloadingUpdate) {
                        LinearProgressIndicator(
                            progress = { updateProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = AccentCyan,
                            trackColor = BorderSubtle
                        )
                        Text(
                            "Downloading… ${(updateProgress * 100).toInt()}%",
                            color = AccentCyan,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    updateError?.let { err ->
                        Text(err, color = AccentCoral, fontSize = 11.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDownloadingUpdate,
                    onClick = {
                        isDownloadingUpdate = true
                        updateError = null
                        updateProgress = 0f
                        scope.launch {
                            val err = UpdateChecker.downloadAndInstallUpdate(
                                context = context,
                                downloadUrl = update.downloadUrl,
                                onProgress = { p -> updateProgress = p }
                            )
                            isDownloadingUpdate = false
                            if (err != null) {
                                updateError = err
                            } else {
                                availableUpdate = null
                            }
                        }
                    }
                ) {
                    Text(
                        if (isDownloadingUpdate) "Downloading…" else "Update",
                        color = AccentCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                if (!isDownloadingUpdate) {
                    TextButton(onClick = {
                        availableUpdate = null
                        updateError = null
                    }) {
                        Text("Later", color = TextDim)
                    }
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChassisBg)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // 1. Top Studio Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF191E29), PanelSurface)))
                .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Brand emblem
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isPlaying) AccentCyan else AccentAmber)
                    )
                    Text(
                        "COWSYNTHBASS",
                        color = TextPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 1.2.sp
                    )
                }
                Text(
                    "ANALOG BASS SYNTH",
                    color = TextDim,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
            }

            // Preset selector pills
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                FactoryPresets.all.forEach { preset ->
                    val selected = preset.name == selectedPreset
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) Color(0xFF282218) else WellDark)
                            .border(
                                1.dp,
                                if (selected) AccentAmber else BorderSubtle,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                selectedPreset = preset.name
                                params = preset.params
                                params.applyToEngine()
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (selected) AccentAmber else BorderHighlight)
                        )
                        Text(
                            preset.name,
                            color = if (selected) AccentAmber else TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // BPM readout & stepper
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(WellDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(7.dp))
                    .padding(horizontal = 4.dp, vertical = 3.dp)
            ) {
                HardwareBtn("−") { bpm = (bpm - 2).coerceAtLeast(60) }
                Column(
                    modifier = Modifier.width(46.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "$bpm",
                        color = AccentCyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text("BPM", color = TextDim, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                }
                HardwareBtn("+") { bpm = (bpm + 2).coerceAtMost(180) }
            }

            // Transport Play/Stop
            Box(
                modifier = Modifier
                    .size(width = 42.dp, height = 34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (isPlaying) Brush.verticalGradient(listOf(AccentAmber, Color(0xFFD98A00)))
                        else Brush.verticalGradient(listOf(AccentCyan, Color(0xFF0891B2)))
                    )
                    .clickable { isPlaying = !isPlaying },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Stop" else "Play",
                    tint = Color(0xFF090B0E),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // 2. Segmented Mode Tabs + Funky Drum Groove Bar + Octave Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Segmented Tabs
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(WellDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(7.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf("SYNTH", "ENV / LFO", "SEQUENCER").forEachIndexed { index, title ->
                    val selected = activeTab == index
                    val tabColor = when (index) {
                        0 -> AccentAmber
                        1 -> AccentViolet
                        else -> AccentCyan
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (selected) CardSurface else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) tabColor.copy(alpha = 0.65f) else Color.Transparent,
                                RoundedCornerShape(5.dp)
                            )
                            .clickable { activeTab = index }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            title,
                            color = if (selected) tabColor else TextDim,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp
                        )
                    }
                }
            }

            // Drum Groove Strip (scrollable so it never overflows narrower screens)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(7.dp))
                    .background(WellDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    "GROOVE",
                    color = AccentCoral,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp
                )
                FunkDrumPatterns.all.forEachIndexed { idx, pattern ->
                    ToggleChip(pattern.name, drumPatternIdx == idx, AccentCoral) {
                        drumPatternIdx = idx
                        NativeSynth.setParam(ParamId.DRUM_KIT, pattern.kitId.toFloat())
                    }
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    "${(drumVolume * 100).toInt()}%",
                    color = TextSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
                Slider(
                    value = drumVolume,
                    onValueChange = {
                        drumVolume = it
                        NativeSynth.setParam(ParamId.DRUM_VOLUME, it)
                    },
                    valueRange = 0f..1f,
                    modifier = Modifier
                        .width(64.dp)
                        .height(28.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = AccentCoral,
                        activeTrackColor = AccentCoral,
                        inactiveTrackColor = BorderSubtle
                    )
                )
            }

            // Octave selector
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(WellDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(7.dp))
                    .padding(horizontal = 5.dp, vertical = 3.dp)
            ) {
                HardwareBtn("−") { if (baseOctave > 0) baseOctave-- }
                Text(
                    "C$baseOctave",
                    color = TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                HardwareBtn("+") { if (baseOctave < 5) baseOctave++ }
            }
        }

        // 3. Main Module Rack
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (activeTab) {
                0 -> OscFilterRack(params, ::updateParam)
                1 -> EnvLfoRack(params, ::updateParam)
                2 -> SequencerRack(
                    steps = steps,
                    baseOctave = baseOctave,
                    currentStep = currentStep,
                    selectedStep = selectedStep,
                    isPlaying = isPlaying,
                    seqEnabled = seqEnabled,
                    onSelectStep = { selectedStep = it },
                    onToggleSeq = {
                        seqEnabled = !seqEnabled
                        if (!seqEnabled) NativeSynth.allNotesOff()
                    },
                    onUpdateSteps = { steps = it }
                )
            }
        }

        // 4. Studio Piano Keyboard (resizable via drag handle)
        val density = LocalDensity.current
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { isResizingKeyboard = true },
                            onDragEnd = { isResizingKeyboard = false },
                            onDragCancel = { isResizingKeyboard = false },
                            onVerticalDrag = { _, dragAmount ->
                                val deltaDp = with(density) { dragAmount.toDp().value }
                                keyboardHeightDp = (keyboardHeightDp - deltaDp).coerceIn(56f, 200f)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(if (isResizingKeyboard) 56.dp else 40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (isResizingKeyboard) AccentAmber else BorderHighlight)
                )
            }

            BassKeyboard(
                baseMidi = (baseOctave + 1) * 12,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(keyboardHeightDp.dp)
                    .systemGestureExclusion(),
                onNotePressed = { midi ->
                    // When on SEQUENCER tab, pressing a piano key assigns that exact note to the selected step
                    if (activeTab == 2 && selectedStep in steps.indices) {
                        val baseMidi = (baseOctave + 1) * 12
                        val next = steps.toMutableList()
                        next[selectedStep] = next[selectedStep].copy(
                            active = true,
                            noteOffset = (midi - baseMidi).coerceIn(-12, 24)
                        )
                        steps = next
                    }
                }
            )
        }
    }
}

@Composable
private fun SynthModule(
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(CardSurface, PanelSurface)))
            .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
    ) {
        // Subtle anodized top accent strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.25f))))
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    title,
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }
            content()
        }
    }
}

@Composable
private fun OscFilterRack(
    params: SynthParams,
    updateParam: (Int, Float, (SynthParams) -> SynthParams) -> Unit
) {
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // OSCILLATOR & SUB
        SynthModule("OSCILLATOR & SUB", AccentAmber, Modifier.weight(1.08f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("WAVE", color = TextDim, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("SAW", "SQR", "TRI", "SIN").forEachIndexed { idx, label ->
                            ToggleChip(label, params.oscWave == idx, AccentAmber) {
                                updateParam(ParamId.OSC_WAVE, idx.toFloat()) { it.copy(oscWave = idx) }
                            }
                        }
                    }
                    Text("SUB OCT / WAVE", color = TextDim, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ToggleChip("-1", params.subOctave == 1, AccentAmber) {
                            updateParam(ParamId.SUB_OCTAVE, 1f) { it.copy(subOctave = 1) }
                        }
                        ToggleChip("-2", params.subOctave == 2, AccentAmber) {
                            updateParam(ParamId.SUB_OCTAVE, 2f) { it.copy(subOctave = 2) }
                        }
                        Spacer(Modifier.width(4.dp))
                        ToggleChip("SIN", params.subWave == 0, AccentAmber) {
                            updateParam(ParamId.SUB_WAVE, 0f) { it.copy(subWave = 0) }
                        }
                        ToggleChip("SQR", params.subWave == 1, AccentAmber) {
                            updateParam(ParamId.SUB_WAVE, 1f) { it.copy(subWave = 1) }
                        }
                    }
                }
                SynthKnob(
                    label = "SUB LVL",
                    valueText = "${(params.subLevel * 100).toInt()}%",
                    value = params.subLevel,
                    range = 0f..1f,
                    accent = AccentAmber,
                    size = 58.dp
                ) { v ->
                    updateParam(ParamId.SUB_LEVEL, v) { it.copy(subLevel = v) }
                }
            }
            Spacer(Modifier.height(2.dp))
        }

        // LADDER FILTER
        SynthModule("24dB LADDER FILTER", AccentCyan, Modifier.weight(1f)) {
            val normCutoff = ((ln(params.cutoff.coerceIn(40f, 16000f)) - ln(40f)) / (ln(16000f) - ln(40f)))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SynthKnob(
                    label = "CUTOFF",
                    valueText = "${params.cutoff.toInt()} Hz",
                    value = normCutoff,
                    range = 0f..1f,
                    accent = AccentCyan,
                    size = 62.dp
                ) { norm ->
                    val hz = exp(ln(40f) + norm * (ln(16000f) - ln(40f)))
                    updateParam(ParamId.CUTOFF, hz) { it.copy(cutoff = hz) }
                }
                SynthKnob(
                    label = "RESO",
                    valueText = "${(params.resonance * 100).toInt()}%",
                    value = params.resonance,
                    range = 0f..0.95f,
                    accent = AccentCyan,
                    size = 54.dp
                ) { v ->
                    updateParam(ParamId.RESONANCE, v) { it.copy(resonance = v) }
                }
                SynthKnob(
                    label = "ENV AMT",
                    valueText = "${(params.filterEnvAmt * 100).toInt()}%",
                    value = params.filterEnvAmt,
                    range = 0f..1f,
                    accent = AccentCyan,
                    size = 54.dp
                ) { v ->
                    updateParam(ParamId.FILTER_ENV_AMT, v) { it.copy(filterEnvAmt = v) }
                }
            }
            Spacer(Modifier.height(2.dp))
        }

        // DRIVE / GLIDE / OUTPUT
        SynthModule("OUTPUT & DRIVE", AccentCoral, Modifier.weight(0.9f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SynthKnob(
                    label = "DRIVE",
                    valueText = "${(params.drive * 100).toInt()}%",
                    value = params.drive,
                    range = 0f..1f,
                    accent = AccentCoral,
                    size = 54.dp
                ) { v ->
                    updateParam(ParamId.DRIVE, v) { it.copy(drive = v) }
                }
                SynthKnob(
                    label = "GLIDE",
                    valueText = "${(params.glide * 1000).toInt()}ms",
                    value = params.glide,
                    range = 0f..0.35f,
                    accent = AccentCoral,
                    size = 54.dp
                ) { v ->
                    updateParam(ParamId.GLIDE, v) { it.copy(glide = v) }
                }
                SynthKnob(
                    label = "MASTER",
                    valueText = "${(params.masterVolume * 100).toInt()}%",
                    value = params.masterVolume,
                    range = 0f..1f,
                    accent = AccentCoral,
                    size = 54.dp
                ) { v ->
                    updateParam(ParamId.MASTER_VOLUME, v) { it.copy(masterVolume = v) }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun EnvLfoRack(
    params: SynthParams,
    updateParam: (Int, Float, (SynthParams) -> SynthParams) -> Unit
) {
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SynthModule("AMP ENVELOPE", AccentAmber, Modifier.weight(1f)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                SynthKnob("ATK", "${(params.ampAttack * 1000).toInt()}ms", params.ampAttack, 0.001f..0.8f, AccentAmber, 48.dp) { v ->
                    updateParam(ParamId.AMP_ATTACK, v) { it.copy(ampAttack = v) }
                }
                SynthKnob("DEC", "${(params.ampDecay * 1000).toInt()}ms", params.ampDecay, 0.01f..1.5f, AccentAmber, 48.dp) { v ->
                    updateParam(ParamId.AMP_DECAY, v) { it.copy(ampDecay = v) }
                }
                SynthKnob("SUS", "${(params.ampSustain * 100).toInt()}%", params.ampSustain, 0f..1f, AccentAmber, 48.dp) { v ->
                    updateParam(ParamId.AMP_SUSTAIN, v) { it.copy(ampSustain = v) }
                }
                SynthKnob("REL", "${(params.ampRelease * 1000).toInt()}ms", params.ampRelease, 0.01f..1.5f, AccentAmber, 48.dp) { v ->
                    updateParam(ParamId.AMP_RELEASE, v) { it.copy(ampRelease = v) }
                }
            }
            Spacer(Modifier.height(2.dp))
        }

        SynthModule("FILTER ENVELOPE", AccentCyan, Modifier.weight(1f)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                SynthKnob("ATK", "${(params.filtAttack * 1000).toInt()}ms", params.filtAttack, 0.001f..0.8f, AccentCyan, 48.dp) { v ->
                    updateParam(ParamId.FILT_ATTACK, v) { it.copy(filtAttack = v) }
                }
                SynthKnob("DEC", "${(params.filtDecay * 1000).toInt()}ms", params.filtDecay, 0.01f..1.5f, AccentCyan, 48.dp) { v ->
                    updateParam(ParamId.FILT_DECAY, v) { it.copy(filtDecay = v) }
                }
                SynthKnob("SUS", "${(params.filtSustain * 100).toInt()}%", params.filtSustain, 0f..1f, AccentCyan, 48.dp) { v ->
                    updateParam(ParamId.FILT_SUSTAIN, v) { it.copy(filtSustain = v) }
                }
                SynthKnob("REL", "${(params.filtRelease * 1000).toInt()}ms", params.filtRelease, 0.01f..1.5f, AccentCyan, 48.dp) { v ->
                    updateParam(ParamId.FILT_RELEASE, v) { it.copy(filtRelease = v) }
                }
            }
            Spacer(Modifier.height(2.dp))
        }

        SynthModule("LFO MODULATION", AccentViolet, Modifier.weight(0.85f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("DEST", color = TextDim, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    listOf("FILT", "PITCH", "AMP").forEachIndexed { idx, label ->
                        ToggleChip(label, params.lfoTarget == idx, AccentViolet) {
                            updateParam(ParamId.LFO_TARGET, idx.toFloat()) { it.copy(lfoTarget = idx) }
                        }
                    }
                }
                SynthKnob("RATE", "${String.format("%.1f", params.lfoRate)}Hz", params.lfoRate, 0.1f..16f, AccentViolet, 52.dp) { v ->
                    updateParam(ParamId.LFO_RATE, v) { it.copy(lfoRate = v) }
                }
                SynthKnob("DEPTH", "${(params.lfoDepth * 100).toInt()}%", params.lfoDepth, 0f..1f, AccentViolet, 52.dp) { v ->
                    updateParam(ParamId.LFO_DEPTH, v) { it.copy(lfoDepth = v) }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun SequencerRack(
    steps: List<SequencerStep>,
    baseOctave: Int,
    currentStep: Int,
    selectedStep: Int,
    isPlaying: Boolean,
    seqEnabled: Boolean,
    onSelectStep: (Int) -> Unit,
    onToggleSeq: () -> Unit,
    onUpdateSteps: (List<SequencerStep>) -> Unit
) {
    val noteNames = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val minorPentatonic = listOf(0, 3, 5, 7, 10, 12)
    val baseMidi = (baseOctave + 1) * 12
    val scope = rememberCoroutineScope()

    fun formatNote(offset: Int): String {
        val midi = baseMidi + offset
        val name = noteNames[((midi % 12) + 12) % 12]
        val oct = (midi / 12) - 1
        return "$name$oct"
    }

    fun previewNote(offset: Int) {
        if (!isPlaying) {
            val midi = (baseMidi + offset).coerceIn(12, 96)
            scope.launch {
                NativeSynth.noteOn(midi, 0.85f)
                delay(180L)
                NativeSynth.noteOff(midi)
            }
        }
    }

    val selIdx = selectedStep.coerceIn(0, steps.lastIndex)
    val selStep = steps[selIdx]

    SynthModule("16-STEP BASS SEQUENCER", AccentCyan, Modifier.fillMaxSize()) {
        // Top row: SEQ ON/OFF + Selected Step Note Editor + Random/Clear
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToggleChip(
                label = if (seqEnabled) "SEQ ON" else "SEQ OFF",
                selected = seqEnabled,
                accent = AccentCyan,
                onClick = onToggleSeq
            )

            // Selected step editor bar (unmistakable semitone & octave controls)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(6.dp))
                    .background(WellDark)
                    .border(1.dp, BorderHighlight, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    "P${selIdx + 1}",
                    color = AccentAmber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
                ToggleChip(
                    label = if (selStep.active) "ON" else "OFF",
                    selected = selStep.active,
                    accent = AccentCyan
                ) {
                    val next = steps.toMutableList()
                    next[selIdx] = selStep.copy(active = !selStep.active)
                    onUpdateSteps(next)
                }
                Text(
                    if (selStep.active) formatNote(selStep.noteOffset) else "--",
                    color = TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.width(30.dp),
                    textAlign = TextAlign.Center
                )
                HardwareBtn("− ST") {
                    val newOff = (selStep.noteOffset - 1).coerceIn(-12, 24)
                    val next = steps.toMutableList()
                    next[selIdx] = selStep.copy(active = true, noteOffset = newOff)
                    onUpdateSteps(next)
                    previewNote(newOff)
                }
                HardwareBtn("+ ST") {
                    val newOff = (selStep.noteOffset + 1).coerceIn(-12, 24)
                    val next = steps.toMutableList()
                    next[selIdx] = selStep.copy(active = true, noteOffset = newOff)
                    onUpdateSteps(next)
                    previewNote(newOff)
                }
                HardwareBtn("− OCT") {
                    val newOff = (selStep.noteOffset - 12).coerceIn(-12, 24)
                    val next = steps.toMutableList()
                    next[selIdx] = selStep.copy(active = true, noteOffset = newOff)
                    onUpdateSteps(next)
                    previewNote(newOff)
                }
                HardwareBtn("+ OCT") {
                    val newOff = (selStep.noteOffset + 12).coerceIn(-12, 24)
                    val next = steps.toMutableList()
                    next[selIdx] = selStep.copy(active = true, noteOffset = newOff)
                    onUpdateSteps(next)
                    previewNote(newOff)
                }
                ToggleChip(
                    label = "ACC",
                    selected = selStep.accent && selStep.active,
                    accent = AccentCoral
                ) {
                    val next = steps.toMutableList()
                    next[selIdx] = selStep.copy(active = true, accent = !selStep.accent)
                    onUpdateSteps(next)
                }
            }

            HardwareBtn("Random") {
                onUpdateSteps(
                    List(16) { idx ->
                        val active = idx % 4 == 0 || Random.nextFloat() < 0.45f
                        SequencerStep(
                            active = active,
                            noteOffset = if (active) minorPentatonic.random() else 0,
                            accent = active && Random.nextFloat() < 0.3f
                        )
                    }
                )
            }
            HardwareBtn("Clear") {
                onUpdateSteps(List(16) { SequencerStep(false, 0, false) })
            }
        }

        // 16 step pads (tap to select, tap selected again to toggle ON/OFF)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            steps.forEachIndexed { idx, step ->
                val isHead = idx == currentStep
                val isSelected = idx == selIdx
                val isBeatStart = idx % 4 == 0
                val ledColor = when {
                    isHead -> AccentAmber
                    step.active && step.accent -> AccentCoral
                    step.active -> AccentCyan
                    else -> BorderSubtle
                }
                val cellBg = when {
                    isHead && step.active -> Color(0xFF2E2414)
                    step.active && step.accent -> Color(0xFF2A181E)
                    step.active -> Color(0xFF14242C)
                    isHead -> Color(0xFF252C3A)
                    isBeatStart -> Color(0xFF141821)
                    else -> WellDark
                }
                val borderColor = when {
                    isSelected -> AccentAmber
                    isHead -> Color(0xFFFFD166)
                    step.active -> ledColor.copy(alpha = 0.5f)
                    else -> BorderSubtle
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(start = if (isBeatStart && idx > 0) 3.dp else 0.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(cellBg)
                        .border(
                            width = if (isSelected || isHead) 1.5.dp else 1.dp,
                            color = borderColor,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .clickable {
                            if (isSelected) {
                                val next = steps.toMutableList()
                                next[idx] = step.copy(active = !step.active)
                                onUpdateSteps(next)
                            } else {
                                onSelectStep(idx)
                                if (step.active) previewNote(step.noteOffset)
                            }
                        }
                        .padding(vertical = 4.dp, horizontal = 1.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top LED bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(ledColor)
                    )

                    Text(
                        "${idx + 1}",
                        color = if (isSelected || isHead) AccentAmber else if (isBeatStart) AccentCyan else TextDim,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )

                    // Full note + octave label
                    Text(
                        if (step.active) formatNote(step.noteOffset) else "·",
                        color = if (step.active) TextPrimary else TextDim,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )

                    // Accent indicator dot
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (step.accent && step.active) AccentCoral
                                else Color.Transparent
                            )
                    )
                }
            }
        }
    }
}

/**
 * Hardware-style vertical-drag rotary knob drawn with Compose Canvas.
 */
@Composable
private fun SynthKnob(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    size: Dp = 54.dp,
    onValueChange: (Float) -> Unit
) {
    val norm = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .pointerInput(range) {
                    detectVerticalDragGestures { _, dragAmount ->
                        val span = range.endInclusive - range.start
                        val delta = (-dragAmount / 180f) * span
                        latestOnChange((latestValue + delta).coerceIn(range.start, range.endInclusive))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 4.dp.toPx()
                val pad = strokeW / 2f + 2.dp.toPx()
                val arcSize = Size(this.size.width - pad * 2f, this.size.height - pad * 2f)
                val topLeft = Offset(pad, pad)

                // Outer track arc (135° to 405° = 270° sweep)
                drawArc(
                    color = WellDark,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Active value arc
                drawArc(
                    color = accent,
                    startAngle = 135f,
                    sweepAngle = 270f * norm,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Inner machined dial cap
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val capRadius = (this.size.minDimension / 2f) - strokeW - 4.dp.toPx()
                drawCircle(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF2B3342), Color(0xFF161B24)),
                        startY = center.y - capRadius,
                        endY = center.y + capRadius
                    ),
                    radius = capRadius,
                    center = center
                )
                drawCircle(
                    color = BorderSubtle,
                    radius = capRadius,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Indicator needle line
                val angleRad = (135f + 270f * norm) * (PI / 180.0)
                val startR = capRadius * 0.35f
                val endR = capRadius * 0.85f
                val start = Offset(
                    center.x + (cos(angleRad) * startR).toFloat(),
                    center.y + (sin(angleRad) * startR).toFloat()
                )
                val end = Offset(
                    center.x + (cos(angleRad) * endR).toFloat(),
                    center.y + (sin(angleRad) * endR).toFloat()
                )
                drawLine(
                    color = accent,
                    start = start,
                    end = end,
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Text(
            label,
            color = TextDim,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp
        )
        Text(
            valueText,
            color = TextPrimary,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun BassKeyboard(
    baseMidi: Int,
    modifier: Modifier = Modifier,
    onNotePressed: (Int) -> Unit = {}
) {
    val whiteOffsets = listOf(0, 2, 4, 5, 7, 9, 11, 12, 14, 16)
    val blackKeySpecs = listOf(
        0 to 1, 1 to 3, 3 to 6, 4 to 8, 5 to 10, 7 to 13, 8 to 15
    )
    val heldMidis = remember { mutableStateListOf<Int>() }
    val latestOnNotePressed by rememberUpdatedState(onNotePressed)
    val latestBaseMidi by rememberUpdatedState(baseMidi)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF060709))
            .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
    ) {
        // Keybed shadow strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Brush.horizontalGradient(listOf(AccentAmber.copy(alpha = 0.35f), AccentCyan.copy(alpha = 0.35f), AccentCoral.copy(alpha = 0.35f))))
        )
        val density = LocalDensity.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp, vertical = 2.dp)
        ) {
            val keyGap = 2.dp
            val whiteWidth = (maxWidth - keyGap * (whiteOffsets.size - 1)) / whiteOffsets.size
            val blackWidth = whiteWidth * 0.6f
            val blackHeight = maxHeight * 0.59f

            val keyGapPx = with(density) { keyGap.toPx() }
            val whiteWidthPx = with(density) { whiteWidth.toPx() }
            val blackWidthPx = with(density) { blackWidth.toPx() }
            val blackHeightPx = with(density) { blackHeight.toPx() }

            fun hitTestMidi(x: Float, y: Float): Int {
                val base = latestBaseMidi
                if (y <= blackHeightPx) {
                    for ((leftWhiteIdx, offset) in blackKeySpecs) {
                        val xStart = (whiteWidthPx + keyGapPx) * (leftWhiteIdx + 1) - (keyGapPx / 2f) - (blackWidthPx / 2f)
                        if (x >= xStart && x <= xStart + blackWidthPx) {
                            return base + offset
                        }
                    }
                }
                val step = whiteWidthPx + keyGapPx
                val idx = (x / step).toInt().coerceIn(0, whiteOffsets.lastIndex)
                return base + whiteOffsets[idx]
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(whiteWidthPx, blackWidthPx, blackHeightPx) {
                        awaitPointerEventScope {
                            val pointerToMidi = mutableMapOf<Long, Int>()
                            val noteStack = mutableListOf<Int>()

                            fun syncHeldMidis() {
                                heldMidis.clear()
                                heldMidis.addAll(noteStack.distinct())
                            }

                            while (true) {
                                val event = awaitPointerEvent()
                                val prevActive = noteStack.lastOrNull()
                                var changed = false

                                for (change in event.changes) {
                                    val pid = change.id.value
                                    if (change.pressed) {
                                        val midi = hitTestMidi(change.position.x, change.position.y)
                                        val oldMidi = pointerToMidi[pid]
                                        if (oldMidi == null) {
                                            pointerToMidi[pid] = midi
                                            noteStack.remove(midi)
                                            noteStack.add(midi)
                                            latestOnNotePressed(midi)
                                            changed = true
                                        } else if (oldMidi != midi) {
                                            pointerToMidi[pid] = midi
                                            if (!pointerToMidi.containsValue(oldMidi)) {
                                                noteStack.remove(oldMidi)
                                            }
                                            noteStack.remove(midi)
                                            noteStack.add(midi)
                                            latestOnNotePressed(midi)
                                            changed = true
                                        }
                                        change.consume()
                                    } else {
                                        val oldMidi = pointerToMidi.remove(pid)
                                        if (oldMidi != null) {
                                            if (!pointerToMidi.containsValue(oldMidi)) {
                                                noteStack.remove(oldMidi)
                                            }
                                            changed = true
                                            change.consume()
                                        }
                                    }
                                }

                                if (changed) {
                                    syncHeldMidis()
                                    val newActive = noteStack.lastOrNull()
                                    when {
                                        newActive == null && prevActive != null -> {
                                            NativeSynth.noteOff(prevActive)
                                        }
                                        newActive != null && prevActive == null -> {
                                            NativeSynth.noteOn(newActive, 0.92f)
                                        }
                                        newActive != null && newActive != prevActive -> {
                                            NativeSynth.glideToNote(newActive)
                                        }
                                    }
                                }
                            }
                        }
                    }
            ) {
                // White keys
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(keyGap)) {
                    whiteOffsets.forEach { offset ->
                        val midi = baseMidi + offset
                        val pressed = midi in heldMidis
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                                .background(
                                    if (pressed) Brush.verticalGradient(listOf(AccentAmber, Color(0xFFD98A00)))
                                    else Brush.verticalGradient(listOf(Color(0xFFF1F5F9), Color(0xFFD5DCE6)))
                                ),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            if (offset % 12 == 0) {
                                Text(
                                    "C${(midi / 12) - 1}",
                                    color = if (pressed) Color.Black else Color(0xFF475569),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Black keys overlay
                blackKeySpecs.forEach { (leftWhiteIdx, offset) ->
                    val midi = baseMidi + offset
                    val pressed = midi in heldMidis
                    val xOffset = (whiteWidth + keyGap) * (leftWhiteIdx + 1) - (keyGap / 2) - (blackWidth / 2)
                    Box(
                        modifier = Modifier
                            .offset(x = xOffset)
                            .width(blackWidth)
                            .height(blackHeight)
                            .zIndex(2f)
                            .clip(RoundedCornerShape(bottomStart = 5.dp, bottomEnd = 5.dp))
                            .background(
                                if (pressed) Brush.verticalGradient(listOf(AccentAmber, Color(0xFFB45309)))
                                else Brush.verticalGradient(listOf(Color(0xFF283040), Color(0xFF10131A)))
                            )
                            .border(
                                1.dp,
                                if (pressed) AccentAmber else Color(0xFF364054),
                                RoundedCornerShape(bottomStart = 5.dp, bottomEnd = 5.dp)
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else WellDark)
            .border(
                1.dp,
                if (selected) accent else BorderSubtle,
                RoundedCornerShape(4.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            label,
            color = if (selected) accent else TextDim,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun HardwareBtn(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(CardSurface)
            .border(1.dp, BorderSubtle, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(label, color = TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}
