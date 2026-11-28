package com.gthrepwood.allday.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gthrepwood.allday.R
import com.gthrepwood.allday.data.Settings
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import org.json.JSONObject

/** Shows a QR code encoding the current settings ({wsUrl, loginName, password}) for "scan from QR". */
@Composable
fun SettingsQrDialog(settings: Settings, onDismiss: () -> Unit) {
    val json = remember(settings.wsUrl, settings.loginName, settings.password) {
        JSONObject().put("wsUrl", settings.wsUrl)
            .put("loginName", settings.loginName)
            .put("password", settings.password).toString()
    }
    val bitmap = remember(json) {
        runCatching { BarcodeEncoder().encodeBitmap(json, BarcodeFormat.QR_CODE, 400, 400).asImageBitmap() }
            .getOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_show_qr)) },
        text = {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                bitmap?.let {
                    Image(
                        it,
                        contentDescription = stringResource(R.string.menu_show_qr),
                        modifier = Modifier.size(240.dp)
                    )
                } ?: Text(stringResource(R.string.qr_unavailable))
                Text(
                    json,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}