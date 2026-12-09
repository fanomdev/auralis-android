// A QR code guests scan to join the host's queue from a plain browser, no install and no account

package com.mochyy.mochymusic.ui.screens.devices

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.ui.theme.InterFontFamily

@Composable
internal fun GuestQueueCard(link: DevicesLink) {
    val context = LocalContext.current
    val active by link.host.partyQueue.active.collectAsState()
    val guestUrl by link.host.partyQueue.url.collectAsState()

    GroupLabel(stringResource(R.string.guest_queue_group).uppercase())
    Card {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.guest_queue_title),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color.White,
                )
                Text(
                    stringResource(R.string.guest_queue_detail),
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = Muted,
                )
            }
            Spacer(Modifier.width(8.dp))
            PillButton(
                stringResource(if (active) R.string.guest_queue_stop else R.string.guest_queue_start),
                bright = active,
                onClick = {
                    if (active) {
                        link.host.partyQueue.stop()
                    } else if (!link.host.partyQueue.start()) {
                        Toast.makeText(context, R.string.party_need_player, Toast.LENGTH_LONG).show()
                    }
                },
            )
        }

        if (active) {
            val url = guestUrl
            if (url == null) {
                Text(
                    stringResource(R.string.guest_queue_no_address),
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                )
            } else {
                val qr = remember(url) { qrBitmap(url) }
                Image(
                    qr.asImageBitmap(),
                    contentDescription = stringResource(R.string.guest_queue_qr),
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentSize(Alignment.Center)
                        .size(200.dp)
                        .padding(top = 4.dp, bottom = 8.dp),
                )
                Text(
                    stringResource(R.string.guest_queue_hint),
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                )
                Text(
                    url,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    color = Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

private fun qrBitmap(text: String, size: Int = 512): Bitmap {
    val hints = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.MARGIN to 1,
    )
    val bits = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
    val bitmap = Bitmap.createBitmap(bits.width, bits.height, Bitmap.Config.ARGB_8888)
    for (x in 0 until bits.width) {
        for (y in 0 until bits.height) {
            bitmap.setPixel(x, y, if (bits[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
        }
    }
    return bitmap
}
