package com.raju.vaultx.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raju.vaultx.data.db.HistoryItemEntity
import com.raju.vaultx.data.db.PinnedItemEntity
import com.raju.vaultx.data.fs.StorageVolumeInfo
import com.raju.vaultx.data.fs.formatCompactDate
import com.raju.vaultx.data.fs.formatSize
import com.raju.vaultx.ui.theme.LocalVxColors
import java.io.File

@Composable
fun AppNavigationDrawerContent(
    currentBrowserPath: String,
    volumes: List<StorageVolumeInfo>,
    pinnedItems: List<PinnedItemEntity>,
    historyItems: List<HistoryItemEntity>,
    hideVaultShortcut: Boolean,
    onNavigateHome: () -> Unit,
    onOpenPath: (path: String, isDir: Boolean) -> Unit,
    onTogglePinCurrentFolder: (path: String, displayName: String) -> Unit,
    onUnpin: (String) -> Unit,
    onReorderPinned: (fromIndex: Int, toIndex: Int) -> Unit,
    onClearHistory: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val vx = LocalVxColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val pinnedPaths = remember(pinnedItems) { pinnedItems.map { it.path }.toSet() }
    val currentFolderName = remember(currentBrowserPath, volumes) {
        if (currentBrowserPath.isBlank()) ""
        else volumes.firstOrNull { it.rootPath == currentBrowserPath }?.label
            ?: File(currentBrowserPath).name.ifBlank { currentBrowserPath }
    }
    val isCurrentPinned = currentBrowserPath.isNotBlank() && currentBrowserPath in pinnedPaths

    ModalDrawerSheet(
        modifier = Modifier.width(310.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerContentColor = vx.primaryText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(vx.topBarBg)
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DrawerTabButton(Icons.Filled.Home, selectedTab == 0, Modifier.weight(1f)) { selectedTab = 0 }
                DrawerTabButton(Icons.Filled.Star, selectedTab == 1, Modifier.weight(1f)) { selectedTab = 1 }
                DrawerTabButton(Icons.Filled.History, selectedTab == 2, Modifier.weight(1f)) { selectedTab = 2 }
            }
        }

        // Current Folder Location + Instant Pin Button inside Left Drawer!
        if (currentBrowserPath.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(vx.cardBg)
                    .border(1.dp, vx.pinTeal.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.FolderOpen, null, tint = vx.folderClassicGold, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("CURRENT FOLDER", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = vx.pinTeal)
                    Text(
                        currentFolderName,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = vx.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        currentBrowserPath,
                        fontSize = 10.sp,
                        color = vx.subtitleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                FilledTonalButton(
                    onClick = { onTogglePinCurrentFolder(currentBrowserPath, currentFolderName) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(
                        Icons.Filled.PushPin,
                        contentDescription = null,
                        tint = if (isCurrentPinned) vx.pinTeal else vx.primaryText,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isCurrentPinned) "Pinned" else "Pin", fontSize = 11.5.sp)
                }
            }
            HorizontalDivider(color = vx.dividerColor)
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    item {
                        DrawerRowItem(
                            icon = Icons.Filled.Home,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = "VaultX Home",
                            subtitle = "Dashboard & Media Folders",
                            onClick = onNavigateHome
                        )
                    }

                    itemsIndexed(volumes) { _, vol ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPath(vol.rootPath, true) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (vol.isRemovable) Icons.Filled.SdCard else Icons.Filled.Storage,
                                    contentDescription = vol.label,
                                    tint = if (vol.isRemovable) Color(0xFF14B8A6) else Color(0xFF38BDF8),
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    vol.label,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    color = vx.primaryText,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${vol.usedPercent}%",
                                    fontSize = 12.sp,
                                    color = vx.subtitleText,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { vol.usedPercent / 100f },
                                color = Color(0xFF38BDF8),
                                trackColor = vx.dividerColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 36.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "${formatSize(vol.usedBytes)} / ${formatSize(vol.totalBytes)}",
                                fontSize = 11.sp,
                                color = vx.subtitleText,
                                modifier = Modifier.padding(start = 36.dp)
                            )
                        }
                    }

                    if (pinnedItems.isNotEmpty()) {
                        item {
                            HorizontalDivider(color = vx.dividerColor, modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                "PINNED FOLDERS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = vx.subtitleText,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                        itemsIndexed(pinnedItems, key = { _, it -> it.path }) { _, pin ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenPath(pin.path, pin.isDirectory) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (pin.isDirectory) Icons.Filled.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                                    contentDescription = null,
                                    tint = if (pin.isDirectory) vx.folderClassicGold else Color(0xFF94A3B8),
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    pin.displayName,
                                    fontSize = 14.sp,
                                    color = vx.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onUnpin(pin.path) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Filled.PushPin, contentDescription = "Unpin", tint = vx.pinTeal, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    if (!hideVaultShortcut) {
                        item {
                            HorizontalDivider(color = vx.dividerColor, modifier = Modifier.padding(vertical = 4.dp))
                            DrawerRowItem(
                                icon = Icons.Filled.Lock,
                                iconTint = vx.vaultAccent,
                                title = "Private Vault",
                                subtitle = "Biometric & isolated vault",
                                onClick = onOpenVault
                            )
                        }
                    }
                }
            }

            1 -> {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Pinned Favorites (${pinnedItems.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = vx.primaryText,
                        modifier = Modifier.padding(16.dp)
                    )
                    if (pinnedItems.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "Open any folder and tap Pin at the top of this left drawer to bookmark it forever.",
                                fontSize = 13.sp,
                                color = vx.subtitleText
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(pinnedItems, key = { _, it -> it.path }) { idx, pin ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenPath(pin.path, pin.isDirectory) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (pin.isDirectory) Icons.Filled.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                                        contentDescription = null,
                                        tint = if (pin.isDirectory) vx.folderClassicGold else Color(0xFF94A3B8),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pin.displayName, fontSize = 13.sp, color = vx.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(pin.path, fontSize = 10.sp, color = vx.subtitleText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (idx > 0) {
                                        IconButton(onClick = { onReorderPinned(idx, idx - 1) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", tint = vx.primaryText, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    if (idx < pinnedItems.lastIndex) {
                                        IconButton(onClick = { onReorderPinned(idx, idx + 1) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", tint = vx.primaryText, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    IconButton(onClick = { onUnpin(pin.path) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Filled.Close, contentDescription = "Unpin", tint = vx.subtitleText, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Recent History", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = vx.primaryText)
                        if (historyItems.isNotEmpty()) {
                            TextButton(onClick = onClearHistory) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear", fontSize = 12.sp)
                            }
                        }
                    }
                    if (historyItems.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                            Text("No recent folders or files yet.", fontSize = 13.sp, color = vx.subtitleText)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(historyItems, key = { _, it -> it.path }) { _, h ->
                                DrawerRowItem(
                                    icon = if (h.isDirectory) Icons.Filled.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                                    iconTint = if (h.isDirectory) vx.folderClassicGold else Color(0xFF94A3B8),
                                    title = h.displayName,
                                    subtitle = formatCompactDate(h.accessedAtMs),
                                    onClick = { onOpenPath(h.path, h.isDirectory) }
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = vx.dividerColor)
        DrawerRowItem(
            icon = Icons.Filled.Settings,
            iconTint = vx.subtitleText,
            title = "Settings & Appearance",
            subtitle = "Theme, Icon Pack, SD Card, Vault",
            onClick = onOpenSettings
        )
        Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun DrawerTabButton(
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(4.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color.White else Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(22.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (selected) Color(0xFF38BDF8) else Color.Transparent)
        )
    }
}

@Composable
private fun DrawerRowItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val vx = LocalVxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = vx.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(subtitle, fontSize = 11.sp, color = vx.subtitleText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
