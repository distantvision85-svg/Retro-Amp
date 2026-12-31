package com.retroamp.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.retroamp.player.data.CatalogCollection
import com.retroamp.player.data.CatalogItem
import com.retroamp.player.data.OnlineCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun OnlineBrowserDialog(
    previewingItemId: String?,
    previewingTitle: String?,
    downloadingItemIds: Set<String>,
    savedItemIds: Set<String>,
    onPreviewItem: (CatalogItem) -> Unit,
    onStopPreview: () -> Unit,
    onDownloadItem: (CatalogItem) -> Unit,
    onSaveRadioItem: (CatalogItem) -> Unit,
    onDownloadManualUrl: (String, String) -> Unit,
    onAddManualRadio: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableIntStateOf(0) } // 0=RADIO, 1=ARCHIVE, 2=PODCASTS, 3=URL

    // Radio state
    var radioQuery by remember { mutableStateOf("") }
    var radioChip by remember { mutableStateOf("FEATURED") }
    var radioResults by remember { mutableStateOf(OnlineCatalog.featuredRadioStations) }
    var radioLoading by remember { mutableStateOf(false) }

    // Archive state
    var archiveQuery by remember { mutableStateOf("") }
    var archivePreset by remember { mutableStateOf("collection:etree") }
    var archiveChip by remember { mutableStateOf("LIVE MUSIC") }
    var archiveCollections by remember { mutableStateOf<List<CatalogCollection>>(emptyList()) }
    var selectedArchive by remember { mutableStateOf<CatalogCollection?>(null) }
    var archiveTracks by remember { mutableStateOf<List<CatalogItem>>(emptyList()) }
    var archiveLoading by remember { mutableStateOf(false) }

    // Podcast state
    var podcastQuery by remember { mutableStateOf("") }
    var podcastChip by remember { mutableStateOf("NEWS") }
    var podcastShows by remember { mutableStateOf<List<CatalogCollection>>(emptyList()) }
    var selectedPodcast by remember { mutableStateOf<CatalogCollection?>(null) }
    var podcastEpisodes by remember { mutableStateOf<List<CatalogItem>>(emptyList()) }
    var podcastLoading by remember { mutableStateOf(false) }

    // Manual URL state
    var manualUrl by remember { mutableStateOf("") }
    var manualTitle by remember { mutableStateOf("") }

    var radioJob by remember { mutableStateOf<Job?>(null) }
    var archiveJob by remember { mutableStateOf<Job?>(null) }
    var podcastJob by remember { mutableStateOf<Job?>(null) }

    fun loadRadio(q: String, tag: String = "", country: String = "") {
        radioJob?.cancel()
        radioJob = scope.launch {
            val myJob = coroutineContext[Job]
            radioLoading = true
            try {
                val res = withContext(Dispatchers.IO) {
                    OnlineCatalog.searchRadio(q, tag, country)
                }
                if (radioJob === myJob) radioResults = res
            } finally {
                if (radioJob === myJob) radioLoading = false
            }
        }
    }

    fun loadArchive(q: String, preset: String) {
        archiveJob?.cancel()
        selectedArchive = null
        archiveTracks = emptyList()
        archiveJob = scope.launch {
            val myJob = coroutineContext[Job]
            archiveLoading = true
            try {
                val res = withContext(Dispatchers.IO) {
                    OnlineCatalog.searchArchive(q, preset)
                }
                if (archiveJob === myJob) archiveCollections = res
            } finally {
                if (archiveJob === myJob) archiveLoading = false
            }
        }
    }

    fun openArchiveCollection(col: CatalogCollection) {
        archiveJob?.cancel()
        selectedArchive = col
        archiveTracks = emptyList()
        archiveJob = scope.launch {
            val myJob = coroutineContext[Job]
            archiveLoading = true
            try {
                val res = withContext(Dispatchers.IO) {
                    OnlineCatalog.fetchArchiveTracks(col.feedOrArchiveId)
                }
                if (archiveJob === myJob) archiveTracks = res
            } finally {
                if (archiveJob === myJob) archiveLoading = false
            }
        }
    }

    fun loadPodcasts(q: String) {
        podcastJob?.cancel()
        selectedPodcast = null
        podcastEpisodes = emptyList()
        podcastJob = scope.launch {
            val myJob = coroutineContext[Job]
            podcastLoading = true
            try {
                val res = withContext(Dispatchers.IO) {
                    OnlineCatalog.searchPodcasts(q)
                }
                if (podcastJob === myJob) podcastShows = res
            } finally {
                if (podcastJob === myJob) podcastLoading = false
            }
        }
    }

    fun openPodcastShow(show: CatalogCollection) {
        podcastJob?.cancel()
        selectedPodcast = show
        podcastEpisodes = emptyList()
        podcastJob = scope.launch {
            val myJob = coroutineContext[Job]
            podcastLoading = true
            try {
                val res = withContext(Dispatchers.IO) {
                    OnlineCatalog.fetchPodcastEpisodes(show.feedOrArchiveId, show.title)
                }
                if (podcastJob === myJob) podcastEpisodes = res
            } finally {
                if (podcastJob === myJob) podcastLoading = false
            }
        }
    }

    LaunchedEffect(activeTab) {
        if (activeTab == 1 && archiveCollections.isEmpty() && !archiveLoading) {
            loadArchive(archiveQuery, archivePreset)
        } else if (activeTab == 2 && podcastShows.isEmpty() && !podcastLoading) {
            loadPodcasts(podcastQuery.ifBlank { "daily news" })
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
            // Dialog Title Bar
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
                    text = "ONLINE DIRECTORY / + URL",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
                UltraAmpButton(label = "X", onClick = onDismiss, fontSize = 10.sp)
            }

            Spacer(Modifier.height(6.dp))

            // 4 Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tabs = listOf("RADIO", "ARCHIVE", "PODCASTS", "URL")
                tabs.forEachIndexed { idx, label ->
                    UltraAmpButton(
                        label = label,
                        onClick = { activeTab = idx },
                        active = activeTab == idx,
                        modifier = Modifier.weight(1f),
                        fontSize = 10.sp
                    )
                }
            }

            // Preview Now-Playing Banner
            if (previewingItemId != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "▶ PREVIEW: ${previewingTitle.orEmpty()}",
                        color = UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    UltraAmpButton(label = "STOP", onClick = onStopPreview, fontSize = 9.sp)
                }
            }

            Spacer(Modifier.height(6.dp))

            when (activeTab) {
                0 -> {
                    // RADIO TAB
                    SearchBarRow(
                        value = radioQuery,
                        placeholder = "Search stations (e.g. synthwave, rock, CBC)...",
                        onValueChange = { radioQuery = it },
                        onSearch = {
                            radioChip = ""
                            loadRadio(radioQuery)
                        }
                    )
                    Spacer(Modifier.height(5.dp))
                    val radioChips = listOf(
                        "FEATURED" to Pair("", ""),
                        "NEWS" to Pair("news", ""),
                        "ROCK" to Pair("rock", ""),
                        "SYNTHWAVE" to Pair("synthwave", ""),
                        "METAL" to Pair("metal", ""),
                        "CHILL" to Pair("chillout", ""),
                        "CLASSIC" to Pair("classic rock", ""),
                        "CANADA" to Pair("", "CA")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        radioChips.forEach { (label, filter) ->
                            UltraAmpButton(
                                label = label,
                                active = radioChip == label,
                                fontSize = 9.sp,
                                onClick = {
                                    radioChip = label
                                    radioQuery = ""
                                    if (label == "FEATURED") {
                                        radioResults = OnlineCatalog.featuredRadioStations
                                    } else {
                                        loadRadio("", tag = filter.first, country = filter.second)
                                    }
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Tap station to preview • Tap lit + to save to playlist",
                        color = Color(0xFF9AA2BE),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    CatalogItemList(
                        items = radioResults,
                        isLoading = radioLoading,
                        emptyText = "No stations found. Try another search or genre.",
                        previewingItemId = previewingItemId,
                        downloadingItemIds = downloadingItemIds,
                        savedItemIds = savedItemIds,
                        onPreviewItem = onPreviewItem,
                        onActionItem = onSaveRadioItem,
                        modifier = Modifier.weight(1f)
                    )
                }

                1 -> {
                    // ARCHIVE.ORG TAB
                    if (selectedArchive == null) {
                        SearchBarRow(
                            value = archiveQuery,
                            placeholder = "Search Archive.org concerts, albums, MP4s...",
                            onValueChange = { archiveQuery = it },
                            onSearch = { loadArchive(archiveQuery, archivePreset) }
                        )
                        Spacer(Modifier.height(5.dp))
                        val archiveChips = listOf(
                            "LIVE MUSIC" to "collection:etree",
                            "CC MUSIC" to "collection:netlabels",
                            "SYNTHWAVE" to "mediatype:audio AND synthwave",
                            "VIDEOS" to "mediatype:movies AND format:MPEG4",
                            "AUDIOBOOKS" to "collection:librivoxaudio"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            archiveChips.forEach { (label, filter) ->
                                UltraAmpButton(
                                    label = label,
                                    active = archiveChip == label,
                                    fontSize = 9.sp,
                                    onClick = {
                                        archiveChip = label
                                        archivePreset = filter
                                        loadArchive(archiveQuery, filter)
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        CatalogCollectionList(
                            collections = archiveCollections,
                            isLoading = archiveLoading,
                            emptyText = "No Archive.org items found.",
                            onSelectCollection = { openArchiveCollection(it) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        val activeArchive = selectedArchive
                        DrillDownHeader(
                            title = activeArchive?.title.orEmpty(),
                            onBack = {
                                archiveJob?.cancel()
                                archiveJob = null
                                archiveLoading = false
                                selectedArchive = null
                                archiveTracks = emptyList()
                            }
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap track to preview • Tap lit ↓ to download offline",
                            color = Color(0xFF9AA2BE),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        CatalogItemList(
                            items = archiveTracks,
                            isLoading = archiveLoading,
                            emptyText = "No playable MP3/MP4 files in this collection.",
                            previewingItemId = previewingItemId,
                            downloadingItemIds = downloadingItemIds,
                            savedItemIds = savedItemIds,
                            onPreviewItem = onPreviewItem,
                            onActionItem = onDownloadItem,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                2 -> {
                    // PODCASTS TAB
                    if (selectedPodcast == null) {
                        SearchBarRow(
                            value = podcastQuery,
                            placeholder = "Search podcasts (e.g. news, tech, music)...",
                            onValueChange = { podcastQuery = it },
                            onSearch = {
                                podcastChip = ""
                                loadPodcasts(podcastQuery)
                            }
                        )
                        Spacer(Modifier.height(5.dp))
                        val podcastChips = listOf(
                            "NEWS" to "daily news",
                            "CANADA NEWS" to "CBC news Canada",
                            "MUSIC" to "music history",
                            "TECH" to "technology",
                            "HISTORY" to "history",
                            "SCIENCE" to "science"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            podcastChips.forEach { (label, term) ->
                                UltraAmpButton(
                                    label = label,
                                    active = podcastChip == label,
                                    fontSize = 9.sp,
                                    onClick = {
                                        podcastChip = label
                                        podcastQuery = ""
                                        loadPodcasts(term)
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        CatalogCollectionList(
                            collections = podcastShows,
                            isLoading = podcastLoading,
                            emptyText = "No podcasts found. Try another search term.",
                            onSelectCollection = { openPodcastShow(it) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        val activePodcast = selectedPodcast
                        DrillDownHeader(
                            title = activePodcast?.title.orEmpty(),
                            onBack = {
                                podcastJob?.cancel()
                                podcastJob = null
                                podcastLoading = false
                                selectedPodcast = null
                                podcastEpisodes = emptyList()
                            }
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap episode to preview • Tap lit ↓ to download offline",
                            color = Color(0xFF9AA2BE),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        CatalogItemList(
                            items = podcastEpisodes,
                            isLoading = podcastLoading,
                            emptyText = "No downloadable episodes found in this feed.",
                            previewingItemId = previewingItemId,
                            downloadingItemIds = downloadingItemIds,
                            savedItemIds = savedItemIds,
                            onPreviewItem = onPreviewItem,
                            onActionItem = onDownloadItem,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                else -> {
                    // DIRECT URL TAB
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(UltraAmpColors.ChassisDark)
                            .ultraAmpBevel(recessed = true)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Paste a direct .mp3 / .m4a / .opus / .mp4 file link to download offline, or an Internet Radio stream URL:",
                            color = Color(0xFFD0D6EA),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                        OutlinedTextField(
                            value = manualUrl,
                            onValueChange = { manualUrl = it },
                            singleLine = true,
                            label = { Text("https://...", fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                            textStyle = TextStyle(color = UltraAmpColors.NeonGreen, fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = UltraAmpColors.NeonGreen,
                                unfocusedBorderColor = UltraAmpColors.BevelLight,
                                focusedLabelColor = UltraAmpColors.NeonGreen,
                                unfocusedLabelColor = Color(0xFF9AA2BE),
                                focusedContainerColor = UltraAmpColors.LcdBlack,
                                unfocusedContainerColor = UltraAmpColors.LcdBlack
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = manualTitle,
                            onValueChange = { manualTitle = it },
                            singleLine = true,
                            label = { Text("Title / Station (optional)", fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                            textStyle = TextStyle(color = UltraAmpColors.NeonGreen, fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = UltraAmpColors.NeonGreen,
                                unfocusedBorderColor = UltraAmpColors.BevelLight,
                                focusedLabelColor = UltraAmpColors.NeonGreen,
                                unfocusedLabelColor = Color(0xFF9AA2BE),
                                focusedContainerColor = UltraAmpColors.LcdBlack,
                                unfocusedContainerColor = UltraAmpColors.LcdBlack
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UltraAmpButton(
                                label = "↓ SAVE FILE",
                                active = manualUrl.trim().startsWith("http"),
                                onClick = {
                                    if (manualUrl.trim().startsWith("http")) {
                                        onDownloadManualUrl(manualUrl.trim(), manualTitle.trim())
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                fontSize = 11.sp
                            )
                            UltraAmpButton(
                                label = "+ ADD RADIO",
                                active = manualUrl.trim().startsWith("http"),
                                onClick = {
                                    if (manualUrl.trim().startsWith("http")) {
                                        onAddManualRadio(manualUrl.trim(), manualTitle.trim())
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchBarRow(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = {
                Text(
                    text = placeholder,
                    color = Color(0xFF6B7394),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
        UltraAmpButton(label = "GO", onClick = onSearch, active = true, fontSize = 11.sp)
    }
}

@Composable
private fun DrillDownHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(UltraAmpColors.ChassisDark)
            .ultraAmpBevel(recessed = true)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        UltraAmpButton(label = "← BACK", onClick = onBack, fontSize = 10.sp)
        Text(
            text = title,
            color = UltraAmpColors.TitleBarGold,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CatalogCollectionList(
    collections: List<CatalogCollection>,
    isLoading: Boolean,
    emptyText: String,
    onSelectCollection: (CatalogCollection) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(UltraAmpColors.LcdBlack)
            .ultraAmpBevel(recessed = true)
            .padding(4.dp)
    ) {
        when {
            isLoading -> {
                Text(
                    text = "LOADING DIRECTORY...",
                    color = UltraAmpColors.NeonGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            collections.isEmpty() -> {
                Text(
                    text = emptyText,
                    color = UltraAmpColors.DimGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.Center).padding(12.dp)
                )
            }
            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(collections, key = { it.id }) { col ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectCollection(col) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = col.title,
                                    color = UltraAmpColors.NeonGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = col.subtitle,
                                    color = UltraAmpColors.DimGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "OPEN ›",
                                color = UltraAmpColors.TitleBarGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogItemList(
    items: List<CatalogItem>,
    isLoading: Boolean,
    emptyText: String,
    previewingItemId: String?,
    downloadingItemIds: Set<String>,
    savedItemIds: Set<String>,
    onPreviewItem: (CatalogItem) -> Unit,
    onActionItem: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(UltraAmpColors.LcdBlack)
            .ultraAmpBevel(recessed = true)
            .padding(4.dp)
    ) {
        when {
            isLoading -> {
                Text(
                    text = "LOADING...",
                    color = UltraAmpColors.NeonGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            items.isEmpty() -> {
                Text(
                    text = emptyText,
                    color = UltraAmpColors.DimGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.Center).padding(12.dp)
                )
            }
            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(items, key = { it.id }) { item ->
                        val isPreviewing = item.id == previewingItemId
                        val isDownloading = item.id in downloadingItemIds
                        val isSaved = item.id in savedItemIds

                        val rowBg = if (isPreviewing) UltraAmpColors.PlaylistActiveBg else Color.Transparent
                        val titleColor = if (isPreviewing) Color.White else UltraAmpColors.NeonGreen
                        val subColor = if (isPreviewing) Color(0xFFB8E8B8) else UltraAmpColors.DimGreen

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .clickable { onPreviewItem(item) }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = (if (isPreviewing) "▶ " else "") + item.title,
                                    color = titleColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isPreviewing) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    color = subColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            // Action button: lights up bright neon green when this row is previewing!
                            val btnLabel = when {
                                isSaved -> "✓"
                                isDownloading -> ".."
                                item.isLiveRadio -> "+"
                                else -> "↓"
                            }
                            val btnBg = when {
                                isSaved -> Color(0xFF153B15)
                                isPreviewing -> Color(0xFF1A5A1A)
                                else -> UltraAmpColors.ButtonFace
                            }
                            val btnTextColor = when {
                                isSaved -> UltraAmpColors.NeonGreen
                                isDownloading -> UltraAmpColors.TitleBarGold
                                isPreviewing -> UltraAmpColors.NeonGreen
                                else -> Color(0xFF6B7394)
                            }

                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(28.dp)
                                    .background(btnBg)
                                    .ultraAmpBevel(recessed = isSaved)
                                    .clickable(enabled = !isDownloading && !isSaved) {
                                        onActionItem(item)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = btnLabel,
                                    color = btnTextColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
