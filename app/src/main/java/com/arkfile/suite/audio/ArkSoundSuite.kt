package com.arkfile.suite.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Build
import kotlin.math.PI
import kotlin.math.sin

object AudioSessionBridge {
    @Volatile var sessionId: Int = 0
}

data class EqPreset16(val id: String, val name: String, val bands: List<Float>, val bass: Int = 0, val virt: Int = 0)

object SoundEngine {
    val freqLabels = listOf("25Hz", "40Hz", "63Hz", "100Hz", "160Hz", "250Hz", "400Hz", "630Hz", "1kHz", "1.6kHz", "2.5kHz", "4kHz", "6.3kHz", "10kHz", "14kHz", "18kHz")
    private val cutoffsHz = floatArrayOf(25f, 40f, 63f, 100f, 160f, 250f, 400f, 630f, 1000f, 1600f, 2500f, 4000f, 6300f, 10000f, 14000f, 18000f)

    val presets: List<EqPreset16> = listOf(
        EqPreset16("flat", "Flat (Reference)", List(16) { 0f }),
        EqPreset16("bass_deep", "Deep Sub-Bass", listOf(7f, 6.5f, 5.5f, 4f, 2.5f, 1f, 0f, 0f, 0f, 0.5f, 1f, 1.5f, 2f, 2f, 1.5f, 1f), 700, 200),
        EqPreset16("vocal", "Vocal Clarity", listOf(-2f, -2f, -1f, 0f, 1f, 2.5f, 4f, 5f, 5.5f, 5f, 4f, 3f, 2f, 1f, 0.5f, 0f), 100, 250),
        EqPreset16("rock", "Rock Arena", listOf(5f, 4f, 3f, 1.5f, 0f, -1f, -1.5f, 0f, 1.5f, 3f, 4f, 5f, 5.5f, 5f, 4f, 3f), 450, 350),
        EqPreset16("pop", "Modern Pop", listOf(3f, 3.5f, 2.5f, 1f, 0f, 1f, 2f, 2.5f, 3f, 3.5f, 3f, 2f, 2.5f, 3.5f, 4f, 3f), 350, 300),
        EqPreset16("jazz", "Smooth Jazz", listOf(3f, 2.5f, 2f, 1.5f, 1f, 0.5f, 1f, 2f, 2.5f, 2f, 1.5f, 2f, 3f, 3.5f, 3f, 2f), 250, 350),
        EqPreset16("classical", "Classical Hall", listOf(3.5f, 3f, 2f, 1f, 0f, 0f, 0f, 0.5f, 1f, 1.5f, 2.5f, 3.5f, 4f, 4.5f, 4f, 3f), 150, 500),
        EqPreset16("hiphop", "Hip-Hop & Trap", listOf(6.5f, 6f, 5f, 3.5f, 2f, 0.5f, -0.5f, 0f, 1f, 2f, 2.5f, 3f, 3.5f, 3f, 2f, 1.5f), 750, 300),
        EqPreset16("edm", "EDM Club", listOf(6f, 5.5f, 4f, 2f, 0f, -1f, -1f, 0.5f, 2f, 3.5f, 4.5f, 5f, 5.5f, 5f, 4.5f, 3.5f), 650, 450),
        EqPreset16("acoustic", "Acoustic Warm", listOf(2f, 2.5f, 2f, 1.5f, 2f, 2.5f, 2f, 1.5f, 2f, 2.5f, 3f, 3.5f, 3f, 2.5f, 2f, 1.5f), 200, 200),
        EqPreset16("bollywood", "Bollywood Punch", listOf(4.5f, 4f, 3f, 2f, 1f, 0f, 1f, 2.5f, 3.5f, 4f, 3.5f, 3f, 3.5f, 4f, 3f, 2f), 500, 350),
        EqPreset16("ghazal", "Ghazal & Sufi", listOf(2f, 2f, 1.5f, 1f, 1.5f, 2.5f, 3.5f, 4f, 4.5f, 4f, 3f, 2.5f, 2f, 2f, 1.5f, 1f), 200, 350),
        EqPreset16("qawwali", "Qawwali Live", listOf(3.5f, 3f, 2.5f, 2f, 2f, 2.5f, 3f, 3.5f, 4f, 4.5f, 4f, 3.5f, 3f, 2.5f, 2f, 1.5f), 350, 550),
        EqPreset16("podcast", "Podcast & Audiobook", listOf(-5f, -4f, -3f, -1f, 1f, 3f, 4.5f, 5.5f, 6f, 5.5f, 4.5f, 3f, 1.5f, 0f, -1f, -2f), 0, 100),
        EqPreset16("night", "Night Mode (Gentle Lows)", listOf(-4f, -3.5f, -2.5f, -1f, 0.5f, 1.5f, 2.5f, 3f, 3.5f, 3f, 2.5f, 2f, 1.5f, 1f, 0.5f, 0f), 0, 150),
        EqPreset16("cinema", "Cinema Surround", listOf(5f, 4.5f, 3.5f, 2f, 1f, 0f, 1f, 2f, 3f, 3.5f, 3f, 3.5f, 4f, 4.5f, 4f, 3f), 500, 750),
        EqPreset16("lofi", "Lo-Fi Chill", listOf(3f, 3.5f, 3f, 2f, 1.5f, 1f, 0.5f, 0f, -1f, -1.5f, -2f, -2.5f, -3f, -4f, -5f, -6f), 400, 250),
        EqPreset16("treble", "Crystal Treble", listOf(0f, 0f, 0f, 0f, 0f, 0.5f, 1f, 1.5f, 2f, 3f, 4f, 5f, 6f, 6.5f, 6f, 5f), 100, 250),
        EqPreset16("car", "Car Audio Punch", listOf(5.5f, 5f, 4f, 2.5f, 1f, 0f, 0.5f, 1.5f, 2.5f, 3f, 3.5f, 4f, 4.5f, 4f, 3f, 2f), 600, 300),
        EqPreset16("iem", "Earphone Studio", listOf(2f, 2f, 1.5f, 1f, 0.5f, 0f, 0.5f, 1.5f, 2.5f, 3f, 3.5f, 3f, 2.5f, 3f, 3.5f, 2.5f), 250, 300),
        EqPreset16("metal", "Metal & Hard Rock", listOf(4.5f, 4f, 3f, 1.5f, 0f, -1.5f, -2f, 0f, 2f, 3.5f, 4.5f, 5.5f, 6f, 5.5f, 4.5f, 3.5f), 500, 300),
        EqPreset16("rnb", "R&B Soul", listOf(5f, 4.5f, 3.5f, 2.5f, 1.5f, 1f, 1f, 1.5f, 2f, 2.5f, 2f, 2.5f, 3f, 3f, 2.5f, 2f), 550, 350),
        EqPreset16("workout", "Workout Energy", listOf(6f, 5.5f, 4.5f, 3f, 1.5f, 0.5f, 1f, 2f, 3f, 4f, 4.5f, 5f, 5f, 4.5f, 4f, 3f), 650, 400),
        EqPreset16("live_stage", "Live Concert 3D", listOf(4f, 3.5f, 2.5f, 1.5f, 0.5f, 0f, 1f, 2f, 3f, 3.5f, 4f, 4.5f, 4.5f, 4f, 3.5f, 3f), 400, 800)
    )

    private var sessionId = 0
    private var dp: DynamicsProcessing? = null
    private var legacyEq: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudness: LoudnessEnhancer? = null
    private var reverb: PresetReverb? = null

    fun bandDescription(idx: Int, langCode: String): String {
        val en = listOf("Sub-bass rumble", "Deep kick weight", "Bass warmth", "Upper bass punch", "Lower mid warmth", "Guitar & male vocal body", "Mid clarity", "Nasal tone control", "Core vocal focus", "Vocal bite & energy", "Upper-mid crispness", "Lead voice presence", "Sibilance control", "Cymbal shimmer", "Studio airiness", "Ultra-high sparkle")
        val hi = listOf("सबसे गहरा सब-बेस", "डीप किक और भारीपन", "बेस की गहराई", "अपर बेस पंच", "लोअर मिड मिठास", "गिटार व भारी आवाज़", "मिडरेंज स्पष्टता", "दबी आवाज़ नियंत्रण", "मुख्य गायकी केंद्र", "आवाज़ में ऊर्जा", "साफ़ धार व अटैक", "लीड आवाज़ चमक", "तीखे शब्दों पर नियंत्रण", "सिम्बल की खनक", "स्टूडियो खुलापन", "सबसे ऊँची चमक")
        val i = idx.coerceIn(0, 15)
        return if (langCode == "hi" || langCode == "mr") hi[i] else en[i]
    }

    fun attach(audioSessionId: Int, eqEnabled: Boolean, bands16: List<Float>, bassStrength: Int, virtStrength: Int, loudnessGainMb: Int, reverbPreset: Short, dolbyEnabled: Boolean, dolbyStrength: Int, hdClarityEnabled: Boolean) {
        if (audioSessionId == 0) return
        if (sessionId != audioSessionId) { release(); sessionId = audioSessionId }
        if (eqEnabled || dolbyEnabled || hdClarityEnabled) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    if (dp == null) {
                        val cfg = DynamicsProcessing.Config.Builder(DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2, true, 16, false, 0, true, 16, dolbyEnabled).build()
                        dp = DynamicsProcessing(0, audioSessionId, cfg).apply { enabled = true }
                    }
                    dp?.let { d ->
                        d.enabled = true
                        for (i in 0 until 16) {
                            var gain = if (eqEnabled) bands16.getOrElse(i) { 0f } else 0f
                            if (dolbyEnabled) {
                                val b = (dolbyStrength / 1000f) * 3.5f
                                gain += when { i <= 2 -> b * 0.9f; i in 7..11 -> b * 0.7f; i >= 12 -> b; else -> 0f }
                            }
                            if (hdClarityEnabled && i >= 10) gain += 2.2f
                            d.setPreEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, cutoffsHz[i], gain.coerceIn(-15f, 15f)))
                        }
                    }
                } else {
                    throw UnsupportedOperationException("Fallback to Equalizer on API 26-27")
                }
            } catch (_: Throwable) {
                try {
                    if (legacyEq == null) legacyEq = Equalizer(0, audioSessionId).apply { enabled = true }
                    legacyEq?.let { eq ->
                        eq.enabled = true
                        val n = eq.numberOfBands.toInt()
                        val minL = eq.bandLevelRange[0].toInt()
                        val maxL = eq.bandLevelRange[1].toInt()
                        for (b in 0 until n) {
                            val db = if (eqEnabled) bands16.getOrElse((b * 16 / n).coerceIn(0, 15)) { 0f } else 0f
                            eq.setBandLevel(b.toShort(), (db * 100f).toInt().coerceIn(minL, maxL).toShort())
                        }
                    }
                } catch (_: Throwable) {}
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { try { dp?.release() } catch (_: Throwable) {} }
            dp = null
            try { legacyEq?.release() } catch (_: Throwable) {}; legacyEq = null
        }

        val effBass = (bassStrength + if (dolbyEnabled) (dolbyStrength * 0.35f).toInt() else 0).coerceIn(0, 1000)
        if (effBass > 0) {
            try { if (bassBoost == null) bassBoost = BassBoost(0, audioSessionId); bassBoost?.apply { enabled = true; setStrength(effBass.toShort()) } } catch (_: Throwable) {}
        } else { try { bassBoost?.release() } catch (_: Throwable) {}; bassBoost = null }

        val effVirt = (virtStrength + if (dolbyEnabled) (dolbyStrength * 0.65f).toInt() else 0).coerceIn(0, 1000)
        if (effVirt > 0) {
            try { if (virtualizer == null) virtualizer = Virtualizer(0, audioSessionId); virtualizer?.apply { enabled = true; setStrength(effVirt.toShort()) } } catch (_: Throwable) {}
        } else { try { virtualizer?.release() } catch (_: Throwable) {}; virtualizer = null }

        val effLoud = (loudnessGainMb + if (hdClarityEnabled) 250 else 0).coerceIn(0, 2000)
        if (effLoud > 0) {
            try { if (loudness == null) loudness = LoudnessEnhancer(audioSessionId); loudness?.apply { enabled = true; setTargetGain(effLoud) } } catch (_: Throwable) {}
        } else { try { loudness?.release() } catch (_: Throwable) {}; loudness = null }

        if (reverbPreset > 0) {
            try { if (reverb == null) reverb = PresetReverb(0, audioSessionId); reverb?.apply { preset = reverbPreset; enabled = true } } catch (_: Throwable) {}
        } else { try { reverb?.release() } catch (_: Throwable) {}; reverb = null }
    }

    fun release() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { try { dp?.release() } catch (_: Throwable) {} }
        try { legacyEq?.release() } catch (_: Throwable) {}
        try { bassBoost?.release() } catch (_: Throwable) {}
        try { virtualizer?.release() } catch (_: Throwable) {}
        try { loudness?.release() } catch (_: Throwable) {}
        try { reverb?.release() } catch (_: Throwable) {}
        dp = null; legacyEq = null; bassBoost = null; virtualizer = null; loudness = null; reverb = null; sessionId = 0
    }
}

object AmbientEngine {
    @Volatile private var running = false
    private var thread: Thread? = null

    fun start(kind: String, volume: Float) {
        stop(); running = true
        thread = Thread {
            val sr = 16000
            val buf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(2048)
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_AMBIENT).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(buf).build()
            val pcm = ShortArray(1024); var seed = 1234567; var lp = 0f; var phase = 0.0
            try {
                track.play()
                while (running) {
                    for (i in pcm.indices) {
                        seed = seed * 1664525 + 1013904223
                        val white = ((seed shr 16) and 0xFFFF) / 32768f - 1f
                        lp = lp * 0.96f + white * 0.04f
                        val s = when (kind) {
                            "Ocean" -> { phase += 0.00018; lp * (0.5 + 0.5 * sin(phase)).toFloat() * 2.2f }
                            "Campfire" -> lp * 1.4f + if ((seed and 255) == 0) white * 0.8f else 0f
                            else -> lp * 1.9f
                        }
                        pcm[i] = (s * volume * 16000f).toInt().coerceIn(-32767, 32767).toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                }
            } catch (_: Throwable) {} finally { try { track.stop(); track.release() } catch (_: Throwable) {} }
        }.apply { isDaemon = true; start() }
    }

    fun stop() { running = false; thread?.interrupt(); thread = null }
}

object DJSampler {
    fun playPad(kind: String) {
        Thread {
            val sr = 22050; val len = sr / 3; val pcm = ShortArray(len)
            for (i in 0 until len) {
                val t = i.toDouble() / sr; val env = 1.0 - i.toDouble() / len
                val s = when (kind) {
                    "Kick" -> sin(2 * PI * (120.0 - 240.0 * t) * t) * env * env
                    "Snare" -> (sin(2 * PI * 220.0 * t) * 0.4 + ((i * 1103515245) % 1000) / 1000.0 * 0.6) * env * env
                    "Horn" -> (sin(2 * PI * 440.0 * t) + 0.6 * sin(2 * PI * 554.37 * t)) * env
                    else -> sin(2 * PI * 880.0 * t) * env * env
                }
                pcm[i] = (s * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(pcm.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
                track.write(pcm, 0, pcm.size); track.play(); Thread.sleep(360); track.stop(); track.release()
            } catch (_: Throwable) {}
        }.start()
    }
}
