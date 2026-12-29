package com.raju.vaultx.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.raju.vaultx.data.db.CustomIconEntity
import com.raju.vaultx.data.fs.FileItem
import com.raju.vaultx.data.prefs.IconPackStyle
import com.raju.vaultx.service.media.AudioArtRequest
import com.raju.vaultx.service.media.VaultThumbRequest
import com.raju.vaultx.ui.theme.LocalVxColors
import java.io.File
import java.util.Locale

data class CustomGlyphOption(
    val key: String,
    val label: String,
    val vector: ImageVector
)

val CUSTOM_GLYPH_OPTIONS = listOf(
    CustomGlyphOption("folder", "Folder", Icons.Filled.Folder),
    CustomGlyphOption("star", "Star", Icons.Filled.Star),
    CustomGlyphOption("heart", "Heart", Icons.Filled.Favorite),
    CustomGlyphOption("lock", "Lock", Icons.Filled.Lock),
    CustomGlyphOption("camera", "Camera", Icons.Filled.CameraAlt),
    CustomGlyphOption("video", "Video", Icons.Filled.Movie),
    CustomGlyphOption("music", "Music", Icons.Filled.MusicNote),
    CustomGlyphOption("code", "Code", Icons.Filled.Code),
    CustomGlyphOption("game", "Game", Icons.Filled.SportsEsports),
    CustomGlyphOption("book", "Book", Icons.Filled.Book),
    CustomGlyphOption("work", "Work", Icons.Filled.Work),
    CustomGlyphOption("doc", "Doc", Icons.Filled.Description),
    CustomGlyphOption("download", "Download", Icons.Filled.Download),
    CustomGlyphOption("archive", "Archive", Icons.Filled.Archive),
    CustomGlyphOption("android", "App", Icons.Filled.Android)
)

val CUSTOM_TINT_SWATCHES = listOf(
    0xFFF0B43CL,
    0xFF38BDF8L,
    0xFF14B8A6L,
    0xFF22C55EL,
    0xFFEF4444L,
    0xFFA855F7L,
    0xFFF97316L,
    0xFFEC4899L,
    0xFF6366F1L,
    0xFF64748BL
)

fun glyphVectorForKey(key: String): ImageVector =
    CUSTOM_GLYPH_OPTIONS.firstOrNull { it.key == key }?.vector ?: Icons.Filled.Folder

@Composable
fun FileThumbnailOrIcon(
    item: FileItem,
    iconPack: IconPackStyle,
    customIcon: CustomIconEntity?,
    size: Dp = 42.dp
) {
    val vx = LocalVxColors.current
    val context = LocalContext.current

    if (customIcon != null) {
        val tint = Color(customIcon.tintArgb)
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(9.dp))
                .background(tint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = glyphVectorForKey(customIcon.glyphKey),
                contentDescription = item.name,
                tint = tint,
                modifier = Modifier.size(size * 0.64f)
            )
        }
        return
    }

    // Images & Videos -> Cached Thumbnail
    if (!item.isDirectory && (item.isImage || item.isVideo)) {
        val request = remember(item.path, item.vaultBlobPath, item.isVaultEncrypted) {
            if (item.vaultBlobPath != null) {
                ImageRequest.Builder(context)
                    .data(VaultThumbRequest(item.vaultBlobPath, item.isVaultEncrypted, item.isVideo))
                    .diskCachePolicy(CachePolicy.DISABLED)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .size(160)
                    .build()
            } else {
                ImageRequest.Builder(context)
                    .data(File(item.path))
                    .size(160)
                    .build()
            }
        }
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF202630)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = request,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (item.isVideo) {
                Icon(
                    imageVector = Icons.Filled.PlayCircle,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(size * 0.44f)
                )
            }
        }
        return
    }

    // Audio Songs -> Show Embedded Album Art Thumbnail if available (fallback to crisp green music icon!)
    if (!item.isDirectory && item.isAudio) {
        val artReq = remember(item.path, item.vaultBlobPath, item.isVaultEncrypted) {
            ImageRequest.Builder(context)
                .data(AudioArtRequest(item.path, item.vaultBlobPath, item.isVaultEncrypted))
                .diskCachePolicy(if (item.vaultBlobPath != null) CachePolicy.DISABLED else CachePolicy.ENABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .size(160)
                .build()
        }
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1F3A2B)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = item.name,
                tint = Color(0xFF4ADE80),
                modifier = Modifier.size(size * 0.56f)
            )
            AsyncImage(
                model = artReq,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    // Smart Folders
    if (item.isDirectory) {
        val folderTint = when (iconPack) {
            IconPackStyle.CLASSIC_GOLDEN -> vx.folderClassicGold
            IconPackStyle.MODERN_FLAT -> Color(0xFF38BDF8)
            IconPackStyle.MINIMAL_OUTLINE -> if (vx.isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
            IconPackStyle.VIBRANT_COLOR -> folderVibrantTint(item.name)
        }
        val badgeIcon = smartFolderBadge(item.name)
        val vector = if (iconPack == IconPackStyle.MINIMAL_OUTLINE) Icons.Filled.FolderOpen else Icons.Filled.Folder

        Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = vector,
                contentDescription = item.name,
                tint = folderTint,
                modifier = Modifier.size(size * 0.92f)
            )
            if (badgeIcon != null) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.padding(top = 4.dp).size(size * 0.35f)
                )
            }
        }
        return
    }

    // Other files
    val (fileVector, baseTint) = when {
        item.isApk -> Icons.Filled.Android to Color(0xFF4ADE80)
        item.isArchive -> Icons.Filled.Archive to Color(0xFFF59E0B)
        item.extension.equals("pdf", ignoreCase = true) -> Icons.Filled.Description to Color(0xFFEF4444)
        item.isTextEditable -> Icons.Filled.Description to Color(0xFF38BDF8)
        else -> Icons.AutoMirrored.Filled.InsertDriveFile to Color(0xFF94A3B8)
    }

    val finalTint = if (iconPack == IconPackStyle.MINIMAL_OUTLINE) {
        if (vx.isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    } else baseTint

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (iconPack == IconPackStyle.MINIMAL_OUTLINE) {
                    Modifier.border(1.dp, finalTint.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                } else {
                    Modifier.background(finalTint.copy(alpha = 0.16f))
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = fileVector,
            contentDescription = item.name,
            tint = finalTint,
            modifier = Modifier.size(size * 0.60f)
        )
    }
}

private fun smartFolderBadge(name: String): ImageVector? {
    return when (name.lowercase(Locale.US)) {
        "dcim", "camera" -> Icons.Filled.CameraAlt
        "documents", "docs" -> Icons.Filled.Description
        "download", "downloads" -> Icons.Filled.Download
        "movies", "videos" -> Icons.Filled.Movie
        "music", "audio", "recordings", "ringtones", "podcasts" -> Icons.Filled.MusicNote
        "pictures", "photos", "screenshots" -> Icons.Filled.PhotoLibrary
        "android" -> Icons.Filled.Android
        else -> null
    }
}

private fun folderVibrantTint(name: String): Color {
    return when (name.lowercase(Locale.US)) {
        "dcim", "pictures" -> Color(0xFFA855F7)
        "download", "downloads" -> Color(0xFF14B8A6)
        "movies", "videos" -> Color(0xFFEF4444)
        "music", "recordings" -> Color(0xFF22C55E)
        "documents" -> Color(0xFF38BDF8)
        else -> Color(0xFFF59E0B)
    }
}
