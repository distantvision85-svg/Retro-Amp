package com.retroamp.player.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.retroamp.player.R
import com.retroamp.player.data.UltraAmpPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val PondGardenFont: FontFamily = FontFamily(
    Font(R.font.pond_garden_bold, FontWeight.Normal),
    Font(R.font.pond_garden_bold, FontWeight.Medium),
    Font(R.font.pond_garden_bold, FontWeight.SemiBold),
    Font(R.font.pond_garden_bold, FontWeight.Bold),
    Font(R.font.pond_garden_bold, FontWeight.ExtraBold),
    Font(R.font.pond_garden_bold, FontWeight.Black)
)

val POND_OUTFIT_NAMES: List<String> = listOf(
    "Classic Stripe",
    "Rainy Day",
    "DJ Pond",
    "Festival Kimono"
)

internal data class PondGardenAssetPack(
    val pondShellBg: ImageBitmap? = null,
    val pondPanelParchment: ImageBitmap? = null,
    val pondStageScene: ImageBitmap? = null,
    val pondUnderwaterBed: ImageBitmap? = null,
    val btnWoodRect: ImageBitmap? = null,
    val btnPlayRect: ImageBitmap? = null,
    val woodHeaderPlate: ImageBitmap? = null,
    val btnPlayLeaf: ImageBitmap? = null,
    val btnWoodRound: ImageBitmap? = null,
    val frameCornerVine: ImageBitmap? = null,
    val frogClassic: ImageBitmap? = null,
    val frogRainy: ImageBitmap? = null,
    val frogDj: ImageBitmap? = null,
    val frogKimono: ImageBitmap? = null,
    val miniFrog: ImageBitmap? = null,
    val miniFrogDaisy: ImageBitmap? = null,
    val frogSwinging: ImageBitmap? = null,
    val frogClassicFrames: List<ImageBitmap> = emptyList(),
    val frogRainyFrames: List<ImageBitmap> = emptyList(),
    val frogDjFrames: List<ImageBitmap> = emptyList(),
    val frogKimonoFrames: List<ImageBitmap> = emptyList(),
    val frogClassicDanceFrames: List<ImageBitmap> = emptyList(),
    val frogRainyDanceFrames: List<ImageBitmap> = emptyList(),
    val frogDjDanceFrames: List<ImageBitmap> = emptyList(),
    val frogKimonoDanceFrames: List<ImageBitmap> = emptyList(),
    val miniFrogFrames: List<ImageBitmap> = emptyList(),
    val miniFrogDaisyFrames: List<ImageBitmap> = emptyList(),
    val bandDaisyBanjoFrames: List<ImageBitmap> = emptyList(),
    val bandLotusFluteFrames: List<ImageBitmap> = emptyList(),
    val frogSwingingFrames: List<ImageBitmap> = emptyList(),
    val lilyPadFloat: ImageBitmap? = null,
    val pondWillowFrame: ImageBitmap? = null,
    val pondMossLog: ImageBitmap? = null
) {
    fun frogForOutfit(outfitIndex: Int): ImageBitmap? = when (outfitIndex.coerceIn(0, POND_OUTFIT_NAMES.lastIndex)) {
        1 -> frogRainy ?: frogClassic
        2 -> frogDj ?: frogClassic
        3 -> frogKimono ?: frogClassic
        else -> frogClassic
    }

    fun frogFramesForOutfit(outfitIndex: Int): List<ImageBitmap> = when (outfitIndex.coerceIn(0, POND_OUTFIT_NAMES.lastIndex)) {
        1 -> frogRainyFrames.ifEmpty { listOfNotNull(frogRainy ?: frogClassic) }
        2 -> frogDjFrames.ifEmpty { listOfNotNull(frogDj ?: frogClassic) }
        3 -> frogKimonoFrames.ifEmpty { listOfNotNull(frogKimono ?: frogClassic) }
        else -> frogClassicFrames.ifEmpty { listOfNotNull(frogClassic) }
    }

    fun frogDanceFramesForOutfit(outfitIndex: Int): List<ImageBitmap> = when (outfitIndex.coerceIn(0, POND_OUTFIT_NAMES.lastIndex)) {
        1 -> frogRainyDanceFrames.ifEmpty { frogFramesForOutfit(outfitIndex) }
        2 -> frogDjDanceFrames.ifEmpty { frogFramesForOutfit(outfitIndex) }
        3 -> frogKimonoDanceFrames.ifEmpty { frogFramesForOutfit(outfitIndex) }
        else -> frogClassicDanceFrames.ifEmpty { frogFramesForOutfit(outfitIndex) }
    }

    fun frameAt(frames: List<ImageBitmap>, index: Int, fallback: ImageBitmap? = null): ImageBitmap? {
        if (frames.isEmpty()) return fallback
        return frames[index.coerceIn(0, frames.lastIndex)]
    }
}

private object PondGardenAssetCache {
    @Volatile
    var cached: PondGardenAssetPack? = null

    private fun decodeAsset(context: Context, fileName: String): ImageBitmap? = runCatching {
        context.assets.open("skins/pond_garden/$fileName").use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    }.getOrNull()

    private fun decodeSequence(context: Context, baseName: String): List<ImageBitmap> {
        val f0 = decodeAsset(context, "$baseName.webp") ?: return emptyList()
        val f1 = decodeAsset(context, "${baseName}_jump_1.webp") ?: f0
        val f2 = decodeAsset(context, "${baseName}_jump_2.webp") ?: f1
        val f3 = decodeAsset(context, "${baseName}_jump_3.webp") ?: f0
        return listOf(f0, f1, f2, f3)
    }

    private fun decodeIndexedSequence(context: Context, baseName: String): List<ImageBitmap> {
        val f0 = decodeAsset(context, "${baseName}_0.webp") ?: return emptyList()
        val f1 = decodeAsset(context, "${baseName}_1.webp") ?: f0
        val f2 = decodeAsset(context, "${baseName}_2.webp") ?: f1
        val f3 = decodeAsset(context, "${baseName}_3.webp") ?: f0
        return listOf(f0, f1, f2, f3)
    }

    fun load(context: Context): PondGardenAssetPack {
        cached?.let { return it }
        val appCtx = context.applicationContext
        val classicSeq = decodeSequence(appCtx, "frog_classic")
        val rainySeq = decodeSequence(appCtx, "frog_rainy")
        val djSeq = decodeSequence(appCtx, "frog_dj")
        val kimonoSeq = decodeSequence(appCtx, "frog_kimono")
        val classicDance = decodeIndexedSequence(appCtx, "frog_classic_dance")
        val rainyDance = decodeIndexedSequence(appCtx, "frog_rainy_dance")
        val djDance = decodeIndexedSequence(appCtx, "frog_dj_dance")
        val kimonoDance = decodeIndexedSequence(appCtx, "frog_kimono_dance")
        val miniSeq = decodeSequence(appCtx, "mini_frog")
        val miniDaisySeq = decodeSequence(appCtx, "mini_frog_daisy")
        val banjoSeq = decodeIndexedSequence(appCtx, "band_daisy_banjo")
        val fluteSeq = decodeIndexedSequence(appCtx, "band_lotus_flute")
        val swingSeq = decodeSequence(appCtx, "frog_swinging")
        val pack = PondGardenAssetPack(
            pondShellBg = decodeAsset(appCtx, "pond_shell_bg.webp"),
            pondPanelParchment = decodeAsset(appCtx, "pond_panel_parchment.webp"),
            pondStageScene = decodeAsset(appCtx, "pond_stage_scene.webp"),
            pondUnderwaterBed = decodeAsset(appCtx, "pond_underwater_bed.webp"),
            btnWoodRect = decodeAsset(appCtx, "btn_wood_rect.webp"),
            btnPlayRect = decodeAsset(appCtx, "btn_play_rect.webp"),
            woodHeaderPlate = decodeAsset(appCtx, "wood_header_plate.webp"),
            btnPlayLeaf = decodeAsset(appCtx, "btn_play_leaf.webp"),
            btnWoodRound = decodeAsset(appCtx, "btn_wood_round.webp"),
            frameCornerVine = decodeAsset(appCtx, "frame_corner_vine.webp"),
            frogClassic = classicSeq.firstOrNull(),
            frogRainy = rainySeq.firstOrNull(),
            frogDj = djSeq.firstOrNull(),
            frogKimono = kimonoSeq.firstOrNull(),
            miniFrog = miniSeq.firstOrNull(),
            miniFrogDaisy = miniDaisySeq.firstOrNull(),
            frogSwinging = swingSeq.firstOrNull(),
            frogClassicFrames = classicSeq,
            frogRainyFrames = rainySeq,
            frogDjFrames = djSeq,
            frogKimonoFrames = kimonoSeq,
            frogClassicDanceFrames = classicDance,
            frogRainyDanceFrames = rainyDance,
            frogDjDanceFrames = djDance,
            frogKimonoDanceFrames = kimonoDance,
            miniFrogFrames = miniSeq,
            miniFrogDaisyFrames = miniDaisySeq,
            bandDaisyBanjoFrames = banjoSeq,
            bandLotusFluteFrames = fluteSeq,
            frogSwingingFrames = swingSeq,
            lilyPadFloat = decodeAsset(appCtx, "lily_pad_float.webp"),
            pondWillowFrame = decodeAsset(appCtx, "pond_willow_frame.webp"),
            pondMossLog = decodeAsset(appCtx, "pond_moss_log.webp")
        )
        cached = pack
        return pack
    }
}

@Composable
internal fun rememberPondGardenAssets(): PondGardenAssetPack {
    val context = LocalContext.current
    var pack by remember { mutableStateOf(PondGardenAssetCache.cached ?: PondGardenAssetPack()) }
    LaunchedEffect(Unit) {
        if (PondGardenAssetCache.cached == null) {
            pack = withContext(Dispatchers.IO) { PondGardenAssetCache.load(context) }
        }
    }
    return pack
}

internal object PondDeckPrefsState {
    var outfitIndex by mutableIntStateOf(0)
    @Volatile
    private var synced = false

    fun sync(context: Context) {
        if (!synced) {
            synced = true
            outfitIndex = UltraAmpPrefs.getPondOutfitIndex(context.applicationContext)
        }
    }

    fun selectOutfit(context: Context, index: Int) {
        val safe = index.coerceIn(0, POND_OUTFIT_NAMES.lastIndex)
        outfitIndex = safe
        synced = true
        UltraAmpPrefs.setPondOutfitIndex(context.applicationContext, safe)
    }
}
