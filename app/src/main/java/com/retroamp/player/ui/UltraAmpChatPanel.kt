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
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import com.retroamp.player.data.ChatSafetyModerator
import com.retroamp.player.data.ChatUser
import com.retroamp.player.data.UltraAmpPrefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PUBLIC_LOUNGE_CODES = ChatSafetyModerator.PUBLIC_LOUNGE_CODES

private data class PendingChatReport(
    val targetUserId: String,
    val targetHandle: String,
    val room: String,
    val messageId: Long = 0L,
    val excerpt: String = ""
)

@Composable
fun UltraAmpChatPanel(
    myClientId: String,
    myHandle: String,
    activeRoom: String,
    activeRoomLabel: String,
    activeRoomPassphrase: String,
    isE2eeActive: Boolean,
    isOnline: Boolean,
    statusError: String?,
    rooms: List<ChatRoom>,
    messages: List<ChatMessage>,
    onlineUsers: List<ChatUser>,
    dmThreads: List<ChatDmThread>,
    mutedUserIds: Set<String>,
    canShareNowPlaying: Boolean,
    onSelectRoom: (String, String) -> Unit,
    onCreatePrivateRoom: () -> Unit,
    onSetRoomPassphrase: (String, String) -> Unit,
    onOpenDm: (ChatUser) -> Unit,
    onOpenDmThread: (ChatDmThread) -> Unit,
    onToggleMuteUser: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onShareNowPlaying: () -> Unit,
    onPlaySharedTrack: (String, String) -> Unit,
    onUpdateHandle: (String) -> Unit,
    onRefresh: () -> Unit,
    onClose: () -> Unit
) {
    // 0 = CHAT, 1 = ROOMS, 2 = USERS / DMs, 3 = GAMES (CHESS)
    var activeTab by remember { mutableIntStateOf(0) }
    var draftText by remember { mutableStateOf("") }
    var joinCodeText by remember { mutableStateOf("") }
    var showHandleDialog by remember { mutableStateOf(false) }
    var handleDraft by remember(myHandle) { mutableStateOf(myHandle) }
    var showKeyDialog by remember { mutableStateOf(false) }
    var keyDraft by remember(activeRoom, activeRoomPassphrase) { mutableStateOf(activeRoomPassphrase) }

    val context = LocalContext.current
    var moderationEnabled by remember { mutableStateOf(UltraAmpPrefs.getChatModerationEnabled(context)) }
    var inviteOnlyMode by remember { mutableStateOf(UltraAmpPrefs.getChatInviteOnlyMode(context)) }
    var reportedMsgIds by remember { mutableStateOf(UltraAmpPrefs.getReportedMessageIds(context)) }
    var safetyBanner by remember { mutableStateOf<String?>(null) }
    var pendingReport by remember { mutableStateOf<PendingChatReport?>(null) }
    var selectedReportReason by remember { mutableStateOf(ChatSafetyModerator.REPORT_REASONS.first()) }
    var blockOnReport by remember { mutableStateOf(true) }

    val isPrivateRoom = !activeRoom.startsWith("dm:") && activeRoom.lowercase() !in PUBLIC_LOUNGE_CODES
    val isPublicBlockedByInviteOnly = inviteOnlyMode && ChatSafetyModerator.isPublicLounge(activeRoom)
    val visibleRooms = remember(rooms, inviteOnlyMode) {
        if (inviteOnlyMode) rooms.filter { !ChatSafetyModerator.isPublicLounge(it.code) } else rooms
    }
    val visibleOnlineUsers = remember(onlineUsers, inviteOnlyMode, myClientId) {
        if (inviteOnlyMode) {
            onlineUsers.filter { it.clientId == myClientId || !ChatSafetyModerator.isPublicLounge(it.room) }
        } else {
            onlineUsers
        }
    }
    val visibleMessages = remember(messages, mutedUserIds, reportedMsgIds) {
        messages.filter { it.senderId !in mutedUserIds && it.id.toString() !in reportedMsgIds }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(visibleMessages.size, activeRoom, activeTab) {
        if (activeTab == 0 && visibleMessages.isNotEmpty()) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(UltraAmpColors.ChassisDark)
            .ultraAmpBevel(recessed = false)
            .padding(4.dp)
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                val lock = if (isE2eeActive) "🔒 " else ""
                val badge = if (isOnline) "● ON" else "○ OFF"
                UltraAmpTitleBar("${lock}CHAT $activeRoomLabel [$badge]" + (UltraAmpColors.activeDeckName?.let { " • ${it.uppercase()}" } ?: ""))
            }
            if (isPrivateRoom) {
                UltraAmpButton(
                    label = if (activeRoomPassphrase.isNotBlank()) "KEY*" else "KEY",
                    onClick = {
                        keyDraft = activeRoomPassphrase
                        showKeyDialog = true
                    },
                    active = activeRoomPassphrase.isNotBlank(),
                    fontSize = 9.sp
                )
            }
            UltraAmpButton(
                label = "NAME",
                onClick = {
                    handleDraft = myHandle
                    showHandleDialog = true
                },
                fontSize = 9.sp
            )
            UltraAmpButton(label = "X", onClick = onClose, fontSize = 9.sp)
        }

        Spacer(Modifier.height(4.dp))

        // Tab Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            UltraAmpButton(
                label = "CHAT",
                onClick = { activeTab = 0 },
                modifier = Modifier.weight(1f),
                active = activeTab == 0,
                fontSize = 9.sp
            )
            UltraAmpButton(
                label = "ROOMS (${visibleRooms.size})",
                onClick = { activeTab = 1; onRefresh() },
                modifier = Modifier.weight(1f),
                active = activeTab == 1,
                fontSize = 9.sp
            )
            UltraAmpButton(
                label = "ONLINE (${visibleOnlineUsers.size})",
                onClick = { activeTab = 2; onRefresh() },
                modifier = Modifier.weight(1f),
                active = activeTab == 2,
                fontSize = 8.5.sp
            )
            UltraAmpButton(
                label = "GAMES",
                onClick = { activeTab = 3 },
                modifier = Modifier.weight(0.9f),
                active = activeTab == 3,
                fontSize = 8.5.sp
            )
        }

        Spacer(Modifier.height(3.dp))

        // Safety & Moderation Bar (Chat Moderation + Invite-Only Mode)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UltraAmpButton(
                label = if (moderationEnabled) "🛡 MOD: ON" else "🛡 MOD: OFF",
                onClick = {
                    moderationEnabled = !moderationEnabled
                    UltraAmpPrefs.setChatModerationEnabled(context, moderationEnabled)
                    safetyBanner = if (moderationEnabled) {
                        "Chat moderation filter & anti-spam enabled."
                    } else {
                        "Chat moderation filter paused."
                    }
                },
                active = moderationEnabled,
                modifier = Modifier.weight(1f),
                fontSize = 8.sp
            )
            UltraAmpButton(
                label = if (inviteOnlyMode) "🔒 INVITE-ONLY: ON" else "🌐 INVITE-ONLY: OFF",
                onClick = {
                    inviteOnlyMode = !inviteOnlyMode
                    UltraAmpPrefs.setChatInviteOnlyMode(context, inviteOnlyMode)
                    safetyBanner = if (inviteOnlyMode) {
                        "Invite-Only Mode ON: public lounges hidden. Use private rooms or DMs."
                    } else {
                        "Invite-Only Mode OFF: public lounges visible."
                    }
                },
                active = inviteOnlyMode,
                modifier = Modifier.weight(1.2f),
                fontSize = 8.sp
            )
        }

        if (!safetyBanner.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF14242E))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = safetyBanner ?: "",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                UltraAmpButton(label = "OK", onClick = { safetyBanner = null }, fontSize = 7.5.sp)
            }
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
                UltraAmpButton(label = "RETRY", onClick = onRefresh, fontSize = 8.sp)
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
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(5.dp)
                ) {
                    if (isPublicBlockedByInviteOnly) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "🔒 INVITE-ONLY MODE ACTIVE\nPublic lounge $activeRoomLabel is hidden. Create a private room or join an invited #CODE room to chat with friends only.",
                                color = UltraAmpColors.TitleBarGold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                UltraAmpButton(
                                    label = "+ 🔒 CREATE PRIVATE ROOM",
                                    onClick = { onCreatePrivateRoom() },
                                    active = true,
                                    fontSize = 9.sp
                                )
                                UltraAmpButton(
                                    label = "JOIN #CODE",
                                    onClick = { activeTab = 1 },
                                    fontSize = 9.sp
                                )
                            }
                        }
                    } else if (visibleMessages.isEmpty()) {
                        val encNote = when {
                            activeRoom.startsWith("dm:") && isE2eeActive -> "\n🔒 End-to-End Encrypted DM (ECDH P-256 + AES-256-GCM)"
                            isPrivateRoom && activeRoomPassphrase.isNotBlank() -> "\n🔒 E2EE Private Room (KEY: $activeRoomPassphrase)"
                            isPrivateRoom -> "\nTap KEY above to set a shared E2EE passphrase."
                            else -> "\nSay hi or tap ♫ to share your current track!"
                        }
                        Text(
                            text = if (isOnline) {
                                "Connected to $activeRoomLabel as $myHandle.$encNote"
                            } else {
                                "Connecting to Ultra-Amp Online Lounge...\n(Requires internet connection)"
                            },
                            color = UltraAmpColors.DimGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(visibleMessages, key = { it.id }) { msg ->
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
                                            text = "[$ts] ${if (msg.encrypted) "🔒 " else ""}",
                                            color = UltraAmpColors.DimGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.sp
                                        )
                                        Text(
                                            text = msg.senderHandle,
                                            color = if (isMine) UltraAmpColors.TitleBarGold else UltraAmpColors.NeonGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (!isMine) {
                                            Text(
                                                text = "⚑",
                                                color = Color(0xFFFF9966),
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.sp,
                                                modifier = Modifier
                                                    .clickable {
                                                        selectedReportReason = ChatSafetyModerator.REPORT_REASONS.first()
                                                        blockOnReport = true
                                                        pendingReport = PendingChatReport(
                                                            targetUserId = msg.senderId,
                                                            targetHandle = msg.senderHandle,
                                                            room = activeRoom,
                                                            messageId = msg.id,
                                                            excerpt = msg.text
                                                        )
                                                    }
                                                    .padding(horizontal = 4.dp)
                                            )
                                        }
                                    }
                                    if (msg.text.isNotBlank()) {
                                        val displayMsgText = ChatSafetyModerator.filterMessage(msg.text, moderationEnabled)
                                        Text(
                                            text = displayMsgText,
                                            color = UltraAmpColors.PlaylistActiveText,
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
                                                .ultraAmpBevel(recessed = false)
                                                .clickable(enabled = hasUrl) {
                                                    onPlaySharedTrack(msg.trackTitle, msg.trackUrl)
                                                }
                                                .padding(horizontal = 6.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (hasUrl) "▶ ${msg.trackTitle} [TAP TO ADD]" else "♫ NOW PLAYING: ${msg.trackTitle}",
                                                color = if (hasUrl) UltraAmpColors.TitleBarGold else UltraAmpColors.NeonGreen,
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
                                if (isE2eeActive) "🔒 Encrypted message..." else "Message $activeRoomLabel...",
                                color = UltraAmpColors.DimGreen,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = UltraAmpColors.NeonGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = UltraAmpColors.NeonGreen,
                            unfocusedBorderColor = UltraAmpColors.BevelDark,
                            focusedContainerColor = UltraAmpColors.LcdBlack,
                            unfocusedContainerColor = UltraAmpColors.LcdBlack
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    if (canShareNowPlaying) {
                        UltraAmpButton(
                            label = "♫",
                            onClick = onShareNowPlaying,
                            fontSize = 11.sp
                        )
                    }
                    UltraAmpButton(
                        label = "SEND",
                        onClick = {
                            if (isPublicBlockedByInviteOnly) {
                                safetyBanner = "Invite-Only Mode is ON. Create or join a private room first."
                            } else {
                                val t = draftText.trim()
                                if (t.isNotEmpty()) {
                                    val spamErr = if (moderationEnabled) ChatSafetyModerator.checkOutgoingSpam(t) else null
                                    if (spamErr != null) {
                                        safetyBanner = spamErr
                                    } else {
                                        val cleanText = ChatSafetyModerator.filterMessage(t, moderationEnabled)
                                        onSendMessage(cleanText)
                                        draftText = ""
                                    }
                                }
                            }
                        },
                        active = draftText.isNotBlank() && !isPublicBlockedByInviteOnly,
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
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UltraAmpButton(
                            label = "+ 🔒 ROOM",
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
                                    color = UltraAmpColors.DimGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                )
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = UltraAmpColors.TitleBarGold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = UltraAmpColors.TitleBarGold,
                                unfocusedBorderColor = UltraAmpColors.BevelDark,
                                focusedContainerColor = UltraAmpColors.ChassisDark,
                                unfocusedContainerColor = UltraAmpColors.ChassisDark
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        UltraAmpButton(
                            label = "JOIN",
                            onClick = {
                                val code = joinCodeText.trim().let { if (it.startsWith("#")) it else "#$it" }
                                if (code.length >= 5) {
                                    if (inviteOnlyMode && ChatSafetyModerator.isPublicLounge(code)) {
                                        safetyBanner = "Invite-Only Mode is ON — public lounge $code is blocked."
                                    } else {
                                        onSelectRoom(code, code)
                                        joinCodeText = ""
                                        activeTab = 0
                                    }
                                }
                            },
                            fontSize = 9.sp
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        items(visibleRooms, key = { it.code }) { room ->
                            val selected = activeRoom.equals(room.code, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (selected) UltraAmpColors.PlaylistActiveBg else Color(0xFF101820))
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
                                        color = if (selected) UltraAmpColors.TitleBarGold else UltraAmpColors.NeonGreen,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                    if (room.topic.isNotBlank()) {
                                        Text(
                                            text = room.topic,
                                            color = UltraAmpColors.DimGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = "${room.onlineCount} online",
                                    color = UltraAmpColors.TitleBarGold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }

            2 -> {
                // ONLINE USERS + DIRECT MESSAGES
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(215.dp)
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        Text(
                            text = "ONLINE LISTENERS (TAP FOR 🔒 E2EE DM)",
                            color = UltraAmpColors.TitleBarGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                    }
                    if (visibleOnlineUsers.isEmpty()) {
                        item {
                            Text(
                                text = "No other listeners online right now.",
                                color = UltraAmpColors.DimGreen,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    } else {
                        items(visibleOnlineUsers, key = { "u_${it.clientId}" }) { user ->
                            val isMe = user.clientId == myClientId
                            val isMuted = user.clientId in mutedUserIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF101820))
                                    .clickable(enabled = !isMe) {
                                        onOpenDm(user)
                                        activeTab = 0
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isMe) "${user.handle} (YOU) • ${user.room}" else "● ${user.handle} • ${user.room}",
                                        color = if (isMe) UltraAmpColors.TitleBarGold else UltraAmpColors.NeonGreen,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                    if (user.nowPlaying.isNotBlank()) {
                                        Text(
                                            text = "♫ ${user.nowPlaying}",
                                            color = UltraAmpColors.DimGreen,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (!isMe) {
                                    UltraAmpButton(
                                        label = if (isMuted) "UNBLOCK" else "BLOCK",
                                        onClick = { onToggleMuteUser(user.clientId) },
                                        active = isMuted,
                                        fontSize = 7.5.sp
                                    )
                                    UltraAmpButton(
                                        label = "⚑",
                                        onClick = {
                                            selectedReportReason = ChatSafetyModerator.REPORT_REASONS.first()
                                            blockOnReport = true
                                            pendingReport = PendingChatReport(
                                                targetUserId = user.clientId,
                                                targetHandle = user.handle,
                                                room = user.room
                                            )
                                        },
                                        fontSize = 8.sp
                                    )
                                    Text(
                                        text = "🔒DM ›",
                                        color = UltraAmpColors.TitleBarGold,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }
                    }

                    if (dmThreads.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "🔒 ENCRYPTED DIRECT MESSAGES",
                                color = UltraAmpColors.TitleBarGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        }
                        items(dmThreads, key = { "dm_${it.room}" }) { dm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (activeRoom == dm.room) UltraAmpColors.PlaylistActiveBg else Color(0xFF121A18))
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
                                        color = UltraAmpColors.NeonGreen,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = dm.lastText,
                                        color = UltraAmpColors.PlaylistActiveText,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "OPEN ›",
                                    color = UltraAmpColors.TitleBarGold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }
            3 -> {
                UltraChessGameView(
                    myClientId = myClientId,
                    myHandle = myHandle,
                    activeRoomLabel = activeRoomLabel,
                    isOnline = isOnline,
                    messages = visibleMessages,
                    onSendChatMessage = onSendMessage
                )
            }
        }
    }

    if (showHandleDialog) {
        AlertDialog(
            onDismissRequest = { showHandleDialog = false },
            containerColor = UltraAmpColors.ChassisDark,
            title = {
                Text(
                    "SET CHAT HANDLE",
                    color = UltraAmpColors.TitleBarGold,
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
                    textStyle = TextStyle(color = UltraAmpColors.NeonGreen, fontFamily = FontFamily.Monospace),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = UltraAmpColors.NeonGreen,
                        unfocusedBorderColor = UltraAmpColors.BevelDark,
                        focusedContainerColor = UltraAmpColors.LcdBlack,
                        unfocusedContainerColor = UltraAmpColors.LcdBlack
                    )
                )
            },
            confirmButton = {
                UltraAmpButton(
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
                UltraAmpButton(label = "CANCEL", onClick = { showHandleDialog = false })
            }
        )
    }

    if (showKeyDialog) {
        AlertDialog(
            onDismissRequest = { showKeyDialog = false },
            containerColor = UltraAmpColors.ChassisDark,
            title = {
                Text(
                    "🔒 ROOM E2EE KEY ($activeRoom)",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Share this room code & passphrase with friends. Messages are AES-256-GCM encrypted on-device.",
                        color = UltraAmpColors.PlaylistActiveText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { if (it.length <= 48) keyDraft = it },
                        singleLine = true,
                        label = { Text("Room Passphrase", fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                        textStyle = TextStyle(color = UltraAmpColors.TitleBarGold, fontFamily = FontFamily.Monospace),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = UltraAmpColors.TitleBarGold,
                            unfocusedBorderColor = UltraAmpColors.BevelDark,
                            focusedContainerColor = UltraAmpColors.LcdBlack,
                            unfocusedContainerColor = UltraAmpColors.LcdBlack
                        )
                    )
                }
            },
            confirmButton = {
                UltraAmpButton(
                    label = "SAVE KEY",
                    onClick = {
                        onSetRoomPassphrase(activeRoom, keyDraft.trim())
                        showKeyDialog = false
                    }
                )
            },
            dismissButton = {
                UltraAmpButton(label = "CANCEL", onClick = { showKeyDialog = false })
            }
        )
    }

    val activeReport = pendingReport
    if (activeReport != null) {
        AlertDialog(
            onDismissRequest = { pendingReport = null },
            containerColor = UltraAmpColors.ChassisMid,
            title = {
                Text(
                    "⚑ REPORT USER / CONTENT",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Reporting ${activeReport.targetHandle} in ${activeReport.room}",
                        color = UltraAmpColors.PlaylistActiveText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                    if (activeReport.excerpt.isNotBlank()) {
                        Text(
                            text = "\"${activeReport.excerpt.take(100)}\"",
                            color = UltraAmpColors.DimGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ChatSafetyModerator.REPORT_REASONS.forEach { reason ->
                        UltraAmpButton(
                            label = if (selectedReportReason == reason) "● $reason" else "○ $reason",
                            onClick = { selectedReportReason = reason },
                            active = selectedReportReason == reason,
                            modifier = Modifier.fillMaxWidth(),
                            fontSize = 8.5.sp
                        )
                    }
                    UltraAmpButton(
                        label = if (blockOnReport) "[X] ALSO BLOCK THIS USER" else "[ ] ALSO BLOCK THIS USER",
                        onClick = { blockOnReport = !blockOnReport },
                        active = blockOnReport,
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 8.5.sp
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    UltraAmpButton(
                        label = "REPORT",
                        active = true,
                        onClick = {
                            if (activeReport.messageId > 0L) {
                                UltraAmpPrefs.addReportedMessageId(context, activeReport.messageId)
                                reportedMsgIds = UltraAmpPrefs.getReportedMessageIds(context)
                            }
                            UltraAmpPrefs.recordModerationReport(
                                context = context,
                                targetHandle = activeReport.targetHandle,
                                targetId = activeReport.targetUserId,
                                room = activeReport.room,
                                reason = selectedReportReason,
                                excerpt = activeReport.excerpt
                            )
                            if (blockOnReport && activeReport.targetUserId !in mutedUserIds) {
                                onToggleMuteUser(activeReport.targetUserId)
                            }
                            safetyBanner = if (blockOnReport) {
                                "Reported ${activeReport.targetHandle} ($selectedReportReason) & blocked."
                            } else {
                                "Reported ${activeReport.targetHandle} ($selectedReportReason)."
                            }
                            pendingReport = null
                        },
                        fontSize = 9.sp
                    )
                    UltraAmpButton(
                        label = "EMAIL MOD",
                        onClick = {
                            if (activeReport.messageId > 0L) {
                                UltraAmpPrefs.addReportedMessageId(context, activeReport.messageId)
                                reportedMsgIds = UltraAmpPrefs.getReportedMessageIds(context)
                            }
                            UltraAmpPrefs.recordModerationReport(
                                context = context,
                                targetHandle = activeReport.targetHandle,
                                targetId = activeReport.targetUserId,
                                room = activeReport.room,
                                reason = selectedReportReason,
                                excerpt = activeReport.excerpt
                            )
                            if (blockOnReport && activeReport.targetUserId !in mutedUserIds) {
                                onToggleMuteUser(activeReport.targetUserId)
                            }
                            val subject = Uri.encode("Ultra-Amp Chat Report: ${activeReport.targetHandle}")
                            val body = Uri.encode(
                                "Room: ${activeReport.room}\n" +
                                "User: ${activeReport.targetHandle} (${activeReport.targetUserId})\n" +
                                "Reason: $selectedReportReason\n" +
                                "Message: ${activeReport.excerpt}"
                            )
                            try {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_SENDTO,
                                        Uri.parse("mailto:${ChatSafetyModerator.MODERATION_EMAIL}?subject=$subject&body=$body")
                                    )
                                )
                            } catch (_: Exception) {}
                            safetyBanner = "Report saved & moderator email opened."
                            pendingReport = null
                        },
                        fontSize = 8.5.sp
                    )
                }
            },
            dismissButton = {
                UltraAmpButton(label = "CANCEL", onClick = { pendingReport = null }, fontSize = 9.sp)
            }
        )
    }
}
