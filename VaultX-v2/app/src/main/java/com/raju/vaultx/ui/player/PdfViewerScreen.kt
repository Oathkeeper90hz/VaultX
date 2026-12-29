package com.raju.vaultx.ui.player

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raju.vaultx.VaultXApp
import com.raju.vaultx.data.fs.FileItem
import com.raju.vaultx.ui.theme.LocalVxColors
import com.raju.vaultx.ui.vault.EnforceFlagSecureEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PdfViewerScreen(
    item: FileItem,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as VaultXApp
    val vx = LocalVxColors.current

    if (item.vaultId != null) EnforceFlagSecureEffect()

    var pageCount by remember { mutableIntStateOf(0) }
    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var tempVaultFile by remember { mutableStateOf<File?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    val listState = rememberLazyListState()

    val currentPage by remember {
        derivedStateOf { (listState.firstVisibleItemIndex + 1).coerceAtMost(pageCount.coerceAtLeast(1)) }
    }

    LaunchedEffect(item.path, item.vaultBlobPath) {
        withContext(Dispatchers.IO) {
            runCatching {
                val targetFile = if (item.vaultBlobPath != null) {
                    val privTmp = File(context.noBackupFilesDir, "vx_pdf_${System.nanoTime()}.pdf")
                    if (item.isVaultEncrypted) app.vaultCrypto.decryptFile(File(item.vaultBlobPath), privTmp)
                    else File(item.vaultBlobPath).copyTo(privTmp, overwrite = true)
                    tempVaultFile = privTmp
                    privTmp
                } else {
                    File(item.path)
                }
                val fd = ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val r = PdfRenderer(fd)
                pfd = fd
                renderer = r
                pageCount = r.pageCount
            }.onFailure { err ->
                errorMsg = "Cannot render PDF: ${err.message}"
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            runCatching { tempVaultFile?.delete() }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF141820))) {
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
            Column(Modifier.weight(1f)) {
                Text(item.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (pageCount > 0) {
                    Text("Page $currentPage / $pageCount", color = Color(0xFF94A3B8), fontSize = 11.sp)
                }
            }
            if (scale > 1.05f) {
                TextButton(onClick = { scale = 1f }) { Text("Reset Zoom", color = Color(0xFF38BDF8), fontSize = 12.sp) }
            }
        }

        if (errorMsg != null) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(errorMsg!!, color = Color(0xFFF87171))
            }
        } else if (renderer == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 3.5f)
                        }
                    }
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = scale, scaleY = scale),
                    contentPadding = PaddingValues(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(pageCount) { pageIdx ->
                        PdfPageBitmapItem(renderer = renderer!!, pageIndex = pageIdx)
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageBitmapItem(renderer: PdfRenderer, pageIndex: Int) {
    var bmp by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(renderer, pageIndex) {
        bmp = withContext(Dispatchers.IO) {
            synchronized(renderer) {
                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val targetW = 1080
                        val targetH = ((targetW.toFloat() / page.width.coerceAtLeast(1)) * page.height).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(AndroidColor.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }.getOrNull()
            }
        }
    }

    val loaded = bmp
    if (loaded != null) {
        Image(
            bitmap = loaded.asImageBitmap(),
            contentDescription = "Page ${pageIndex + 1}",
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth().background(Color.White)
        )
    } else {
        Box(
            modifier = Modifier.fillMaxWidth().height(420.dp).background(Color(0xFF1F242D)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp))
        }
    }
}
