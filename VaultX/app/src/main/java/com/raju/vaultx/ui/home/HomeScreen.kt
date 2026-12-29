package com.raju.vaultx.ui.home

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.raju.vaultx.data.fs.InstalledAppInfo
import com.raju.vaultx.data.fs.formatSize
import com.raju.vaultx.data.prefs.AppThemeMode
import com.raju.vaultx.ui.theme.LocalVxColors
import java.io.File

private data class DashboardTile(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val iconColor: Color,
    val lightBadgeBg: Color,
    val onClick: () -> Unit
)

@Composable
fun HomeDashboardScreen(
    homeState: HomeUiState,
    themeMode: AppThemeMode,
    hideVaultShortcut: Boolean,
    downloadsPath: String,
    onOpenDrawer: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenIconPack: () -> Unit,
    onRequestStoragePerms: () -> Unit,
    onOpenDirectory: (String) -> Unit,
    onOpenCategory: (key: String, title: String) -> Unit,
    onOpenApps: () -> Unit
) {
    val vx = LocalVxColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    val mainVol = homeState.volumes.firstOrNull { !it.isRemovable }
    val sdVol = homeState.volumes.firstOrNull { it.isRemovable }

    fun statSubtitle(key: String): String {
        val s = homeState.stats[key] ?: return "..."
        return if (!s.loaded) "..." else "${formatSize(s.totalBytes)} (${s.itemCount})"
    }

    // Lean 3x3 grid (9 core local tiles — Cloud, Remote & Access from PC removed!)
    val tiles = listOf(
        DashboardTile(
            key = "main",
            title = "Main storage",
            subtitle = mainVol?.let { "${formatSize(it.usedBytes)} / ${formatSize(it.totalBytes)}" } ?: "Internal",
            icon = Icons.Filled.Storage,
            iconColor = Color(0xFF38BDF8),
            lightBadgeBg = Color(0xFFE0F2FE),
            onClick = { mainVol?.let { onOpenDirectory(it.rootPath) } }
        ),
        DashboardTile(
            key = "sd",
            title = "SD card",
            subtitle = sdVol?.let { "${formatSize(it.usedBytes)} / ${formatSize(it.totalBytes)}" } ?: "Not detected",
            icon = Icons.Filled.SdCard,
            iconColor = Color(0xFF14B8A6),
            lightBadgeBg = Color(0xFFCCFBF1),
            onClick = { if (sdVol != null) onOpenDirectory(sdVol.rootPath) else onOpenSettings() }
        ),
        DashboardTile(
            key = "downloads",
            title = "Downloads",
            subtitle = statSubtitle("downloads"),
            icon = Icons.Filled.Download,
            iconColor = Color(0xFF06B6D4),
            lightBadgeBg = Color(0xFFCFFAFE),
            onClick = { onOpenDirectory(downloadsPath) }
        ),
        DashboardTile(
            key = "images",
            title = "Images",
            subtitle = statSubtitle("images"),
            icon = Icons.Filled.Image,
            iconColor = Color(0xFFA855F7),
            lightBadgeBg = Color(0xFFF3E8FF),
            onClick = { onOpenCategory("images", "Images") }
        ),
        DashboardTile(
            key = "audio",
            title = "Audio",
            subtitle = statSubtitle("audio"),
            icon = Icons.Filled.MusicNote,
            iconColor = Color(0xFF22C55E),
            lightBadgeBg = Color(0xFFDCFCE7),
            onClick = { onOpenCategory("audio", "Audio") }
        ),
        DashboardTile(
            key = "videos",
            title = "Videos",
            subtitle = statSubtitle("videos"),
            icon = Icons.Filled.Movie,
            iconColor = Color(0xFFEF4444),
            lightBadgeBg = Color(0xFFFEE2E2),
            onClick = { onOpenCategory("videos", "Videos") }
        ),
        DashboardTile(
            key = "documents",
            title = "Documents",
            subtitle = statSubtitle("documents"),
            icon = Icons.Filled.Description,
            iconColor = Color(0xFF3B82F6),
            lightBadgeBg = Color(0xFFDBEAFE),
            onClick = { onOpenCategory("documents", "Documents") }
        ),
        DashboardTile(
            key = "apps",
            title = "Apps",
            subtitle = statSubtitle("apps"),
            icon = Icons.Filled.Android,
            iconColor = Color(0xFF4ADE80),
            lightBadgeBg = Color(0xFFDCFCE7),
            onClick = onOpenApps
        ),
        DashboardTile(
            key = "new_files",
            title = "New files",
            subtitle = statSubtitle("new_files"),
            icon = Icons.Filled.Schedule,
            iconColor = Color(0xFF94A3B8),
            lightBadgeBg = Color(0xFFE2E8F0),
            onClick = { onOpenCategory("new_files", "New files") }
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(vx.topBarBg)
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onOpenDrawer) {
                Icon(Icons.Filled.Menu, contentDescription = "Menu", tint = vx.topBarContent)
            }
            Text(
                "VaultX",
                color = vx.topBarContent,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).padding(start = 6.dp)
            )
            IconButton(onClick = onCycleTheme) {
                Icon(
                    imageVector = when (themeMode) {
                        AppThemeMode.LIGHT -> Icons.Filled.LightMode
                        AppThemeMode.DARK -> Icons.Filled.DarkMode
                        AppThemeMode.AMOLED -> Icons.Filled.Brightness2
                        AppThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                    },
                    contentDescription = "Switch Theme",
                    tint = vx.topBarContent
                )
            }
            if (!hideVaultShortcut) {
                IconButton(onClick = onOpenVault) {
                    Icon(Icons.Filled.Lock, contentDescription = "Private Vault", tint = vx.vaultAccent)
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = vx.topBarContent)
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Settings") },
                        leadingIcon = { Icon(Icons.Filled.Settings, null) },
                        onClick = { menuExpanded = false; onOpenSettings() }
                    )
                    DropdownMenuItem(
                        text = { Text("Customize Icons") },
                        leadingIcon = { Icon(Icons.Filled.Palette, null) },
                        onClick = { menuExpanded = false; onOpenIconPack() }
                    )
                    DropdownMenuItem(
                        text = { Text("Storage Permissions") },
                        leadingIcon = { Icon(Icons.Filled.Security, null) },
                        onClick = { menuExpanded = false; onRequestStoragePerms() }
                    )
                }
            }
        }

        // Storage usage overview cards
        if (mainVol != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(vx.cardBg)
                    .border(0.75.dp, vx.dividerColor, RoundedCornerShape(12.dp))
                    .clickable { onOpenDirectory(mainVol.rootPath) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Storage, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Internal Storage", color = vx.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("${mainVol.usedPercent}% used", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { mainVol.usedPercent / 100f },
                        color = Color(0xFF38BDF8),
                        trackColor = vx.dividerColor,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${formatSize(mainVol.usedBytes)} used • ${formatSize(mainVol.freeBytes)} free",
                        color = vx.subtitleText,
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(tiles, key = { it.key }) { tile ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(vx.cardBg)
                        .border(0.75.dp, vx.dividerColor, RoundedCornerShape(14.dp))
                        .clickable(onClick = tile.onClick)
                        .padding(vertical = 16.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (vx.isDark) tile.iconColor.copy(alpha = 0.18f) else tile.lightBadgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tile.icon,
                            contentDescription = tile.title,
                            tint = tile.iconColor,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        tile.title,
                        color = vx.primaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        tile.subtitle,
                        color = vx.subtitleText,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun AppsManagerScreen(
    state: HomeUiState,
    onBack: () -> Unit,
    onToggleSystem: (Boolean) -> Unit,
    onExtractApk: (InstalledAppInfo) -> Unit
) {
    val vx = LocalVxColors.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(state.apps, query) {
        if (query.isBlank()) state.apps
        else state.apps.filter { it.appName.contains(query, true) || it.packageName.contains(query, true) }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(vx.topBarBg)
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text("Installed Apps (${filtered.size})", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                Text("System", color = Color.White, fontSize = 12.sp)
                Spacer(Modifier.width(4.dp))
                Switch(checked = state.includeSystemApps, onCheckedChange = onToggleSystem)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Filter apps...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(10.dp)
        )

        if (state.loadingApps) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(filtered, key = { it.packageName }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Android, null, tint = Color(0xFF4ADE80), modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.appName, color = vx.primaryText, fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${app.packageName} • v${app.versionName}", fontSize = 11.sp, color = vx.subtitleText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.formattedSize, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onExtractApk(app) }) {
                            Icon(Icons.Filled.Download, contentDescription = "Extract APK", tint = vx.primaryText)
                        }
                        IconButton(onClick = {
                            runCatching {
                                val f = File(app.apkPath)
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/vnd.android.package-archive"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Share ${app.appName} APK"))
                            }.onFailure {
                                Toast.makeText(context, "Extract APK first to share", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = "Share APK", tint = vx.primaryText)
                        }
                    }
                    HorizontalDivider(color = vx.dividerColor, thickness = 0.5.dp)
                }
            }
        }
    }
}
