package com.retroamp.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.retroamp.player.data.DeviceMediaFile
import com.retroamp.player.data.Playlist
import com.retroamp.player.data.Track

@Composable
fun PlaylistManagerDialog(
    playlists: List<Playlist>,
    activePlaylistId: Long?,
    allTracks: List<Track>,
    activePlaylistTrackHashes: Set<String>,
    onSelectPlaylist: (Long?) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onAddLibraryTracksToActive: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var showPickFromLibrary by remember { mutableStateOf(false) }
    var selectedHashes by remember { mutableStateOf<Set<String>>(emptySet()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.82f)
                .ultraAmpDialogSurface(UltraAmpColors.ChassisMid)
                .padding(if (UltraAmpColors.activeDialogCornerRadius >= 14.dp) 10.dp else 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .ultraAmpDialogHeaderBar()
                    .background(UltraAmpColors.TitleBarActive)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (showPickFromLibrary) "ADD FROM LIBRARY TO PLAYLIST" else "PLAYLIST MANAGER",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
                UltraAmpButton(label = "X", onClick = onDismiss, fontSize = 10.sp)
            }

            Spacer(Modifier.height(6.dp))

            if (showPickFromLibrary && activePlaylistId != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UltraAmpButton(
                        label = "← BACK",
                        onClick = {
                            showPickFromLibrary = false
                            selectedHashes = emptySet()
                        },
                        fontSize = 10.sp
                    )
                    UltraAmpButton(
                        label = "ADD SELECTED (${selectedHashes.size})",
                        active = selectedHashes.isNotEmpty(),
                        onClick = {
                            if (selectedHashes.isNotEmpty()) {
                                onAddLibraryTracksToActive(selectedHashes.toList())
                                showPickFromLibrary = false
                                selectedHashes = emptySet()
                            }
                        },
                        fontSize = 10.sp
                    )
                }

                Spacer(Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(4.dp)
                ) {
                    if (allTracks.isEmpty()) {
                        Text(
                            text = "No tracks in library yet.",
                            color = UltraAmpColors.DimGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(allTracks, key = { it.sha256 }) { track ->
                                val alreadyIn = track.sha256 in activePlaylistTrackHashes
                                val isChecked = track.sha256 in selectedHashes
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isChecked) UltraAmpColors.PlaylistActiveBg else Color.Transparent)
                                        .clickable(enabled = !alreadyIn) {
                                            selectedHashes = if (isChecked) {
                                                selectedHashes - track.sha256
                                            } else {
                                                selectedHashes + track.sha256
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = (if (alreadyIn) "[✓] " else if (isChecked) "[X] " else "[ ] ") + track.title,
                                        color = if (alreadyIn) UltraAmpColors.DimGreen else if (isChecked) Color.White else UltraAmpColors.NeonGreen,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Create new playlist row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        placeholder = {
                            Text("New playlist name...", color = Color(0xFF6B7394), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        },
                        textStyle = TextStyle(color = UltraAmpColors.NeonGreen, fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = UltraAmpColors.NeonGreen,
                            unfocusedBorderColor = UltraAmpColors.BevelLight,
                            focusedContainerColor = UltraAmpColors.LcdBlack,
                            unfocusedContainerColor = UltraAmpColors.LcdBlack
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    UltraAmpButton(
                        label = "+ NEW",
                        active = newName.trim().isNotEmpty(),
                        onClick = {
                            val clean = newName.trim()
                            if (clean.isNotEmpty()) {
                                onCreatePlaylist(clean)
                                newName = ""
                            }
                        },
                        fontSize = 10.sp
                    )
                }

                if (activePlaylistId != null) {
                    Spacer(Modifier.height(6.dp))
                    UltraAmpButton(
                        label = "+ ADD SONGS FROM ALL TRACKS TO THIS PLAYLIST",
                        active = true,
                        onClick = {
                            selectedHashes = emptySet()
                            showPickFromLibrary = true
                        },
                        fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(4.dp)
                ) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item(key = "all_tracks") {
                            val isAct = activePlaylistId == null
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isAct) UltraAmpColors.PlaylistActiveBg else Color.Transparent)
                                    .clickable { onSelectPlaylist(null) }
                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = (if (isAct) "▶ " else "") + "ALL TRACKS (${allTracks.size})",
                                    color = if (isAct) Color.White else UltraAmpColors.NeonGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "LIBRARY",
                                    color = UltraAmpColors.TitleBarGold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        items(playlists, key = { it.id }) { pl ->
                            val isAct = activePlaylistId == pl.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isAct) UltraAmpColors.PlaylistActiveBg else Color.Transparent)
                                    .clickable { onSelectPlaylist(pl.id) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = (if (isAct) "▶ " else "") + pl.name,
                                    color = if (isAct) Color.White else UltraAmpColors.NeonGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isAct) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(6.dp))
                                UltraAmpButton(
                                    label = "DEL",
                                    onClick = { onDeletePlaylist(pl.id) },
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DeviceMediaPickerDialog(
    files: List<DeviceMediaFile>,
    isScanning: Boolean,
    activePlaylistLabel: String,
    onImportSelected: (List<DeviceMediaFile>) -> Unit,
    onRescan: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filterTab by remember { mutableIntStateOf(0) } // 0=ALL, 1=AUDIO, 2=VIDEO
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val filtered = remember(files, query, filterTab) {
        val q = query.trim().lowercase()
        files.filter { f ->
            val typeOk = when (filterTab) {
                1 -> !f.isVideo
                2 -> f.isVideo
                else -> true
            }
            val textOk = q.isEmpty() ||
                f.title.lowercase().contains(q) ||
                f.artist.lowercase().contains(q)
            typeOk && textOk
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.88f)
                .ultraAmpDialogSurface(UltraAmpColors.ChassisMid)
                .padding(if (UltraAmpColors.activeDialogCornerRadius >= 14.dp) 10.dp else 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .ultraAmpDialogHeaderBar()
                    .background(UltraAmpColors.TitleBarActive)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "PHONE STORAGE → $activePlaylistLabel",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                UltraAmpButton(label = "X", onClick = onDismiss, fontSize = 10.sp)
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = {
                        Text("Filter phone songs & videos...", color = Color(0xFF6B7394), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    },
                    textStyle = TextStyle(color = UltraAmpColors.NeonGreen, fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = UltraAmpColors.NeonGreen,
                        unfocusedBorderColor = UltraAmpColors.BevelLight,
                        focusedContainerColor = UltraAmpColors.LcdBlack,
                        unfocusedContainerColor = UltraAmpColors.LcdBlack
                    ),
                    modifier = Modifier.weight(1f)
                )
                UltraAmpButton(label = "RESCAN", onClick = onRescan, fontSize = 9.sp)
            }

            Spacer(Modifier.height(5.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("ALL", "AUDIO", "VIDEO").forEachIndexed { idx, lbl ->
                    UltraAmpButton(
                        label = lbl,
                        active = filterTab == idx,
                        onClick = { filterTab = idx },
                        modifier = Modifier.weight(1f),
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(UltraAmpColors.LcdBlack)
                    .ultraAmpBevel(recessed = true)
                    .padding(4.dp)
            ) {
                when {
                    isScanning -> {
                        Text(
                            text = "SCANNING PHONE STORAGE...",
                            color = UltraAmpColors.NeonGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    filtered.isEmpty() -> {
                        Text(
                            text = "No matching media found on internal storage.\nGrant media permission or tap + ADD to pick manually.",
                            color = UltraAmpColors.DimGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.align(Alignment.Center).padding(12.dp)
                        )
                    }
                    else -> {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(filtered, key = { it.id }) { item ->
                                val isChecked = item.id in selectedIds
                                val durSec = (item.durationMs / 1000L).coerceAtLeast(0L)
                                val durStr = "%d:%02d".format(durSec / 60L, durSec % 60L)
                                val tag = if (item.isVideo) "[VID] " else ""

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isChecked) UltraAmpColors.PlaylistActiveBg else Color.Transparent)
                                        .clickable {
                                            selectedIds = if (isChecked) selectedIds - item.id else selectedIds + item.id
                                        }
                                        .padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = (if (isChecked) "[✓] " else "[ ] ") + tag + item.title,
                                            color = if (isChecked) Color.White else UltraAmpColors.NeonGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.artist} • $durStr",
                                            color = if (isChecked) Color(0xFFB8E8B8) else UltraAmpColors.DimGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                UltraAmpButton(
                    label = "ALL (${filtered.size})",
                    onClick = { selectedIds = filtered.map { it.id }.toSet() },
                    fontSize = 10.sp
                )
                UltraAmpButton(
                    label = "CLEAR",
                    onClick = { selectedIds = emptySet() },
                    fontSize = 10.sp
                )
                UltraAmpButton(
                    label = "IMPORT (${selectedIds.size})",
                    active = selectedIds.isNotEmpty(),
                    onClick = {
                        val chosen = files.filter { it.id in selectedIds }
                        if (chosen.isNotEmpty()) {
                            onImportSelected(chosen)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 10.sp
                )
            }
        }
    }
}
