package com.woofspeak.app

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

// ---------- Microphone ----------
object Listener {
    @SuppressLint("MissingPermission")
    suspend fun record(seconds: Int, onLevel: (Float) -> Unit): FloatArray = withContext(Dispatchers.IO) {
        val sr = BarkAnalyzer.SR
        val total = sr * seconds
        val chunk = sr / 10
        val minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(
            MediaRecorder.AudioSource.MIC, sr, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, max(minBuf, chunk * 4)
        )
        val out = FloatArray(total)
        val buf = ShortArray(chunk)
        var pos = 0
        try {
            check(rec.state == AudioRecord.STATE_INITIALIZED) { "Microphone unavailable" }
            rec.startRecording()
            while (pos < total) {
                ensureActive()
                val n = rec.read(buf, 0, min(chunk, total - pos))
                check(n > 0) { "Microphone read failed" }
                var s = 0f
                for (i in 0 until n) { val v = buf[i] / 32768f; out[pos + i] = v; s += v * v }
                pos += n
                onLevel(min(1f, sqrt(s / n) * 6f))
            }
        } finally {
            runCatching { rec.stop() }
            rec.release()
        }
        out
    }
}

// ---------- Sound analysis (no ML: loudness, rhythm, length, pitch-ish) ----------
data class BarkFeatures(
    val barks: Int, val activeSeconds: Float, val longestSeconds: Float,
    val peak: Float, val zcr: Float, val rate: Float
) {
    val pitchLabel get() = when { zcr < 0.06f -> "Low"; zcr < 0.12f -> "Medium"; else -> "High" }
    val volumeLabel get() = when { peak < 0.08f -> "Quiet"; peak < 0.2f -> "Medium"; else -> "Loud" }
}

object BarkAnalyzer {
    const val SR = 16000
    private const val FRAME = 320 // 20 ms
    private val EMPTY = BarkFeatures(0, 0f, 0f, 0f, 0f, 0f)

    fun analyze(pcm: FloatArray): BarkFeatures {
        val n = pcm.size / FRAME
        if (n < 10) return EMPTY
        val rms = FloatArray(n); val zc = FloatArray(n)
        for (f in 0 until n) {
            var s = 0f; var z = 0; val o = f * FRAME
            for (i in 0 until FRAME) {
                val v = pcm[o + i]; s += v * v
                if (i > 0 && (v >= 0f) != (pcm[o + i - 1] >= 0f)) z++
            }
            rms[f] = sqrt(s / FRAME); zc[f] = z / FRAME.toFloat()
        }
        val floor = rms.sortedArray()[(n * 0.2f).toInt()]
        val thr = max(0.03f, floor * 4f)
        val active = BooleanArray(n) { rms[it] > thr }
        // close tiny gaps (<100 ms) so one bark isn't counted twice
        var i = 0
        while (i < n) {
            if (!active[i]) {
                var j = i; while (j < n && !active[j]) j++
                if (i > 0 && j < n && j - i < 5) for (k in i until j) active[k] = true
                i = j
            } else i++
        }
        var barks = 0; var activeFrames = 0; var longest = 0; var peak = 0f; var zSum = 0f
        var first = -1; var last = -1
        i = 0
        while (i < n) {
            if (!active[i]) { i++; continue }
            var j = i; while (j < n && active[j]) j++
            val len = j - i
            if (len >= 3) {
                barks++; activeFrames += len; longest = max(longest, len)
                for (k in i until j) { peak = max(peak, rms[k]); zSum += zc[k] }
                if (first < 0) first = i
                last = j
            }
            i = j
        }
        if (barks == 0) return EMPTY
        val fs = FRAME / SR.toFloat()
        val span = max(1f, (last - first) * fs)
        return BarkFeatures(barks, activeFrames * fs, longest * fs, peak, zSum / activeFrames, barks / span)
    }
}

// ---------- The fun part ----------
enum class Mood(val emoji: String, val title: String, val phrases: List<String>) {
    EXCITED("🎉", "Zoomies Alert", listOf(
        "YOU'RE HOME! YOU'RE HOME! YOU'RE HOME! I can't cope!",
        "Is it walk time? It feels like walk time. Say the word!",
        "I just had the best idea ever and I already forgot it. WOOF!",
        "Everything is amazing and I need all of it right now!",
        "Did someone say treat? Somebody definitely said treat.",
        "My tail is working overtime. Please send snacks.")),
    ALERT("🚨", "Security Mode", listOf(
        "Intruder alert! ...It's a leaf. But still.",
        "Someone is outside. Or something. Possibly the wind. Investigating!",
        "I heard a noise. Nobody panic. Everybody panic.",
        "Delivery person detected. Defending the house at maximum volume.",
        "That shadow looked suspicious. I'm on it.",
        "Stay behind me. I'm very brave. Mostly.")),
    DEMAND("🍖", "Service Request", listOf(
        "Excuse me, my bowl appears to be 3% empty.",
        "I'd like a walk, a snack, and your full attention. In that order.",
        "I'm not saying I'm hungry, but I'm definitely saying something.",
        "Hello? Human? Your dog is waiting. Patiently. Not patiently.",
        "The couch is yours, but the corner of the blanket is mine.",
        "Staring at you wasn't working, so I'm adding sound.")),
    PLAYFUL("🎾", "Play Time!", listOf(
        "Throw the ball. No, THE BALL. Yes, that one!",
        "Catch me if you can! (Please catch me. That's the game.)",
        "I brought you a toy. It's a bit chewed. It's a gift.",
        "Tug of war? I'll let you win. Maybe. Probably not.",
        "Want to play? I'm going to assume that's a yes.",
        "Front paws down, bum up, tail wagging. You know what this means.")),
    WHINE("🥺", "Big Feelings", listOf(
        "Please don't leave. I'll be good. I'm always good!",
        "I missed you for six hours. It felt like six years.",
        "I've been staring at the door like a tiny sad poet.",
        "I need cuddles. That's it. That's the message.",
        "The house is too quiet without you.",
        "Is that the sound of your keys? Please be your keys.")),
    GROWL("😤", "Grumpy Mode", listOf(
        "I'd like some personal space and possibly an apology.",
        "This is my spot. I have paperwork that says so.",
        "I'm not angry. I'm just very, very serious right now.",
        "Whoever moved my toy, we will be having a conversation.",
        "A bath? I don't recall agreeing to a bath.",
        "Let's not do this right now. I'm eating.")),
    CURIOUS("🤔", "Wondering...", listOf(
        "What's that? What's that? What's that? Oh, nothing. Cool.",
        "I heard something interesting and I'm 60% sure it was food.",
        "Head tilt activated. Please explain the thing.",
        "I have questions. Mostly about snacks.",
        "New sound detected. I have thoughts.")),
    SILENCE("🤫", "Too Quiet", listOf(
        "I can't hear any woofs! Move closer and try again, or maybe your dog is plotting something."))
}

data class TranslationResult(val mood: Mood, val phrase: String, val features: BarkFeatures, val energy: Float)

object Translator {
    val thinking = listOf("Sniffing the audio…", "Consulting the dog dictionary…", "Decoding tail wags…", "Asking the neighbourhood squirrels…")

    fun pickMood(f: BarkFeatures): Mood = when {
        f.barks == 0 -> Mood.SILENCE
        f.longestSeconds >= 1.0f && f.zcr >= 0.10f -> Mood.WHINE
        f.longestSeconds >= 0.8f && f.zcr < 0.07f -> Mood.GROWL
        f.barks >= 5 && f.rate >= 2f -> Mood.EXCITED
        f.barks >= 3 && f.zcr >= 0.10f -> Mood.PLAYFUL
        f.barks >= 1 && f.peak >= 0.25f -> Mood.ALERT
        f.barks >= 2 && f.peak >= 0.2f -> Mood.ALERT
        f.barks <= 2 -> Mood.DEMAND
        else -> Mood.CURIOUS
    }

    fun translate(f: BarkFeatures, lastPhrase: String?): TranslationResult {
        val mood = pickMood(f)
        val phrase = mood.phrases.filter { it != lastPhrase }.ifEmpty { mood.phrases }.random(Random)
        val energy = (0.15f + min(f.barks, 8) * 0.08f + min(f.peak * 2f, 0.4f)).coerceIn(0.05f, 1f)
        return TranslationResult(mood, phrase, f, energy)
    }
}
