// HearingTestScreen.kt

package com.mochyy.mochymusic.ui.screens.audiolab

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.eq.EqPresets
import com.mochyy.mochymusic.eq.data.EQProfileRepository
import com.mochyy.mochymusic.eq.data.SavedEQProfile
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.sin

/**
 * A short, honest hearing check: play each tone, tap what you can hear, and save an EQ curve
 * that lifts the bands you missed. It is a convenience tool, not a medical test.
 */
@Composable
fun HearingTestScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val heard = remember { mutableStateMapOf<Double, Boolean>() }

    SubSettingsScaffold(
        title = stringResource(R.string.ai_dj_title),
        onBack = { navController.navigateUp() },
    ) {
        Text(
            "Turn your volume to a comfortable level. Play each tone and tell us if you heard it.",
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(12.dp))

        EqPresets.Frequencies.forEach { frequency ->
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text("${frequency.toInt()} Hz", fontSize = 13.sp)
                Row {
                    Button(onClick = { playTone(frequency) }) { Text("Play") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { heard[frequency] = true }) { Text("Heard it") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { heard[frequency] = false }) { Text("Missed it") }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val answers = heard.toMap()
                val gains = DoubleArray(EqPresets.Frequencies.size) { i ->
                    if (answers[EqPresets.Frequencies[i]] == false) 4.5 else 0.0
                }
                val profile = SavedEQProfile(
                    id = "hearing-${System.currentTimeMillis()}",
                    name = "My hearing test",
                    deviceModel = "Hearing test",
                    bands = EqPresets.nodesFor(gains),
                    isCustom = true,
                    isActive = true,
                )
                scope.launch {
                    val repo = EQProfileRepository(context.applicationContext)
                    repo.saveProfile(profile)
                    repo.setActiveProfile(profile.id)
                }
            },
            enabled = heard.isNotEmpty(),
        ) { Text("Save as my EQ") }
        Spacer(Modifier.height(40.dp))
    }
}

private fun playTone(frequency: Double) {
    runCatching {
        val sampleRate = 44_100
        val samples = (sampleRate * 0.6).toInt()
        val pcm = ShortArray(samples)
        for (i in pcm.indices) {
            val attack = min(1.0, i / (sampleRate * 0.05))
            val release = min(1.0, (samples - i) / (sampleRate * 0.1))
            pcm[i] = (sin(2.0 * Math.PI * frequency * i / sampleRate) * 12_000 * min(attack, release)).toInt().toShort()
        }
        val track = AudioTrack(
            AudioManager.STREAM_MUSIC,
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            pcm.size * 2,
            AudioTrack.MODE_STATIC,
        )
        track.write(pcm, 0, pcm.size)
        track.play()
        Handler(Looper.getMainLooper()).postDelayed({ track.release() }, 900L)
    }
}
