package com.woofspeak.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.util.Date

private val Orange = Color(0xFFFF8F00)
private const val DISCLAIMER = "Just for fun! Dogs don't speak a language we can decode. Results are playful guesses based on how loud, fast and high-pitched the barking sounds."

@Composable
fun WoofTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Orange, onPrimary = Color.White, secondary = Color(0xFF6D4C41),
            background = Color(0xFFFFF8EE), surface = Color.White, onSurface = Color(0xFF3E2723)
        ),
        content = content
    )
}

@Composable
fun App(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var showHistory by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf(false) }
    var permDenied by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { permDenied = false; vm.start() } else permDenied = true
    }

    fun onPaw() {
        when (ui.phase) {
            is Phase.Listening -> vm.cancel()
            is Phase.Translating -> Unit
            else -> {
                permDenied = false
                val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (granted) vm.start() else launcher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    BackHandler(enabled = showHistory) { showHistory = false }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFFFF3E0), Color(0xFFFFE0B2))))
    ) {
        if (showHistory) {
            HistoryScreen(ui.history, onBack = { showHistory = false }, onClear = vm::clearHistory)
        } else {
            Home(ui, permDenied, onPaw = ::onPaw, onHistory = { showHistory = true }, onName = { editName = true },
                onShare = { r -> share(ctx, "${ui.dogName} says: “${r.phrase}” ${r.mood.emoji}\n— translated by Woof Translator 🐾") },
                onAgain = vm::reset,
                onSettings = {
                    ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)))
                })
        }
    }

    if (ui.showIntro) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Welcome to Woof Translator 🐾") },
            text = { Text(DISCLAIMER + "\n\nAudio is analysed on your phone and never recorded or uploaded.") },
            confirmButton = { TextButton(onClick = vm::introSeen) { Text("Got it, let's woof!") } }
        )
    }
    if (editName) {
        var text by remember(ui.dogName) { mutableStateOf(ui.dogName) }
        AlertDialog(
            onDismissRequest = { editName = false },
            title = { Text("What's your dog's name?") },
            text = { OutlinedTextField(value = text, onValueChange = { if (it.length <= 20) text = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.setName(text.trim().ifBlank { "Buddy" }); editName = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editName = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Home(
    ui: UiState, permDenied: Boolean, onPaw: () -> Unit, onHistory: () -> Unit, onName: () -> Unit,
    onShare: (TranslationResult) -> Unit, onAgain: () -> Unit, onSettings: () -> Unit
) {
    val showingResult = ui.phase is Phase.Result
    val diameter by animateDpAsState(if (showingResult) 140.dp else 210.dp, label = "d")
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Woof Translator", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF3E2723), modifier = Modifier.weight(1f))
            TextButton(onClick = onHistory) { Text("🕘 History") }
        }
        AssistChip(onClick = onName, label = { Text("🐶 ${ui.dogName}  ✏️") })

        PawButton(listening = ui.phase is Phase.Listening, level = ui.level, diameter = diameter, onClick = onPaw)

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (val p = ui.phase) {
                Phase.Idle -> Hint("Tap the paw and let ${ui.dogName} speak!")
                Phase.Listening -> Hint("Listening… get ${ui.dogName} talking! (tap to cancel)")
                is Phase.Translating -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(p.message, fontSize = 16.sp)
                }
                is Phase.Result -> AnimatedVisibility(visible = true, enter = fadeIn() + scaleIn(initialScale = 0.85f)) {
                    ResultCard(p.result, ui.dogName, onShare = { onShare(p.result) }, onAgain = onAgain)
                }
                is Phase.Error -> Hint(p.message)
            }
            if (permDenied) {
                Spacer(Modifier.height(8.dp))
                Text("Woof Translator needs the microphone to hear your dog.", textAlign = TextAlign.Center, fontSize = 14.sp)
                TextButton(onClick = onSettings) { Text("Open settings") }
            }
        }
        Text(
            DISCLAIMER, fontSize = 11.sp, lineHeight = 14.sp, textAlign = TextAlign.Center,
            color = Color(0xFF6D4C41), modifier = Modifier.padding(vertical = 8.dp)
        )
    }
}

@Composable
private fun Hint(text: String) =
    Text(text, fontSize = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp, start = 16.dp, end = 16.dp))

@Composable
private fun PawButton(listening: Boolean, level: Float, diameter: Dp, onClick: () -> Unit) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f, targetValue = if (listening) 1.06f else 1.03f,
        animationSpec = infiniteRepeatable(tween(if (listening) 500 else 1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale"
    )
    val lv by animateFloatAsState(level, label = "level")
    Box(
        Modifier.size(diameter * 1.5f).drawBehind {
            val base = this.size.minDimension / 3f
            drawCircle(Orange.copy(alpha = 0.18f), radius = base * (1.15f + lv * 0.45f))
            drawCircle(Orange.copy(alpha = 0.10f), radius = base * (1.30f + lv * 0.70f))
        },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(diameter).scale(scale).shadow(10.dp, CircleShape).clip(CircleShape)
                .background(Orange).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (listening) "🎙️" else "🐾", fontSize = (diameter.value * 0.36f).sp)
                Text(if (listening) "Listening…" else "Tap to translate", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun ResultCard(r: TranslationResult, dog: String, onShare: () -> Unit, onAgain: () -> Unit) {
    val silent = r.mood == Mood.SILENCE
    Card(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!silent) Text("$dog says:", fontSize = 13.sp, color = Color(0xFF8D6E63))
            Text("“${r.phrase}”", fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
            HorizontalDivider()
            Text("${r.mood.emoji}  ${r.mood.title}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Orange)
            if (!silent) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Barks ${r.features.barks}")
                    Pill("Pitch ${r.features.pitchLabel}")
                    Pill("Volume ${r.features.volumeLabel}")
                }
                Text("Energy", fontSize = 12.sp, color = Color(0xFF8D6E63))
                LinearProgressIndicator(progress = { r.energy }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape))
                if (r.mood == Mood.GROWL) {
                    Text("If your dog is really growling, give them some space.", fontSize = 12.sp, color = Color(0xFF8D6E63))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!silent) Button(onClick = onShare, modifier = Modifier.weight(1f)) { Text("Share 📤") }
                OutlinedButton(onClick = onAgain, modifier = Modifier.weight(1f)) { Text("Try again") }
            }
        }
    }
}

@Composable
private fun Pill(text: String) {
    Box(Modifier.clip(CircleShape).background(Color(0xFFFFF3E0)).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Text(text, fontSize = 12.sp, color = Color(0xFF6D4C41))
    }
}

@Composable
private fun HistoryScreen(history: List<HistoryItem>, onBack: () -> Unit, onClear: () -> Unit) {
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Back") }
            Spacer(Modifier.weight(1f))
            if (history.isNotEmpty()) TextButton(onClick = onClear) { Text("Clear") }
        }
        Text("Translation history", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(8.dp))
        if (history.isEmpty()) {
            Text("Nothing yet. Go get your dog talking!", Modifier.padding(top = 24.dp))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(history) { h ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text("${h.emoji} ${h.dog} · ${h.title}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("“${h.phrase}”", fontSize = 15.sp, modifier = Modifier.padding(vertical = 4.dp))
                            Text(fmt.format(Date(h.time)), fontSize = 11.sp, color = Color(0xFF8D6E63))
                        }
                    }
                }
            }
        }
    }
}

private fun share(ctx: Context, text: String) {
    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    ctx.startActivity(Intent.createChooser(i, "Share"))
}
