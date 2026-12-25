package com.retroamp.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.retroamp.player.data.ChatDmThread
import com.retroamp.player.data.ChatMessage
import com.retroamp.player.data.ChatRoom
import com.retroamp.player.data.ChatUser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RetroAmpChatPanel(
    myClientId: String,
    myHandle: String,
    activeRoom: String,
    activeRoomLabel: String,
    isOnline: Boolean,
    statusError: String?,
    rooms: List<ChatRoom>,
    messages: List<ChatMessage>,
    onlineUsers: List<ChatUser>,
    dmThreads: List<ChatDmThread>,
    canShareNowPlaying: Boolean,
    onSelectRoom: (String, String) -> Unit,
    onCreatePrivateRoom: () -> Unit,
    onOpenDm: (ChatUser) -> Unit,
    onOpenDmThread: (ChatDmThread) -> Unit,
    onSendMessage: (String) -> Unit,
    onShareNowPlaying: () -> Unit,
    onPlaySharedTrack: (String, String) -> Unit,
    onUpdateHandle: (String) -> Unit,
    onRefresh: () -> Unit,
    onClose: () -> Unit
) {
    // 0 = CHAT, 1 = ROOMS, 2 = USERS / DMs
    var activeTab by remember { mutableIntStateOf(0) }
    var draftText by remember { mutableStateOf("") }
    var joinCodeText by remember { mutableStateOf("") }
    var showHandleDialog by remember { mutableStateOf(false) }
    var handleDraft by remember(myHandle) { mutableStateOf(myHandle) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, activeRoom, activeTab) {
        if (activeTab == 0 && messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(RetroAmpColors.ChassisDark)
            .retroAmpBevel(recessed = false)
            .padding(4.dp)
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                val badge = if (isOnline) "● ONLINE" else "○ OFFLINE"
                RetroAmpTitleBar("CHAT $activeRoomLabel [$badge]")
            }
            RetroAmpButton(
                label = "NAME",
                onClick = {
                    handleDraft = myHandle
                    showHandleDialog = true
                },
                fontSize = 9.sp
            )
            RetroAmpButton(label = "X", onClick = onClose, fontSize = 9.sp)
        }

        Spacer(Modifier.height(4.dp))

        // Tab Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            RetroAmpButton(
                label = "CHAT",
                onClick = { activeTab = 0 },
                modifier = Modifier.weight(1f),
                active = activeTab == 0,
                fontSize = 9.sp
            )
            RetroAmpButton(
                label = "ROOMS (${rooms.size})",
                onClick = { activeTab = 1; onRefresh() },
                modifier = Modifier.weight(1f),
                active = activeTab == 1,
                fontSize = 9.sp
            )
            RetroAmpButton(
                label = "ONLINE (${onlineUsers.size})",
                onClick = { activeTab = 2; onRefresh() },
                modifier = Modifier.weight(1f),
                active = activeTab == 2,
                fontSize = 9.sp
            )
        }

        if (!statusError.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF2B1212))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = statusError,
                    color = Color(0xFFFF8888),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                RetroAmpButton(label = "RETRY", onClick = onRefresh, fontSize = 8.sp)
            }
        }

        Spacer(Modifier.height(4.dp))

        when (activeTab) {
            0 -> {
                // LIVE CHAT LOG
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .background(RetroAmpColors.LcdBlack)
                        .retroAmpBevel(recessed = true)
                        .padding(5.dp)
                ) {
                    if (messages.isEmpty()) {
                        Text(
                            text = if (isOnline) {
                                "Connected to $activeRoomLabel as $myHandle.\nSay hi or tap SHARE to post your current track!"
                            } else {
                                "Connecting to Retro-Amp Online Lounge...\n(Requires internet connection)"
                            },
                            color = RetroAmpColors.DimGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isMine = msg.senderId == myClientId
                                val ts = if (msg.createdAtMs > 0L) timeFmt.format(Date(msg.createdAtMs)) else ""
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isMine) Color(0xFF0A1F14) else Color.Transparent)
                                        .padding(horizontal = 3.dp, vertical = 2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "[$ts] ",
                                            color = RetroAmpColors.DimGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.sp
                                        )
                                        Text(
                                            text = msg.senderHandle,
                                            color = if (isMine) RetroAmpColors.TitleBarGold else RetroAmpColors.NeonGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (msg.text.isNotBlank()) {
                                        Text(
                                            text = msg.text,
                                            color = RetroAmpColors.PlaylistActiveText,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp
                                        )
                                    }
                                    if (msg.trackTitle.isNotBlank()) {
                                        val hasUrl = msg.trackUrl.startsWith("http://") || msg.trackUrl.startsWith("https://")
                                        Row(
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .background(Color(0xFF152A22))
                                                .retroAmpBevel(recessed = false)
                                                .clickable(enabled = hasUrl) {
                                                    onPlaySharedTrack(msg.trackTitle, msg.trackUrl)
                                                }
                                                .padding(horizontal = 6.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (hasUrl) "▶ ${msg.trackTitle} [TAP TO ADD]" else "♫ NOW PLAYING: ${msg.trackTitle}",
                                                color = if (hasUrl) RetroAmpColors.TitleBarGold else RetroAmpColors.NeonGreen,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 9.sp,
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

                Spacer(Modifier.height(4.dp))

                // Message Composer Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { if (it.length <= 500) draftText = it },
                        placeholder = {
                            Text(
                                "Message $activeRoomLabel...",
                                color = RetroAmpColors.DimGreen,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = RetroAmpColors.NeonGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RetroAmpColors.NeonGreen,
                            unfocusedBorderColor = RetroAmpColors.BevelDark,
                            focusedContainerColor = RetroAmpColors.LcdBlack,
                            unfocusedContainerColor = RetroAmpColors.LcdBlack
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    if (canShareNowPlaying) {
                        RetroAmpButton(
                            label = "♫",
                            onClick = onShareNowPlaying,
                            fontSize = 11.sp
                        )
                    }
                    RetroAmpButton(
                        label = "SEND",
                        onClick = {
                            val t = draftText.trim()
                            if (t.isNotEmpty()) {
                                onSendMessage(t)
                                draftText = ""
                            }
                        },
                        active = draftText.isNotBlank(),
                        fontSize = 10.sp
                    )
                }
            }

            1 -> {
                // PUBLIC & PRIVATE ROOMS
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(215.dp)
                        .background(RetroAmpColors.LcdBlack)
                        .retroAmpBevel(recessed = true)
                        .padding(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RetroAmpButton(
                            label = "+ PRIVATE ROOM",
                            onClick = {
                                onCreatePrivateRoom()
                                activeTab = 0
                            },
                            fontSize = 9.sp
                        )
                        OutlinedTextField(
                            value = joinCodeText,
                            onValueChange = { if (it.length <= 12) joinCodeText = it.uppercase() },
                            placeholder = {
                                Text(
                                    "#CODE",
                                    color = RetroAmpColors.DimGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                )
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = RetroAmpColors.TitleBarGold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RetroAmpColors.TitleBarGold,
                                unfocusedBorderColor = RetroAmpColors.BevelDark,
                                focusedContainerColor = RetroAmpColors.ChassisDark,
                                unfocusedContainerColor = RetroAmpColors.ChassisDark
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        RetroAmpButton(
                            label = "JOIN",
                            onClick = {
                                val code = joinCodeText.trim().let { if (it.startsWith("#")) it else "#$it" }
                                if (code.length >= 5) {
                                    onSelectRoom(code, code)
                                    joinCodeText = ""
                                    activeTab = 0
                                }
                            },
                            fontSize = 9.sp
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        items(rooms, key = { it.code }) { room ->
                            val selected = activeRoom.equals(room.code, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (selected) RetroAmpColors.PlaylistActiveBg else Color(0xFF101820))
                                    .clickable {
                                        onSelectRoom(room.code, room.code)
                                        activeTab = 0
                                    }
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${room.code} — ${room.name}",
                                        color = if (selected) RetroAmpColors.TitleBarGold else RetroAmpColors.NeonGreen,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                    if (room.topic.isNotBlank()) {
                                        Text(
                                            text = room.topic,
                                            color = RetroAmpColors.DimGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = "${room.onlineCount} online",
                                    color = RetroAmpColors.TitleBarGold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                // ONLINE USERS + DIRECT MESSAGES
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(215.dp)
                        .background(RetroAmpColors.LcdBlack)
                        .retroAmpBevel(recessed = true)
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        Text(
                            text = "ONLINE LISTENERS (TAP TO DM)",
                            color = RetroAmpColors.TitleBarGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                    }
                    if (onlineUsers.isEmpty()) {
                        item {
                            Text(
                                text = "No other listeners online right now.",
                                color = RetroAmpColors.DimGreen,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    } else {
                        items(onlineUsers, key = { "u_${it.clientId}" }) { user ->
                            val isMe = user.clientId == myClientId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF101820))
                                    .clickable(enabled = !isMe) {
                                        onOpenDm(user)
                                        activeTab = 0
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isMe) "${user.handle} (YOU) • ${user.room}" else "● ${user.handle} • ${user.room}",
                                        color = if (isMe) RetroAmpColors.TitleBarGold else RetroAmpColors.NeonGreen,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                    if (user.nowPlaying.isNotBlank()) {
                                        Text(
                                            text = "♫ ${user.nowPlaying}",
                                            color = RetroAmpColors.DimGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (!isMe) {
                                    Text(
                                        text = "DM ›",
                                        color = RetroAmpColors.TitleBarGold,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }

                    if (dmThreads.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "DIRECT MESSAGES",
                                color = RetroAmpColors.TitleBarGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        }
                        items(dmThreads, key = { "dm_${it.room}" }) { dm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (activeRoom == dm.room) RetroAmpColors.PlaylistActiveBg else Color(0xFF121A18))
                                    .clickable {
                                        onOpenDmThread(dm)
                                        activeTab = 0
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${if (dm.peerOnline) "●" else "○"} @${dm.peerHandle}",
                                        color = RetroAmpColors.NeonGreen,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = dm.lastText,
                                        color = RetroAmpColors.PlaylistActiveText,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "OPEN ›",
                                    color = RetroAmpColors.TitleBarGold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHandleDialog) {
        AlertDialog(
            onDismissRequest = { showHandleDialog = false },
            containerColor = RetroAmpColors.ChassisDark,
            title = {
                Text(
                    "SET CHAT HANDLE",
                    color = RetroAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            },
            text = {
                OutlinedTextField(
                    value = handleDraft,
                    onValueChange = { if (it.length <= 24) handleDraft = it },
                    singleLine = true,
                    label = { Text("Your Handle", fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                    textStyle = TextStyle(color = RetroAmpColors.NeonGreen, fontFamily = FontFamily.Monospace),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RetroAmpColors.NeonGreen,
                        unfocusedBorderColor = RetroAmpColors.BevelDark,
                        focusedContainerColor = RetroAmpColors.LcdBlack,
                        unfocusedContainerColor = RetroAmpColors.LcdBlack
                    )
                )
            },
            confirmButton = {
                RetroAmpButton(
                    label = "SAVE",
                    onClick = {
                        val cleaned = handleDraft.trim()
                        if (cleaned.length >= 2) {
                            onUpdateHandle(cleaned)
                        }
                        showHandleDialog = false
                    }
                )
            },
            dismissButton = {
                RetroAmpButton(label = "CANCEL", onClick = { showHandleDialog = false })
            }
        )
    }
}
