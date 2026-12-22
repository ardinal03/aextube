package com.aextube.tv.ui.onboarding

import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.ui.components.TvFocusCard
import java.io.File

/**
 * Legacy AOSP STB-friendly local & USB directory browser fallback
 * for devices where Android's DocumentsUI (ACTION_OPEN_DOCUMENT) is missing.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun LocalFileBrowserDialog(
    onFileSelected: (File) -> Unit,
    onOpenSystemPicker: () -> Unit,
    onDismiss: () -> Unit,
) {
    val rootDirectories = remember { discoverStorageRoots() }
    var currentDir by remember { mutableStateOf<File?>(null) }
    val firstItemFocus = remember { FocusRequester() }

    val entries: List<File> = remember(currentDir, rootDirectories) {
        val dir = currentDir
        if (dir == null) {
            rootDirectories
        } else {
            dir.listFiles()
                ?.filter { file ->
                    !file.name.startsWith(".") &&
                        (file.isDirectory || isSupportedMediaListFile(file.name))
                }
                ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
                .orEmpty()
        }
    }

    LaunchedEffect(currentDir) {
        runCatching { firstItemFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD906090F))
            .padding(horizontal = 48.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF151C2B))
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(18.dp))
                .padding(22.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Select M3U / XMLTV File (USB & Storage)",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = currentDir?.absolutePath ?: "Choose Storage / USB Drive",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvFocusCard(
                        onClick = onOpenSystemPicker,
                        containerColor = Color(0xFF1E293B),
                        focusedContainerColor = Color(0xFF0369A1),
                    ) {
                        Text(
                            text = "System Picker",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                    TvFocusCard(
                        onClick = onDismiss,
                        containerColor = Color(0xFF1E293B),
                        focusedContainerColor = Color(0xFF475569),
                    ) {
                        Text(
                            text = "Close",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (currentDir != null) {
                    item(key = "parent_up") {
                        TvFocusCard(
                            onClick = {
                                val parent = currentDir?.parentFile
                                currentDir = if (parent != null && rootDirectories.any { currentDir == it }) {
                                    null
                                } else {
                                    parent
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(firstItemFocus),
                            containerColor = Color(0xFF1E293B),
                            focusedContainerColor = Color(0xFF254B7A),
                            focusedScale = 1.01f,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Parent folder",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Parent folder",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                if (entries.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = "No folders or .m3u / .m3u8 / .xml / .xml.gz files found here.",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    items(entries, key = { it.absolutePath }) { file ->
                        val isFirst = currentDir == null && file == entries.firstOrNull()
                        TvFocusCard(
                            onClick = {
                                if (file.isDirectory) {
                                    currentDir = file
                                } else {
                                    onFileSelected(file)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isFirst) Modifier.focusRequester(firstItemFocus) else Modifier),
                            containerColor = Color(0xFF0E1420),
                            focusedContainerColor = Color(0xFF233554),
                            focusedScale = 1.01f,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (file.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = if (file.isDirectory) Color(0xFF38BDF8) else Color(0xFFCBD5E1),
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (currentDir == null) {
                                        if (file == Environment.getExternalStorageDirectory()) {
                                            "Internal Storage (${file.absolutePath})"
                                        } else {
                                            "USB / Storage (${file.name})"
                                        }
                                    } else {
                                        file.name
                                    },
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun discoverStorageRoots(): List<File> {
    val roots = LinkedHashSet<File>()
    runCatching {
        val primary = Environment.getExternalStorageDirectory()
        if (primary != null && primary.exists() && primary.canRead()) {
            roots.add(primary)
        }
    }
    listOf("/storage", "/mnt/media_rw", "/mnt/usb").forEach { basePath ->
        val base = File(basePath)
        base.listFiles()?.forEach { child ->
            if (child.isDirectory &&
                child.canRead() &&
                child.name != "self" &&
                child.name != "emulated"
            ) {
                roots.add(child)
            }
        }
    }
    return roots.toList()
}

private fun isSupportedMediaListFile(fileName: String): Boolean {
    val lower = fileName.lowercase()
    return lower.endsWith(".m3u") ||
        lower.endsWith(".m3u8") ||
        lower.endsWith(".xml") ||
        lower.endsWith(".xml.gz")
}
