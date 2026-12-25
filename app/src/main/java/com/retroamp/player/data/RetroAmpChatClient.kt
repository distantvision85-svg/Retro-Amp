package com.retroamp.player.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ChatRoom(
    val code: String,
    val name: String,
    val topic: String,
    val onlineCount: Int,
    val isPrivate: Boolean = false
)

data class ChatUser(
    val clientId: String,
    val handle: String,
    val room: String,
    val nowPlaying: String
)

data class ChatMessage(
    val id: Long,
    val room: String,
    val senderId: String,
    val senderHandle: String,
    val text: String,
    val trackTitle: String,
    val trackUrl: String,
    val createdAtMs: Long
)

data class ChatDmThread(
    val room: String,
    val peerId: String,
    val peerHandle: String,
    val peerOnline: Boolean,
    val lastText: String,
    val lastSenderHandle: String,
    val lastId: Long,
    val updatedAtMs: Long
)

data class ChatMessagesBatch(
    val room: String,
    val messages: List<ChatMessage>,
    val latestId: Long,
    val onlineInRoom: List<ChatUser>,
    val onlineUsers: List<ChatUser>
)

data class ChatRoomsBatch(
    val rooms: List<ChatRoom>,
    val onlineUsers: List<ChatUser>
)

object RetroAmpChatClient {

    private const val USER_AGENT = "Retro-Amp/1.8.0 (Android)"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 12_000

    fun dmRoomId(myId: String, peerId: String): String {
        return if (myId < peerId) "dm:$myId:$peerId" else "dm:$peerId:$myId"
    }

    private fun cleanBase(baseUrl: String): String =
        baseUrl.trim().trimEnd('/').ifBlank { RetroAmpPrefs.DEFAULT_CHAT_SERVER_URL }

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    private fun requestJson(method: String, fullUrl: String, body: JSONObject? = null): JSONObject {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }
            if (body != null) {
                conn.outputStream.use { os ->
                    os.write(body.toString().toByteArray(Charsets.UTF_8))
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            val json = if (text.isNotBlank()) JSONObject(text) else JSONObject()
            if (code !in 200..299) {
                val err = json.optString("error", "HTTP $code")
                throw IllegalStateException(err)
            }
            if (json.has("ok") && !json.optBoolean("ok", true)) {
                throw IllegalStateException(json.optString("error", "Chat request failed"))
            }
            return json
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseUsers(arr: JSONArray?): List<ChatUser> {
        if (arr == null) return emptyList()
        val out = ArrayList<ChatUser>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                ChatUser(
                    clientId = o.optString("client_id", ""),
                    handle = o.optString("handle", "Listener"),
                    room = o.optString("room", "#lounge"),
                    nowPlaying = o.optString("now_playing", "")
                )
            )
        }
        return out
    }

    private fun parseRooms(arr: JSONArray?): List<ChatRoom> {
        if (arr == null) return emptyList()
        val out = ArrayList<ChatRoom>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                ChatRoom(
                    code = o.optString("code", "#lounge"),
                    name = o.optString("name", "Lounge"),
                    topic = o.optString("topic", ""),
                    onlineCount = o.optInt("online_count", 0),
                    isPrivate = o.optBoolean("is_private", false)
                )
            )
        }
        return out
    }

    private fun parseMessage(o: JSONObject): ChatMessage = ChatMessage(
        id = o.optLong("id", 0L),
        room = o.optString("room", "#lounge"),
        senderId = o.optString("sender_id", ""),
        senderHandle = o.optString("sender_handle", "Listener"),
        text = o.optString("text", ""),
        trackTitle = o.optString("track_title", ""),
        trackUrl = o.optString("track_url", ""),
        createdAtMs = o.optLong("created_at", 0L)
    )

    fun sendPresence(
        baseUrl: String,
        clientId: String,
        handle: String,
        room: String,
        nowPlaying: String
    ): ChatRoomsBatch {
        val url = "${cleanBase(baseUrl)}/api/retro-amp/chat/presence"
        val payload = JSONObject()
            .put("client_id", clientId)
            .put("handle", handle)
            .put("room", room)
            .put("now_playing", nowPlaying)
        val res = requestJson("POST", url, payload)
        return ChatRoomsBatch(
            rooms = parseRooms(res.optJSONArray("rooms")),
            onlineUsers = parseUsers(res.optJSONArray("online_users"))
        )
    }

    fun fetchRooms(baseUrl: String): ChatRoomsBatch {
        val url = "${cleanBase(baseUrl)}/api/retro-amp/chat/rooms"
        val res = requestJson("GET", url)
        return ChatRoomsBatch(
            rooms = parseRooms(res.optJSONArray("rooms")),
            onlineUsers = parseUsers(res.optJSONArray("online_users"))
        )
    }

    fun createPrivateRoom(baseUrl: String, clientId: String, handle: String): String {
        val url = "${cleanBase(baseUrl)}/api/retro-amp/chat/rooms/create"
        val payload = JSONObject()
            .put("client_id", clientId)
            .put("handle", handle)
        val res = requestJson("POST", url, payload)
        return res.optString("room", "#lounge")
    }

    fun fetchMessages(
        baseUrl: String,
        room: String,
        sinceId: Long,
        clientId: String,
        handle: String,
        nowPlaying: String
    ): ChatMessagesBatch {
        val q = buildString {
            append("room=").append(enc(room))
            append("&since_id=").append(sinceId)
            append("&limit=60")
            append("&client_id=").append(enc(clientId))
            if (handle.isNotBlank()) append("&handle=").append(enc(handle))
            if (nowPlaying.isNotBlank()) append("&now_playing=").append(enc(nowPlaying))
        }
        val url = "${cleanBase(baseUrl)}/api/retro-amp/chat/messages?$q"
        val res = requestJson("GET", url)
        val msgArr = res.optJSONArray("messages")
        val msgs = ArrayList<ChatMessage>(msgArr?.length() ?: 0)
        if (msgArr != null) {
            for (i in 0 until msgArr.length()) {
                val obj = msgArr.optJSONObject(i) ?: continue
                msgs.add(parseMessage(obj))
            }
        }
        return ChatMessagesBatch(
            room = res.optString("room", room),
            messages = msgs,
            latestId = res.optLong("latest_id", sinceId),
            onlineInRoom = parseUsers(res.optJSONArray("online_in_room")),
            onlineUsers = parseUsers(res.optJSONArray("online_users"))
        )
    }

    fun sendMessage(
        baseUrl: String,
        clientId: String,
        handle: String,
        room: String,
        text: String,
        trackTitle: String = "",
        trackUrl: String = "",
        nowPlaying: String = ""
    ): ChatMessage {
        val url = "${cleanBase(baseUrl)}/api/retro-amp/chat/messages"
        val payload = JSONObject()
            .put("client_id", clientId)
            .put("handle", handle)
            .put("room", room)
            .put("text", text)
            .put("track_title", trackTitle)
            .put("track_url", trackUrl)
            .put("now_playing", nowPlaying)
        val res = requestJson("POST", url, payload)
        val msgObj = res.optJSONObject("message") ?: throw IllegalStateException("Missing message in response")
        return parseMessage(msgObj)
    }

    fun fetchDms(baseUrl: String, clientId: String): List<ChatDmThread> {
        val url = "${cleanBase(baseUrl)}/api/retro-amp/chat/dms?client_id=${enc(clientId)}"
        val res = requestJson("GET", url)
        val arr = res.optJSONArray("threads") ?: return emptyList()
        val out = ArrayList<ChatDmThread>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                ChatDmThread(
                    room = o.optString("room", ""),
                    peerId = o.optString("peer_id", ""),
                    peerHandle = o.optString("peer_handle", "Listener"),
                    peerOnline = o.optBoolean("peer_online", false),
                    lastText = o.optString("last_text", ""),
                    lastSenderHandle = o.optString("last_sender_handle", ""),
                    lastId = o.optLong("last_id", 0L),
                    updatedAtMs = o.optLong("updated_at", 0L)
                )
            )
        }
        return out
    }
}
