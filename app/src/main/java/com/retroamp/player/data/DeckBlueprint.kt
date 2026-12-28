package com.retroamp.player.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Declarative BLUEPRINT_V1 Deck Schema.
 * Defines a responsive, resolution-independent player deck built from real Jetpack Compose
 * hardware primitives and vector accents (zero raster cutting, zero static ghosts, zero stretch).
 */
data class BlueprintSectionSpec(
    val type: String, // HEADER_CREST, SCREEN, DUAL_VU, SEEK_BAR, TRANSPORT, VOLUME_BAR, EQ_BANK, QUEUE
    val title: String = "",
    val weight: Float = 0f,
    val buttons: List<String> = emptyList(), // SHUFFLE, PREV, PLAY, STOP, NEXT, REPEAT, FAV
    val bandCount: Int = 5,
    val showInlineSeek: Boolean = true,
    val showFavButton: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("type", type)
        if (title.isNotBlank()) put("title", title)
        if (weight > 0f) put("weight", weight.toDouble())
        if (buttons.isNotEmpty()) put("buttons", JSONArray(buttons))
        put("bandCount", bandCount)
        put("showInlineSeek", showInlineSeek)
        put("showFavButton", showFavButton)
    }

    companion object {
        fun fromJson(obj: JSONObject): BlueprintSectionSpec {
            val btns = mutableListOf<String>()
            val arr = obj.optJSONArray("buttons")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val b = arr.optString(i).trim().uppercase()
                    if (b.isNotBlank()) btns.add(b)
                }
            }
            return BlueprintSectionSpec(
                type = obj.optString("type", "SCREEN").trim().uppercase(),
                title = obj.optString("title", "").trim(),
                weight = obj.optDouble("weight", 0.0).toFloat().coerceIn(0f, 5f),
                buttons = btns,
                bandCount = obj.optInt("bandCount", 5).coerceIn(3, 10),
                showInlineSeek = obj.optBoolean("showInlineSeek", true),
                showFavButton = obj.optBoolean("showFavButton", true)
            )
        }
    }
}

data class DeckBlueprintSpec(
    val surfaceFinish: String = "MATTE",          // MATTE, BRUSHED_METAL, GLOSSY_ACRYLIC, CRT_PLASTIC
    val cornerRadiusDp: Float = 18f,
    val bevelDepth: Float = 0.7f,
    val topAccent: String = "NONE",               // KITTY_EARS_BOW, RACK_EARS, VINTAGE_VENT, NONE
    val ledStripCount: Int = 0,
    val ledStyle: String = "DOTS",                // HEARTS, DOTS, BARS
    val screenStyle: String = "CRT_GLASS",        // CRT_GLASS, OLED_FLAT, STUDIO_GLASS
    val visStyle: String = "WAVEFORM",            // WAVEFORM, BARS, DUAL_WAVE
    val buttonMaterial: String = "TACTILE_KEY",   // KAWAII_GLOSS, BRUSHED_ALUM, NEON_GLASS, TACTILE_KEY
    val playBadge: String = "NONE",               // BOW, HALO, NONE
    val seekThumb: String = "PILL",               // HEART, DIAMOND, PILL, PAW
    val volThumb: String = "KNOB",                // BOW, KNOB, PILL, DIAMOND
    val eqThumb: String = "FADER_CAP",            // PAW, FADER_CAP, GLOW_BAR, ROUND_KNOB
    val textureOverlay: String = "NONE",          // NONE, BRUSHED_METAL, CARBON_WEAVE, WOOD_GRAIN, ACRYLIC_GLOSS, CRT_SCANLINES
    val glowIntensity: Float = 0.65f,             // 0.0..1.0 accent glow multiplier
    val accentAssetKey: String = "",              // Optional transparent WebP mascot/crest key from pack assets
    val sections: List<BlueprintSectionSpec> = defaultSections()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("surfaceFinish", surfaceFinish)
        put("cornerRadiusDp", cornerRadiusDp.toDouble())
        put("bevelDepth", bevelDepth.toDouble())
        put("topAccent", topAccent)
        put("ledStripCount", ledStripCount)
        put("ledStyle", ledStyle)
        put("screenStyle", screenStyle)
        put("visStyle", visStyle)
        put("buttonMaterial", buttonMaterial)
        put("playBadge", playBadge)
        put("seekThumb", seekThumb)
        put("volThumb", volThumb)
        put("eqThumb", eqThumb)
        put("textureOverlay", textureOverlay)
        put("glowIntensity", glowIntensity.toDouble())
        if (accentAssetKey.isNotBlank()) put("accentAssetKey", accentAssetKey)
        val arr = JSONArray()
        sections.forEach { arr.put(it.toJson()) }
        put("sections", arr)
    }

    companion object {
        fun defaultSections(): List<BlueprintSectionSpec> = listOf(
            BlueprintSectionSpec(type = "HEADER_CREST", title = "ULTRA-AMP"),
            BlueprintSectionSpec(type = "SCREEN", weight = 1.35f, showInlineSeek = true, showFavButton = true),
            BlueprintSectionSpec(type = "TRANSPORT", buttons = listOf("SHUFFLE", "PREV", "PLAY", "NEXT", "REPEAT")),
            BlueprintSectionSpec(type = "VOLUME_BAR"),
            BlueprintSectionSpec(type = "EQ_BANK", title = "5-BAND EQUALIZER", bandCount = 5),
            BlueprintSectionSpec(type = "QUEUE", title = "PLAYLIST QUEUE", weight = 0.95f)
        )

        fun fromJson(obj: JSONObject?): DeckBlueprintSpec? {
            if (obj == null) return null
            val secList = mutableListOf<BlueprintSectionSpec>()
            val arr = obj.optJSONArray("sections")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { secList.add(BlueprintSectionSpec.fromJson(it)) }
                }
            }
            return DeckBlueprintSpec(
                surfaceFinish = obj.optString("surfaceFinish", "MATTE").trim().uppercase(),
                cornerRadiusDp = obj.optDouble("cornerRadiusDp", 18.0).toFloat().coerceIn(4f, 32f),
                bevelDepth = obj.optDouble("bevelDepth", 0.7).toFloat().coerceIn(0f, 1f),
                topAccent = obj.optString("topAccent", "NONE").trim().uppercase(),
                ledStripCount = obj.optInt("ledStripCount", 0).coerceIn(0, 12),
                ledStyle = obj.optString("ledStyle", "DOTS").trim().uppercase(),
                screenStyle = obj.optString("screenStyle", "CRT_GLASS").trim().uppercase(),
                visStyle = obj.optString("visStyle", "WAVEFORM").trim().uppercase(),
                buttonMaterial = obj.optString("buttonMaterial", "TACTILE_KEY").trim().uppercase(),
                playBadge = obj.optString("playBadge", "NONE").trim().uppercase(),
                seekThumb = obj.optString("seekThumb", "PILL").trim().uppercase(),
                volThumb = obj.optString("volThumb", "KNOB").trim().uppercase(),
                eqThumb = obj.optString("eqThumb", "FADER_CAP").trim().uppercase(),
                textureOverlay = obj.optString("textureOverlay", "NONE").trim().uppercase().ifBlank { "NONE" },
                glowIntensity = obj.optDouble("glowIntensity", 0.65).toFloat().coerceIn(0f, 1f),
                accentAssetKey = obj.optString("accentAssetKey", "").trim().lowercase(),
                sections = if (secList.isNotEmpty()) secList else defaultSections()
            )
        }
    }
}
