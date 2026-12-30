package com.retroamp.player.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val PixelArcadeFont: FontFamily = FontFamily(
    Font(R.font.pixel_arcade_bold, FontWeight.Normal),
    Font(R.font.pixel_arcade_bold, FontWeight.Bold),
    Font(R.font.pixel_arcade_bold, FontWeight.ExtraBold),
    Font(R.font.pixel_arcade_bold, FontWeight.Black)
)

internal data class PixelPlatformerAssetPack(
    val stageBackdrop: ImageBitmap? = null,
    val stageFrame: ImageBitmap? = null,
    val concertStageBg: ImageBitmap? = null,
    val dancerFrames: List<ImageBitmap> = emptyList(),
    val flowerClosed: ImageBitmap? = null,
    val flowerOpen: ImageBitmap? = null,
    val propPipe: ImageBitmap? = null,
    val propCoinBlock: ImageBitmap? = null,
    val propCoin: ImageBitmap? = null,
    val propCloud: ImageBitmap? = null,
    val iconGear: ImageBitmap? = null,
    val btnShuffle: ImageBitmap? = null,
    val btnPrev: ImageBitmap? = null,
    val btnPlay: ImageBitmap? = null,
    val btnNext: ImageBitmap? = null,
    val btnRepeat: ImageBitmap? = null,
    val dockLibrary: ImageBitmap? = null,
    val dockPlaylist: ImageBitmap? = null,
    val dockFxEq: ImageBitmap? = null,
    val dockSettings: ImageBitmap? = null
)

private object PixelPlatformerAssetCache {
    @Volatile
    var cached: PixelPlatformerAssetPack? = null

    private fun decodeAsset(context: Context, fileName: String): ImageBitmap? = runCatching {
        context.assets.open("skins/pixel_platformer_16bit/$fileName").use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    }.getOrNull()

    fun load(context: Context): PixelPlatformerAssetPack {
        cached?.let { return it }
        val appCtx = context.applicationContext
        val dancers = (0..3).mapNotNull { decodeAsset(appCtx, "dancer_$it.webp") }
        val pack = PixelPlatformerAssetPack(
            stageBackdrop = decodeAsset(appCtx, "stage_backdrop.webp"),
            stageFrame = decodeAsset(appCtx, "stage_frame.webp"),
            concertStageBg = decodeAsset(appCtx, "concert_stage_bg.webp"),
            dancerFrames = dancers,
            flowerClosed = decodeAsset(appCtx, "flower_closed.webp"),
            flowerOpen = decodeAsset(appCtx, "flower_open.webp"),
            propPipe = decodeAsset(appCtx, "prop_pipe.webp"),
            propCoinBlock = decodeAsset(appCtx, "prop_coin_block.webp"),
            propCoin = decodeAsset(appCtx, "prop_coin.webp"),
            propCloud = decodeAsset(appCtx, "prop_cloud.webp"),
            iconGear = decodeAsset(appCtx, "icon_gear.webp"),
            btnShuffle = decodeAsset(appCtx, "btn_shuffle.webp"),
            btnPrev = decodeAsset(appCtx, "btn_prev.webp"),
            btnPlay = decodeAsset(appCtx, "btn_play.webp"),
            btnNext = decodeAsset(appCtx, "btn_next.webp"),
            btnRepeat = decodeAsset(appCtx, "btn_repeat.webp"),
            dockLibrary = decodeAsset(appCtx, "dock_library.webp"),
            dockPlaylist = decodeAsset(appCtx, "dock_playlist.webp"),
            dockFxEq = decodeAsset(appCtx, "dock_fxeq.webp"),
            dockSettings = decodeAsset(appCtx, "dock_settings.webp")
        )
        cached = pack
        return pack
    }
}

@Composable
internal fun rememberPixelPlatformerAssets(): PixelPlatformerAssetPack {
    val context = LocalContext.current
    var pack by remember { mutableStateOf(PixelPlatformerAssetCache.cached ?: PixelPlatformerAssetPack()) }
    LaunchedEffect(Unit) {
        if (PixelPlatformerAssetCache.cached == null) {
            pack = withContext(Dispatchers.IO) { PixelPlatformerAssetCache.load(context) }
        }
    }
    return pack
}
