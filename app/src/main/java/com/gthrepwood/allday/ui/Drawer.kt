package com.gthrepwood.allday.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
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
    onTaskList: () -> Unit,
    onScanQr: () -> Unit,
    onShowQr: () -> Unit,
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
        DrawerItem(R.string.menu_task_list, Icons.AutoMirrored.Filled.List, onTaskList)
        DrawerItem(R.string.menu_search, Icons.Default.Search, onSearch)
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