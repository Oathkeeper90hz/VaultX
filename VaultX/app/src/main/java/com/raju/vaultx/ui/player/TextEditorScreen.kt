package com.raju.vaultx.ui.player

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raju.vaultx.VaultXApp
import com.raju.vaultx.data.fs.FileItem
import com.raju.vaultx.ui.theme.LocalVxColors
import com.raju.vaultx.ui.vault.EnforceFlagSecureEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun TextEditorScreen(item: FileItem, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as VaultXApp
    val vx = LocalVxColors.current
    val scope = rememberCoroutineScope()

    if (item.vaultId != null) EnforceFlagSecureEffect()

    var textContent by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var dirty by remember { mutableStateOf(false) }

    LaunchedEffect(item.path, item.vaultId) {
        loading = true
        textContent = if (item.vaultId != null) {
            app.vaultRepo.readVaultText(item.vaultId).getOrDefault("")
        } else {
            withContext(Dispatchers.IO) { runCatching { File(item.path).readText(Charsets.UTF_8) }.getOrDefault("") }
        }
        loading = false
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (item.vaultId != null) Color(0xFF0E2927) else vx.topBarBg)
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(item.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.vaultId != null) Text("Private Vault Editor", color = Color(0xFF99F6E4), fontSize = 11.sp)
            }
            IconButton(
                enabled = dirty,
                onClick = {
                    scope.launch {
                        val res = if (item.vaultId != null) app.vaultRepo.writeVaultText(item.vaultId, textContent)
                        else withContext(Dispatchers.IO) { runCatching { File(item.path).writeText(textContent, Charsets.UTF_8) } }
                        if (res.isSuccess) {
                            dirty = false
                            Toast.makeText(context, "Saved ${item.name}", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Save failed: ${res.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            ) { Icon(Icons.Filled.Save, contentDescription = "Save", tint = if (dirty) Color(0xFF4ADE80) else Color.Gray) }
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                BasicTextField(
                    value = textContent,
                    onValueChange = { textContent = it; dirty = true },
                    textStyle = TextStyle(
                        color = vx.primaryText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxSize().defaultMinSize(minHeight = 400.dp)
                )
            }
        }
    }
}
