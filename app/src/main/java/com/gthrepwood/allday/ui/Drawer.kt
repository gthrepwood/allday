package com.gthrepwood.allday.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gthrepwood.allday.R

@Composable
fun AppDrawer(
    onSave: () -> Unit,
    onRestore: () -> Unit,
    onScanQr: () -> Unit,
    onShowQr: () -> Unit,
    onRemoveCompleted: () -> Unit,
    onToggleShowCompleted: () -> Unit,
    showCompleted: Boolean,
    onShare: () -> Unit,
    onSearch: () -> Unit,
    onAbout: () -> Unit,
    onSettings: () -> Unit
) {
    ModalDrawerSheet {
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(16.dp)
        )
        DrawerItem(R.string.menu_remove_completed, Icons.Default.Delete, onRemoveCompleted)
        DrawerItem(
            labelRes = R.string.menu_show_completed,
            icon = Icons.Default.Visibility,
            onClick = onToggleShowCompleted,
            selected = showCompleted
        )
        DrawerItem(R.string.menu_share, Icons.Default.Share, onShare)
        DrawerItem(R.string.menu_search, Icons.Default.Search, onSearch)
        DrawerItem(R.string.menu_save, Icons.Default.Save, onSave)
        DrawerItem(R.string.menu_restore, Icons.Default.Restore, onRestore)
        DrawerItem(R.string.menu_qr, Icons.Default.QrCodeScanner, onScanQr)
        DrawerItem(R.string.menu_show_qr, Icons.Default.QrCode, onShowQr)
        DrawerItem(R.string.menu_settings, Icons.Default.Settings, onSettings)
        DrawerItem(R.string.menu_about, Icons.Default.Info, onAbout)
    }
}

@Composable
private fun DrawerItem(labelRes: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, selected: Boolean = false) {
    NavigationDrawerItem(
        icon = { Icon(icon, contentDescription = null) },
        label = { Text(stringResource(labelRes)) },
        selected = selected,
        onClick = onClick
    )
}