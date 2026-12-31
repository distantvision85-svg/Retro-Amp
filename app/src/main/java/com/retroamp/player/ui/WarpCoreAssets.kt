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

internal val WarpCoreFont: FontFamily = FontFamily(
    Font(R.font.warp_core_bold, FontWeight.Normal),
    Font(R.font.warp_core_bold, FontWeight.Medium),
    Font(R.font.warp_core_bold, FontWeight.SemiBold),
    Font(R.font.warp_core_bold, FontWeight.Bold),
    Font(R.font.warp_core_bold, FontWeight.ExtraBold),
    Font(R.font.warp_core_bold, FontWeight.Black)
)

internal data class WarpCoreAssetPack(
    val hullBackdrop: ImageBitmap? = null,
    val reactorChamberBg: ImageBitmap? = null,
    val reactorCoreColumn: ImageBitmap? = null,
    val panelConsolePlate: ImageBitmap? = null,
    val btnKeyCyan: ImageBitmap? = null,
    val btnKeyGold: ImageBitmap? = null
)

private object WarpCoreAssetCache {
    @Volatile
    var cached: WarpCoreAssetPack? = null

    private fun decodeAsset(context: Context, fileName: String): ImageBitmap? = runCatching {
        context.assets.open("skins/warp_core_engineering/$fileName").use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    }.getOrNull()

    fun load(context: Context): WarpCoreAssetPack {
        cached?.let { return it }
        val appCtx = context.applicationContext
        val pack = WarpCoreAssetPack(
            hullBackdrop = decodeAsset(appCtx, "hull_backdrop.webp"),
            reactorChamberBg = decodeAsset(appCtx, "reactor_chamber_bg.webp"),
            reactorCoreColumn = decodeAsset(appCtx, "reactor_core_column.webp"),
            panelConsolePlate = decodeAsset(appCtx, "panel_console_plate.webp"),
            btnKeyCyan = decodeAsset(appCtx, "btn_key_cyan.webp"),
            btnKeyGold = decodeAsset(appCtx, "btn_key_gold.webp")
        )
        cached = pack
        return pack
    }
}

@Composable
internal fun rememberWarpCoreAssets(): WarpCoreAssetPack {
    val context = LocalContext.current
    var pack by remember { mutableStateOf(WarpCoreAssetCache.cached ?: WarpCoreAssetPack()) }
    LaunchedEffect(Unit) {
        if (WarpCoreAssetCache.cached == null) {
            pack = withContext(Dispatchers.IO) { WarpCoreAssetCache.load(context) }
        }
    }
    return pack
}
