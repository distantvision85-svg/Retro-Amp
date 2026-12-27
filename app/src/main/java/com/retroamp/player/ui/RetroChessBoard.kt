package com.retroamp.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.ChatMessage
import com.retroamp.player.data.ChessColor
import com.retroamp.player.data.ChessState
import com.retroamp.player.data.ChessStatus
import com.retroamp.player.data.RetroChessEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Interactive retro-styled Chess game inside the Retro-Amp Chat panel's GAMES tab.
 * Supports:
 * - Mode 0 (VS BOT): Play White against the built-in 2-ply alpha-beta Retro-Bot AI
 * - Mode 1 (2P LOCAL): Pass-and-play two-player chess on the same device
 * - Mode 2 (ROOM LIVE): Live multiplayer chess synced over the active chat room / DM
 */
@Composable
fun RetroChessGameView(
    myClientId: String,
    myHandle: String,
    activeRoomLabel: String,
    isOnline: Boolean,
    messages: List<ChatMessage>,
    onSendChatMessage: (String) -> Unit
) {
    // 0 = VS BOT, 1 = 2P LOCAL, 2 = ROOM LIVE
    var gameMode by remember { mutableIntStateOf(0) }
    var localState by remember { mutableStateOf(RetroChessEngine.initialState()) }
    val localHistory = remember { mutableStateListOf<ChessState>() }
    var selectedSq by remember { mutableIntStateOf(-1) }
    var boardFlipped by remember { mutableStateOf(false) }
    var botThinking by remember { mutableStateOf(false) }

    val roomSnapshot = remember(messages) {
        RetroChessEngine.replayFromChatMessages(messages)
    }

    val activeState = if (gameMode == 2) roomSnapshot.state else localState
    val status = remember(activeState) { RetroChessEngine.gameStatus(activeState) }
    val legalTargets = remember(activeState, selectedSq) {
        if (selectedSq in 0..63) {
            RetroChessEngine.legalMovesForSquare(activeState, selectedSq).map { it.to }.toSet()
        } else {
            emptySet()
        }
    }
    val kingInCheckSq = remember(activeState, status) {
        if (status == ChessStatus.CHECK || status == ChessStatus.CHECKMATE) {
            RetroChessEngine.findKingSquare(activeState.board, activeState.turn)
        } else {
            -1
        }
    }

    // Trigger Retro-Bot AI reply when playing VS BOT and it is Black's turn
    LaunchedEffect(gameMode, localState) {
        if (gameMode == 0 && localState.turn == ChessColor.BLACK) {
            val st = RetroChessEngine.gameStatus(localState)
            if (st == ChessStatus.IN_PROGRESS || st == ChessStatus.CHECK) {
                botThinking = true
                delay(220L)
                val best = withContext(Dispatchers.Default) {
                    RetroChessEngine.chooseBestMove(localState, depth = 2)
                }
                botThinking = false
                if (best != null && gameMode == 0 && localState.turn == ChessColor.BLACK) {
                    val next = RetroChessEngine.applyLegalMove(localState, best.from, best.to)
                    if (next != null) {
                        localState = next
                        selectedSq = -1
                    }
                }
            }
        }
    }

    val statusBanner = when (status) {
        ChessStatus.CHECKMATE -> {
            val winner = if (activeState.turn == ChessColor.WHITE) "BLACK" else "WHITE"
            "CHECKMATE — $winner WINS!"
        }
        ChessStatus.STALEMATE -> "STALEMATE — DRAW"
        ChessStatus.DRAW_MATERIAL -> "DRAW — INSUFFICIENT MATERIAL"
        ChessStatus.CHECK -> "${if (activeState.turn == ChessColor.WHITE) "WHITE" else "BLACK"} IN CHECK!"
        ChessStatus.IN_PROGRESS -> when {
            botThinking -> "RETRO-BOT THINKING..."
            gameMode == 2 && !roomSnapshot.hasActiveRoomGame -> "TAP 'NEW' TO START IN $activeRoomLabel"
            else -> "${if (activeState.turn == ChessColor.WHITE) "WHITE" else "BLACK"} TO MOVE"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(RetroAmpColors.LcdBlack)
            .retroAmpBevel(recessed = true)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Mode Selector Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            RetroAmpButton(
                label = "VS BOT",
                active = gameMode == 0,
                onClick = { gameMode = 0; selectedSq = -1 },
                modifier = Modifier.weight(1f),
                fontSize = 8.5.sp
            )
            RetroAmpButton(
                label = "2P LOCAL",
                active = gameMode == 1,
                onClick = { gameMode = 1; selectedSq = -1 },
                modifier = Modifier.weight(1f),
                fontSize = 8.5.sp
            )
            RetroAmpButton(
                label = "ROOM LIVE",
                active = gameMode == 2,
                onClick = { gameMode = 2; selectedSq = -1 },
                modifier = Modifier.weight(1f),
                fontSize = 8.5.sp
            )
        }

        // Status & Controls Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "♟ $statusBanner",
                color = when (status) {
                    ChessStatus.CHECK, ChessStatus.CHECKMATE -> Color(0xFFFF6B6B)
                    else -> RetroAmpColors.NeonGreen
                },
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (gameMode != 2) {
                    RetroAmpButton(
                        label = "UNDO",
                        onClick = {
                            if (localHistory.isNotEmpty() && !botThinking) {
                                localState = localHistory.removeAt(localHistory.lastIndex)
                                selectedSq = -1
                            }
                        },
                        fontSize = 8.sp
                    )
                }
                RetroAmpButton(
                    label = "FLIP",
                    active = boardFlipped,
                    onClick = { boardFlipped = !boardFlipped },
                    fontSize = 8.sp
                )
                RetroAmpButton(
                    label = "NEW",
                    onClick = {
                        selectedSq = -1
                        if (gameMode == 2) {
                            if (isOnline) {
                                onSendChatMessage(RetroChessEngine.formatNewGameMessage())
                            }
                        } else {
                            localHistory.clear()
                            localState = RetroChessEngine.initialState()
                        }
                    },
                    fontSize = 8.sp
                )
            }
        }

        // Room Live players header when in ROOM LIVE mode
        if (gameMode == 2) {
            val wName = roomSnapshot.whiteHandle ?: "OPEN"
            val bName = roomSnapshot.blackHandle ?: "OPEN"
            Text(
                text = "W: $wName  vs  B: $bName  (${if (isOnline) activeRoomLabel else "OFFLINE"})",
                color = RetroAmpColors.TitleBarGold,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Captured pieces strip (Black captured by White / White captured by Black)
        val whiteCaps = activeState.capturedByWhite.joinToString("") { it.glyph }
        val blackCaps = activeState.capturedByBlack.joinToString("") { it.glyph }
        if (whiteCaps.isNotEmpty() || blackCaps.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "W+: $whiteCaps",
                    color = RetroAmpColors.PlaylistActiveText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "B+: $blackCaps",
                    color = RetroAmpColors.DimGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 8x8 Retro Chess Board
        val lightSquare = Color(0xFF31443A)
        val darkSquare = Color(0xFF16221C)
        val selectedBg = Color(0xFF5A7A2E)
        val lastMoveBg = Color(0xFF3E5224)
        val checkBg = Color(0xFF8B2020)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .border(1.dp, RetroAmpColors.BevelLight)
        ) {
            for (visRow in 0..7) {
                val r = if (boardFlipped) 7 - visRow else visRow
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    for (visCol in 0..7) {
                        val c = if (boardFlipped) 7 - visCol else visCol
                        val sq = r * 8 + c
                        val piece = activeState.board[sq]
                        val isLight = (r + c) % 2 == 0
                        val isSelected = sq == selectedSq
                        val isTarget = sq in legalTargets
                        val isLast = activeState.lastMove?.let { it.from == sq || it.to == sq } == true
                        val isCheckKing = sq == kingInCheckSq

                        val sqBg = when {
                            isCheckKing -> checkBg
                            isSelected -> selectedBg
                            isLast -> lastMoveBg
                            isLight -> lightSquare
                            else -> darkSquare
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(sqBg)
                                .clickable {
                                    if (botThinking) return@clickable
                                    if (status == ChessStatus.CHECKMATE || status == ChessStatus.STALEMATE || status == ChessStatus.DRAW_MATERIAL) {
                                        return@clickable
                                    }
                                    if (gameMode == 0 && activeState.turn == ChessColor.BLACK) return@clickable
                                    if (gameMode == 2 && !isOnline) return@clickable

                                    if (selectedSq in 0..63 && sq in legalTargets) {
                                        val legalMv = RetroChessEngine.legalMovesForSquare(activeState, selectedSq)
                                            .firstOrNull { it.to == sq }
                                        if (legalMv != null) {
                                            if (gameMode == 2) {
                                                onSendChatMessage(RetroChessEngine.formatMoveMessage(legalMv))
                                                selectedSq = -1
                                            } else {
                                                val next = RetroChessEngine.applyLegalMove(activeState, legalMv.from, legalMv.to)
                                                if (next != null) {
                                                    if (localHistory.size >= 40) localHistory.removeAt(0)
                                                    localHistory.add(localState)
                                                    localState = next
                                                    selectedSq = -1
                                                }
                                            }
                                        }
                                    } else if (piece != null && piece.color == activeState.turn) {
                                        // In ROOM LIVE mode, allow picking up pieces if it's your side or seat is open
                                        val allowedInRoom = gameMode != 2 || when (activeState.turn) {
                                            ChessColor.WHITE -> roomSnapshot.whitePlayerId == null || roomSnapshot.whitePlayerId == myClientId
                                            ChessColor.BLACK -> roomSnapshot.blackPlayerId == null || roomSnapshot.blackPlayerId == myClientId
                                        }
                                        if (allowedInRoom) {
                                            selectedSq = if (selectedSq == sq) -1 else sq
                                        }
                                    } else {
                                        selectedSq = -1
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (piece != null) {
                                Text(
                                    text = piece.glyph,
                                    color = if (piece.color == ChessColor.WHITE) Color(0xFFF4F8E8) else Color(0xFF7CF7B0),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (isTarget) {
                                if (piece != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(2.dp)
                                            .border(2.dp, RetroAmpColors.TitleBarGold, CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(RetroAmpColors.NeonGreen.copy(alpha = 0.78f))
                                    )
                                }
                            }
                            // Subtle corner rank/file labels
                            if (visCol == 0) {
                                Text(
                                    text = "${8 - r}",
                                    color = Color(0x88A0B8A8),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 7.sp,
                                    modifier = Modifier.align(Alignment.TopStart).padding(start = 2.dp, top = 1.dp)
                                )
                            }
                            if (visRow == 7) {
                                Text(
                                    text = "${'a' + c}",
                                    color = Color(0x88A0B8A8),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 7.sp,
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Last 6 moves ticker
        if (activeState.moveHistory.isNotEmpty()) {
            val recent = activeState.moveHistory.takeLast(6).joinToString("  ")
            Text(
                text = "MOVES: $recent",
                color = RetroAmpColors.DimGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Spacer(Modifier.height(2.dp))
        }
    }
}
