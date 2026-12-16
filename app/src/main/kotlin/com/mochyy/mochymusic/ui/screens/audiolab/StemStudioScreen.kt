// StemStudioScreen.kt

package com.mochyy.mochymusic.ui.screens.audiolab

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.mochyy.mochymusic.constants.VocalCancelKey
import com.mochyy.mochymusic.constants.VocalCancelStrengthKey
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import com.mochyy.mochymusic.utils.rememberPreference

/**
 * Auralis Stem Studio. Vocal reduction runs in the playback effect chain, so it works on any song
 * as it plays with no download. It cancels centre-panned material, which is where most lead vocals
 * sit; results vary by mix and it is not source separation.
 */
@Composable
fun StemStudioScreen(navController: NavController) {
    val (enabled, setEnabled) = rememberPreference(VocalCancelKey, defaultValue = false)
    var strength by rememberPreference(VocalCancelStrengthKey, defaultValue = 1f)

    SubSettingsScaffold(
        title = "Stem Studio",
        onBack = { navController.navigateUp() },
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text("Vocal reduction", fontSize = 16.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Auralis cancels the centre of a stereo mix, where lead vocals usually sit. "
                    + "Best on stereo songs with the voice in the middle. Mono and surround tracks are left alone.",
                fontSize = 12.sp, lineHeight = 18.sp,
            )
            Spacer(Modifier.height(12.dp))
            androidx.compose.foundation.layout.Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text("Reduce vocals", modifier = Modifier.weight(1f), fontSize = 14.sp)
                Switch(checked = enabled, onCheckedChange = setEnabled)
            }
            Spacer(Modifier.height(12.dp))
            Text("Strength: ${(strength * 100).toInt()}%", fontSize = 13.sp)
            Slider(
                value = strength,
                onValueChange = { strength = it },
                valueRange = 0f..1f,
                enabled = enabled,
            )
            Spacer(Modifier.height(40.dp))
        }
    }
}
