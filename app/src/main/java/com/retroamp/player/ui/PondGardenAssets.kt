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
    val frogClassic: ImageBitmap? = null,
    val frogRainy: ImageBitmap? = null,
    val frogDj: ImageBitmap? = null,
    val frogKimono: ImageBitmap? = null,
    val miniFrog: ImageBitmap? = null,
    val miniFrogDaisy: ImageBitmap? = null,
    val frogSwinging: ImageBitmap? = null,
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
}

private object PondGardenAssetCache {
    @Volatile
    var cached: PondGardenAssetPack? = null

    private fun decodeAsset(context: Context, fileName: String): ImageBitmap? = runCatching {
        context.assets.open("skins/pond_garden/$fileName").use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    }.getOrNull()

    fun load(context: Context): PondGardenAssetPack {
        cached?.let { return it }
        val appCtx = context.applicationContext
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
            frogClassic = decodeAsset(appCtx, "frog_classic.webp"),
            frogRainy = decodeAsset(appCtx, "frog_rainy.webp"),
            frogDj = decodeAsset(appCtx, "frog_dj.webp"),
            frogKimono = decodeAsset(appCtx, "frog_kimono.webp"),
            miniFrog = decodeAsset(appCtx, "mini_frog.webp"),
            miniFrogDaisy = decodeAsset(appCtx, "mini_frog_daisy.webp"),
            frogSwinging = decodeAsset(appCtx, "frog_swinging.webp"),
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
