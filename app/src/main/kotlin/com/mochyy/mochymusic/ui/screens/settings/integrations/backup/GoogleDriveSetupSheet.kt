// asking for the person's own Google OAuth desktop client, since Google has no client that fits every build

package com.mochyy.mochymusic.ui.screens.settings.integrations.backup

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.ui.component.SheetLabel
import com.mochyy.mochymusic.ui.component.SheetPillButton
import com.mochyy.mochymusic.ui.component.SheetTextField
import com.mochyy.mochymusic.ui.screens.search.SearchColors
import com.mochyy.mochymusic.viewmodels.CloudBackupViewModel

private val ProblemColor = Color(0xFFFF8A80)

/**
 * Google only lets a build sign in with a client id that was made for it, and the id isn't a
 * secret. Asking for one here is what makes Drive backups work in a build that ships without
 * Google's keys, instead of showing "not set up" forever.
 */
@Composable
internal fun GoogleDriveSetupContent(
    viewModel: CloudBackupViewModel,
    onConfigured: () -> Unit,
) {
    var clientId by rememberSaveable { mutableStateOf(viewModel.googleClientId()) }
    var clientSecret by rememberSaveable { mutableStateOf(viewModel.googleClientSecret()) }
    var problem by remember { mutableStateOf<String?>(null) }
    val canSubmit = clientId.isNotBlank()

    fun submit() {
        if (!canSubmit) return
        if (clientId.trim().length < 10) {
            problem = "That doesn't look like a client ID."
            return
        }
        viewModel.configureGoogleDrive(clientId, clientSecret)
        onConfigured()
    }

    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text(stringResource(R.string.backup_google_setup_title), color = SearchColors.Primary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.backup_google_setup_body), color = SearchColors.Secondary, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(22.dp))

        SheetLabel(stringResource(R.string.backup_google_client_id))
        Spacer(Modifier.height(8.dp))
        SheetTextField(
            value = clientId,
            onValueChange = {
                clientId = it
                problem = null
            },
            placeholder = "1234567890-abc.apps.googleusercontent.com",
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
        )
        Spacer(Modifier.height(18.dp))

        SheetLabel(stringResource(R.string.backup_google_client_secret))
        Spacer(Modifier.height(8.dp))
        SheetTextField(
            value = clientSecret,
            onValueChange = {
                clientSecret = it
                problem = null
            },
            placeholder = "GOCSPX-…",
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
        )

        problem?.let {
            Text(it, color = ProblemColor, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 12.dp, start = 4.dp))
        }
        Spacer(Modifier.height(22.dp))

        SheetPillButton(
            text = stringResource(R.string.backup_google_save),
            onClick = ::submit,
            enabled = canSubmit,
        )
    }
}
