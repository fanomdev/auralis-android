// Listen Together: one phone plays, the paired phones on the same wi-fi follow the same song and second

package com.mochyy.mochymusic.ui.screens.devices

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.link.party.PartyNow
import com.mochyy.mochymusic.link.phone.LiveDevice
import com.mochyy.mochymusic.ui.theme.InterFontFamily

/**
 * The Listen Together block of the device sheet. A phone hosts what it's playing, and every other
 * paired phone can join and hear the same song at the same second. The song travels as its id, so
 * each phone streams it itself and only the position is sent.
 */
@Composable
internal fun ListenTogetherCard(link: DevicesLink, live: List<LiveDevice>) {
    val context = LocalContext.current
    val hosting by link.host.party.active.collectAsState()
    val hostNow by link.host.party.now.collectAsState()
    val joined by link.party.joined.collectAsState()
    val guestNow by link.party.now.collectAsState()
    val problem by link.party.problem.collectAsState()

    // a phone only ever leads or follows, never both
    val hosts = live.filter { it.party && it.id != joined?.id }

    GroupLabel(stringResource(R.string.party_group).uppercase())
    Card {
        when {
            joined != null -> PartyRow(
                title = stringResource(R.string.party_listening_with, joined?.name.orEmpty()),
                detail = detailOf(guestNow) ?: stringResource(R.string.party_joining),
                action = stringResource(R.string.party_leave),
                bright = true,
                onClick = { link.party.leave() },
            )
            hosting -> PartyRow(
                title = stringResource(R.string.party_you_are_hosting),
                detail = detailOf(hostNow) ?: stringResource(R.string.party_nothing_playing),
                action = stringResource(R.string.party_stop),
                bright = true,
                onClick = { link.host.party.stop() },
            )
            else -> {
                PartyRow(
                    title = stringResource(R.string.party_start),
                    detail = stringResource(R.string.party_start_detail),
                    action = stringResource(R.string.party_start_action),
                    bright = false,
                    onClick = {
                        if (!link.host.party.start()) {
                            Toast.makeText(context, R.string.party_need_player, Toast.LENGTH_LONG).show()
                        }
                    },
                )
                hosts.forEach { host ->
                    Spacer(Modifier.height(8.dp))
                    PartyRow(
                        title = stringResource(R.string.party_join, host.name),
                        detail = stringResource(R.string.party_join_detail),
                        action = stringResource(R.string.party_join_action),
                        bright = false,
                        onClick = { link.party.join(host) },
                    )
                }
            }
        }
        problem?.let {
            Text(
                it,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = Color(0xFFFFB4A9),
                modifier = Modifier.padding(start = 46.dp, end = 16.dp, bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun detailOf(state: PartyNow?): String? {
    val song = state?.song ?: return null
    val who = state.hostName
    return if (state.listeners > 1) {
        stringResource(R.string.party_detail_listeners, song.title, state.listeners)
    } else {
        stringResource(R.string.party_detail, song.title, who)
    }
}

@Composable
private fun PartyRow(
    title: String,
    detail: String,
    action: String,
    bright: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                detail,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        PillButton(action, bright = bright, onClick = onClick)
    }
}
