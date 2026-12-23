package com.nostr.tvframe.ui.screens

import android.view.KeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nostr.tvframe.BuildConfig
import com.nostr.tvframe.R
import com.nostr.tvframe.data.safety.FlavorSafeSearch
import com.nostr.tvframe.data.sync.SyncPhase
import com.nostr.tvframe.data.sync.SyncStatus
import com.nostr.tvframe.domain.model.FontFamilyOption
import com.nostr.tvframe.domain.model.OrientationFilter
import com.nostr.tvframe.domain.model.OverlayAnchor
import com.nostr.tvframe.domain.model.PHOTOS_PER_SYNC_OPTIONS
import com.nostr.tvframe.domain.model.PhotoDisplayMode
import com.nostr.tvframe.domain.model.PhotoItem
import com.nostr.tvframe.domain.model.PhotoSourceType
import com.nostr.tvframe.domain.model.QrColorTheme
import com.nostr.tvframe.domain.model.ResolutionFloor
import com.nostr.tvframe.domain.model.ScreensaverMode
import com.nostr.tvframe.domain.model.SmbAuthMode
import com.nostr.tvframe.domain.model.TextColorPreset
import com.nostr.tvframe.domain.model.TextContrastMode
import com.nostr.tvframe.domain.model.TextScaleOption
import com.nostr.tvframe.domain.model.UiScaleOption
import com.nostr.tvframe.domain.model.UserPreferences
import com.nostr.tvframe.domain.model.WikimediaCategoryFilter
import com.nostr.tvframe.ui.MainViewModel
import com.nostr.tvframe.ui.slideshow.SlideshowRenderer
import com.nostr.tvframe.ui.theme.TvBackgroundDark
import com.nostr.tvframe.ui.theme.TvFavoriteCoral
import com.nostr.tvframe.ui.theme.TvFocusAccent
import com.nostr.tvframe.ui.theme.TvSurfaceCard
import com.nostr.tvframe.ui.theme.TvTextPrimary
import com.nostr.tvframe.ui.theme.TvTextSecondary
import com.nostr.tvframe.ui.theme.TvZapGold
import com.nostr.tvframe.ui.theme.tvFocusableCard
import com.nostr.tvframe.util.FlavorAboutConfig
import com.nostr.tvframe.util.QrCodeGenerator
import com.nostr.tvframe.util.StoreFlavor
import kotlinx.coroutines.launch

enum class TvNavTab(val title: String) {
    GALLERY("🖼 Gallery & Filters"),
    FAVORITES("♥ Favorites"),
    STORAGE_SMB("💾 USB & SMB NAS"),
    OVERLAY_STUDIO("🎨 Overlay Studio"),
    TV_SETUP_GUIDE("📺 TV Setup"),
    ABOUT_NOSTR(FlavorAboutConfig.tabTitle)
}

@Composable
fun MainTvScreen(
    viewModel: MainViewModel,
    onRequestUsbSafPicker: () -> Unit,
    onRequestAllFilesPermission: () -> Unit,
    onOpenSystemDreamSettings: () -> Unit
) {
    val prefs by viewModel.userPreferences.collectAsState()
    val playlist by viewModel.activePlaylist.collectAsState()
    val favorites by viewModel.favoritePhotos.collectAsState()
    val selectedGalleryIds by viewModel.selectedGalleryIds.collectAsState()
    val selectedFavIds by viewModel.selectedFavoriteIds.collectAsState()
    val usbVolumes by viewModel.detectedUsbVolumes.collectAsState()
    val cacheUsageMb by viewModel.cacheUsageMb.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val syncScheduleLine by viewModel.syncScheduleLine.collectAsState()
    val activeQueryLabel by viewModel.activeQueryLabel.collectAsState()
    val seenCount by viewModel.seenCount.collectAsState()
    val statusToast by viewModel.statusToast.collectAsState()
    val usbBanner by viewModel.usbBannerMessage.collectAsState()

    var currentTab by remember { mutableStateOf(TvNavTab.GALLERY) }
    var isFullscreenSlideshowActive by remember { mutableStateOf(false) }
    // Photo the slideshow opens on: the one tapped in the Gallery, or null for "from the start".
    var slideshowStartId by remember { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<ConfirmAction?>(null) }

    if (isFullscreenSlideshowActive) {
        SlideshowRenderer(
            photos = playlist,
            preferences = prefs,
            isDreamServiceMode = false,
            usbStatusBanner = usbBanner,
            startPhotoId = slideshowStartId,
            onToggleFavorite = { viewModel.togglePhotoFavorite(it) },
            onPhotoDisplayed = { viewModel.markPhotoViewed(it) },
            onExitOrWakeTv = { isFullscreenSlideshowActive = false }
        )
        return
    }

    // Apply user-configurable UI Scale (Compact 75%, Normal 85%, Large 95%, Extra Large 108%)
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, prefs.uiScale) {
        Density(
            density = baseDensity.density * prefs.uiScale.scaleFactor,
            fontScale = prefs.uiScale.scaleFactor
        )
    }

    // Keep Android TV's ~5% overscan safe margin in base density so it never shrinks when
    // the user picks Compact UI scale or overflows at Extra Large.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvBackgroundDark)
            .padding(horizontal = 40.dp, vertical = 24.dp)
    ) {
        CompositionLocalProvider(LocalDensity provides scaledDensity) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar with Quick UI Size Button & Start Slideshow Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "TVFrame",
                            color = TvTextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            color = TvFocusAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(Color(0xFF1E293B), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                        Text(
                            text = "Wikimedia • USB • SMB NAS • Android TV & Google TV",
                            color = TvTextSecondary,
                            fontSize = 13.sp
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Quick UI / Menu Scale Toggle right in the top bar
                        TvActionButton(
                            label = "🔍 UI Size: ${prefs.uiScale.label}",
                            accentColor = TvZapGold,
                            onClick = { viewModel.cycleUiScale() }
                        )

                        TvActionButton(
                            label = "▶ Start Live Slideshow (${playlist.size})",
                            accentColor = TvFocusAccent,
                            onClick = {
                                slideshowStartId = null
                                isFullscreenSlideshowActive = true
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // All 6 Navigation Tabs in a balanced Row with inner padding so no pill is ever clipped at the screen edge
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                ) {
                    TvNavTab.entries.forEach { tab ->
                        val selected = tab == currentTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .tvFocusableCard(cornerRadiusDp = 999)
                                .background(
                                    if (selected) TvFocusAccent.copy(alpha = 0.24f) else TvSurfaceCard,
                                    RoundedCornerShape(999.dp)
                                )
                                .clickable { currentTab = tab }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.title,
                                color = if (selected) TvFocusAccent else TvTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Optional Status / USB Hot-Plug Toast Banner
                val activeMessage = statusToast ?: usbBanner
                if (!activeMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1E293B), RoundedCornerShape(8.dp))
                            .border(1.dp, TvFocusAccent, RoundedCornerShape(8.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeMessage,
                            color = TvTextPrimary,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        )
                        TvActionButton(
                            label = "Dismiss",
                            onClick = { viewModel.dismissToast() }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Main Content Area
                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        TvNavTab.GALLERY -> GalleryAndFiltersTab(
                            prefs = prefs,
                            playlist = playlist,
                            selectedGalleryIds = selectedGalleryIds,
                            isRefreshing = isRefreshing,
                            syncStatus = syncStatus,
                            syncScheduleLine = syncScheduleLine,
                            activeQueryLabel = activeQueryLabel,
                            onToggleCategory = { viewModel.toggleCategory(it) },
                            onSubmitCustomSearch = { viewModel.submitCustomSearch(it) },
                            onSelectFilters = { orientation, resFloor ->
                                viewModel.updatePhotoFilters(orientation, resFloor)
                            },
                            onSelectDisplayMode = { viewModel.updatePhotoDisplayMode(it) },
                            onSelectPhotosPerSync = { viewModel.updatePhotosPerSync(it) },
                            onRefresh = { viewModel.refreshSources() },
                            onToggleFavorite = { viewModel.togglePhotoFavorite(it) },
                            onDeleteSinglePhoto = { viewModel.deleteSinglePhoto(it.id) },
                            onToggleGallerySelect = { viewModel.toggleGallerySelection(it) },
                            onSelectAllGallery = { viewModel.selectAllGalleryPhotos() },
                            onClearGallerySelect = { viewModel.clearGallerySelection() },
                            onDeleteSelectedGallery = { viewModel.deleteSelectedGalleryPhotos() },
                            onDeleteAllNonFavorites = {
                                pendingConfirm = ConfirmAction(
                                    title = "Clear all non-favorite photos?",
                                    message = "Every non-favorite photo will be removed from the gallery. Your favorites stay untouched.",
                                    confirmLabel = "Clear Non-Favorites",
                                    onConfirm = { viewModel.deleteAllNonFavoriteGalleryPhotos() }
                                )
                            },
                            seenCount = seenCount,
                            onResetSeenHistory = {
                                pendingConfirm = ConfirmAction(
                                    title = "Reset seen history?",
                                    message = "TVFrame will forget the $seenCount photos it has downloaded before, so future syncs can bring them back.",
                                    confirmLabel = "Reset History",
                                    onConfirm = { viewModel.resetSeenHistory() }
                                )
                            },
                            onLaunchSlideshowAt = { photoId ->
                                slideshowStartId = photoId
                                isFullscreenSlideshowActive = true
                            }
                        )

                        TvNavTab.FAVORITES -> FavoritesTab(
                            favorites = favorites,
                            selectedIds = selectedFavIds,
                            prefs = prefs,
                            onToggleSelect = { viewModel.toggleFavoriteSelection(it) },
                            onSelectAll = { viewModel.selectAllFavorites() },
                            onClearSelection = { viewModel.clearFavoriteSelection() },
                            onDeleteSelected = { deleteDisk -> viewModel.deleteSelectedFavorites(deleteDisk) },
                            onDeleteAll = { deleteDisk ->
                                pendingConfirm = ConfirmAction(
                                    title = "Delete all ${favorites.size} favorites?",
                                    message = "This permanently removes every saved favorite from TVFrame. You can't undo this.",
                                    confirmLabel = "Delete All Favorites",
                                    onConfirm = { viewModel.deleteAllFavorites(deleteDisk) }
                                )
                            },
                            onDeleteSinglePhoto = { viewModel.deleteSinglePhoto(it.id) },
                            onSelectScreensaverMode = { viewModel.updateScreensaverMode(it) },
                            onLaunchSlideshow = {
                                slideshowStartId = null
                                isFullscreenSlideshowActive = true
                            }
                        )

                        TvNavTab.STORAGE_SMB -> StorageAndSmbTab(
                            viewModel = viewModel,
                            prefs = prefs,
                            usbVolumes = usbVolumes.map { "${it.displayName} (${it.freeSpaceMb} MB free) — ${it.rootPath}" to it.rootPath },
                            cacheUsageMb = cacheUsageMb,
                            onRequestUsbSafPicker = onRequestUsbSafPicker,
                            onRequestAllFilesPermission = onRequestAllFilesPermission
                        )

                        TvNavTab.OVERLAY_STUDIO -> OverlayStudioTab(
                            prefs = prefs,
                            viewModel = viewModel
                        )

                        TvNavTab.TV_SETUP_GUIDE -> TvSetupGuideTab(
                            onOpenSystemDreamSettings = onOpenSystemDreamSettings,
                            onLaunchPreview = {
                                slideshowStartId = null
                                isFullscreenSlideshowActive = true
                            }
                        )

                        TvNavTab.ABOUT_NOSTR -> AboutMeNostrZapsTab()
                    }
                }
            }

            pendingConfirm?.let { action ->
                TvConfirmDialog(
                    action = action,
                    onDismiss = { pendingConfirm = null }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GalleryAndFiltersTab(
    prefs: UserPreferences,
    playlist: List<PhotoItem>,
    selectedGalleryIds: Set<String>,
    isRefreshing: Boolean,
    syncStatus: SyncStatus,
    syncScheduleLine: String,
    activeQueryLabel: String,
    onToggleCategory: (WikimediaCategoryFilter) -> Unit,
    onSubmitCustomSearch: (String) -> Unit,
    onSelectFilters: (OrientationFilter?, ResolutionFloor?) -> Unit,
    onSelectDisplayMode: (PhotoDisplayMode) -> Unit,
    onSelectPhotosPerSync: (Int) -> Unit,
    onRefresh: () -> Unit,
    onToggleFavorite: (PhotoItem) -> Unit,
    onDeleteSinglePhoto: (PhotoItem) -> Unit,
    onToggleGallerySelect: (String) -> Unit,
    onSelectAllGallery: () -> Unit,
    onClearGallerySelect: () -> Unit,
    onDeleteSelectedGallery: () -> Unit,
    onDeleteAllNonFavorites: () -> Unit,
    seenCount: Int,
    onResetSeenHistory: () -> Unit,
    /** Opens the slideshow on the given photo. */
    onLaunchSlideshowAt: (String) -> Unit
) {
    var customSearchText by remember(prefs.customSearchQuery) { mutableStateOf(prefs.customSearchQuery) }
    var isSelectionMode by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Row 1: Wikimedia Topic Presets (multi-select)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                Text(
                    text = "Categories (pick one or more):",
                    color = TvTextSecondary,
                    fontSize = 12.sp
                )
            }
            items(StoreFlavor.availableCategories) { filter ->
                val isSelected = filter in prefs.activeCategories
                TvActionButton(
                    label = if (isSelected) "☑ ${filter.displayName}" else "☐ ${filter.displayName}",
                    accentColor = if (isSelected) TvFocusAccent else TvTextSecondary,
                    // Toggles this category on/off; presets never touch the custom search text.
                    onClick = { onToggleCategory(filter) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Row 2: Minimum resolution (single choice) and photo shape
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                Text(text = "Minimum resolution:", color = TvTextSecondary, fontSize = 12.sp)
            }
            items(ResolutionFloor.entries) { floor ->
                val selected = prefs.resolutionFloor == floor
                TvActionButton(
                    label = if (selected) "◉ ${floor.longLabel}" else "○ ${floor.longLabel}",
                    accentColor = if (selected) TvFocusAccent else TvTextSecondary,
                    onClick = { onSelectFilters(null, floor) }
                )
            }

            item {
                Text(
                    text = "Shape:",
                    color = TvTextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
            items(OrientationFilter.entries) { orientation ->
                val selected = prefs.orientationFilter == orientation
                TvActionButton(
                    label = if (selected) "◉ ${orientation.label}" else "○ ${orientation.label}",
                    accentColor = if (selected) TvFocusAccent else TvTextSecondary,
                    onClick = { onSelectFilters(orientation, null) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Row 2b: Photos per sync, and how photos fill the screen
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                Text(text = "Photos per sync:", color = TvTextSecondary, fontSize = 12.sp)
            }
            items(PHOTOS_PER_SYNC_OPTIONS) { count ->
                val selected = prefs.photosPerSync == count
                TvActionButton(
                    label = if (selected) "◉ $count" else "○ $count",
                    accentColor = if (selected) TvFocusAccent else TvTextSecondary,
                    onClick = { onSelectPhotosPerSync(count) }
                )
            }
            item {
                Text(
                    text = "Display:",
                    color = TvTextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
            items(PhotoDisplayMode.entries) { mode ->
                val selected = prefs.photoDisplayMode == mode
                TvActionButton(
                    label = if (selected) "🖥 ✓ ${mode.label}" else "🖥 ${mode.label}",
                    accentColor = if (selected) TvZapGold else TvTextSecondary,
                    onClick = { onSelectDisplayMode(mode) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Downloading: $activeQueryLabel",
            color = TvTextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Row 3: Custom Search + Refresh + Gallery Delete Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // The search box only exists while "Custom Search" is the selected category, so it is
            // never mistaken for something that affects the preset categories.
            if (StoreFlavor.allowCustomSearch &&
                WikimediaCategoryFilter.CUSTOM_QUERY in prefs.activeCategories
            ) {
                val submitSearch = { onSubmitCustomSearch(customSearchText) }
                OutlinedTextField(
                    value = customSearchText,
                    onValueChange = { customSearchText = it },
                    label = { Text("Custom search (e.g., Dolomites, Swiss Alps, Kingfisher)") },
                    supportingText = if (FlavorSafeSearch.policy.isStrict) {
                        { Text("Family-safe: searches Wikimedia's featured and quality photos only") }
                    } else {
                        null
                    },
                    placeholder = { Text("Type what you want to see, then press Search") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = TvFocusAccent,
                        unfocusedBorderColor = Color(0xFF475569)
                    ),
                    modifier = Modifier.weight(1f)
                )

                TvActionButton(
                    label = "🔍 Search",
                    accentColor = TvFocusAccent,
                    onClick = submitSearch
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }


            TvActionButton(
                label = if (isRefreshing) "Syncing…" else "⟳ Sync ${prefs.photosPerSync} New",
                accentColor = TvFocusAccent,
                onClick = onRefresh
            )

            TvActionButton(
                label = if (isSelectionMode) "✓ Select Mode ON" else "☑ Select to Delete",
                accentColor = if (isSelectionMode) TvZapGold else TvTextSecondary,
                onClick = {
                    isSelectionMode = !isSelectionMode
                    if (!isSelectionMode) onClearGallerySelect()
                }
            )

            if (isSelectionMode) {
                TvActionButton(label = "Select All", onClick = onSelectAllGallery)
                if (selectedGalleryIds.isNotEmpty()) {
                    TvActionButton(
                        label = "🗑 Delete Selected (${selectedGalleryIds.size})",
                        accentColor = TvFavoriteCoral,
                        onClick = onDeleteSelectedGallery
                    )
                }
            }

            TvActionButton(
                label = "🗑 Clear Non-Favorites",
                accentColor = TvFavoriteCoral,
                onClick = onDeleteAllNonFavorites
            )

            // Syncs skip photos downloaded before (even after clearing); this forgets them.
            TvActionButton(
                label = "↺ Reset seen history ($seenCount)",
                accentColor = TvTextSecondary,
                onClick = onResetSeenHistory
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        SyncStatusCard(status = syncStatus, scheduleLine = syncScheduleLine)

        Spacer(modifier = Modifier.height(10.dp))

        // Downloaded / Active Photos Grid
        if (playlist.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No photos in playlist for this filter. Click '⟳ Sync' or pick a lower minimum resolution (e.g., 1080p instead of 4K).",
                    color = TvTextSecondary,
                    fontSize = 15.sp
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(4.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(playlist, key = { it.id }) { photo ->
                    PhotoGridCard(
                        photo = photo,
                        isSelected = photo.id in selectedGalleryIds,
                        onPrimaryClick = {
                            if (isSelectionMode) {
                                onToggleGallerySelect(photo.id)
                            } else {
                                onLaunchSlideshowAt(photo.id)
                            }
                        },
                        onToggleFavorite = { onToggleFavorite(photo) },
                        onDeletePhoto = { onDeleteSinglePhoto(photo) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FavoritesTab(
    favorites: List<PhotoItem>,
    selectedIds: Set<String>,
    prefs: UserPreferences,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onDeleteSelected: (Boolean) -> Unit,
    onDeleteAll: (Boolean) -> Unit,
    onDeleteSinglePhoto: (PhotoItem) -> Unit,
    onSelectScreensaverMode: (ScreensaverMode) -> Unit,
    onLaunchSlideshow: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Header & Wrapped Action Buttons so nothing overflows off the right edge
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.padding(end = 12.dp)) {
                Text(
                    text = "Protected Favorites (${favorites.size})",
                    color = TvTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Favorited photos are never auto-deleted by cache cleanup. Click any card to select, or use 🗑 on a card.",
                    color = TvTextSecondary,
                    fontSize = 12.sp
                )
            }

            // Screensaver mode (single choice): All Sources / Favorites Only / Favorites (Random)
            Text(
                text = "Screensaver:",
                color = TvTextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            ScreensaverMode.entries.forEach { mode ->
                val selected = prefs.screensaverMode == mode
                TvActionButton(
                    label = if (selected) "◉ ${mode.label}" else "○ ${mode.label}",
                    accentColor = if (selected) TvFavoriteCoral else TvTextSecondary,
                    onClick = { onSelectScreensaverMode(mode) }
                )
            }

            if (favorites.isNotEmpty()) {
                TvActionButton(label = "Select All (${favorites.size})", onClick = onSelectAll)
                if (selectedIds.isNotEmpty()) {
                    TvActionButton(label = "Clear Selection", onClick = onClearSelection)
                    TvActionButton(
                        label = "♡ Unfavorite Selected (${selectedIds.size})",
                        accentColor = TvZapGold,
                        onClick = { onDeleteSelected(false) }
                    )
                    TvActionButton(
                        label = "🗑 Delete Selected (${selectedIds.size})",
                        accentColor = TvFavoriteCoral,
                        onClick = { onDeleteSelected(true) }
                    )
                }
                TvActionButton(
                    label = "🗑 Delete All Favorites",
                    accentColor = TvFavoriteCoral,
                    onClick = { onDeleteAll(true) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (favorites.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No Favorites saved yet. Press Center/OK on your TV remote during any slideshow or click ♥ on any photo in Gallery!",
                    color = TvTextSecondary,
                    fontSize = 15.sp
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(4.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(favorites, key = { it.id }) { photo ->
                    PhotoGridCard(
                        photo = photo,
                        isSelected = photo.id in selectedIds,
                        onPrimaryClick = { onToggleSelect(photo.id) },
                        onToggleFavorite = { onToggleSelect(photo.id) },
                        onDeletePhoto = { onDeleteSinglePhoto(photo) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorageAndSmbTab(
    viewModel: MainViewModel,
    prefs: UserPreferences,
    usbVolumes: List<Pair<String, String>>,
    cacheUsageMb: Long,
    onRequestUsbSafPicker: () -> Unit,
    onRequestAllFilesPermission: () -> Unit
) {
    var smbHost by remember(prefs.smbHostIp) { mutableStateOf(prefs.smbHostIp) }
    var smbShare by remember(prefs.smbShareAndPath) { mutableStateOf(prefs.smbShareAndPath) }
    var smbAuthMode by remember(prefs.smbAuthMode) { mutableStateOf(prefs.smbAuthMode) }
    var smbDomain by remember { mutableStateOf("") }
    var smbUser by remember { mutableStateOf("") }
    var smbPassword by remember { mutableStateOf("") }

    // Load encrypted SMB credentials off the main thread so Keystore access never stalls UI.
    LaunchedEffect(Unit) {
        val creds = viewModel.loadSavedSmbCredentials()
        smbDomain = creds.domain
        smbUser = creds.username
        smbPassword = creds.password
    }

    val smbFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = TvFocusAccent,
        unfocusedBorderColor = Color(0xFF475569)
    )

    val submitSmb = {
        viewModel.saveAndTestSmbShare(
            hostIp = smbHost,
            shareAndPath = smbShare,
            authMode = smbAuthMode,
            domain = smbDomain,
            username = smbUser,
            password = smbPassword
        )
    }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left Column: External USB Storage Expansion & Hot-Plug Safety
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(TvSurfaceCard, RoundedCornerShape(14.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "1. External USB Storage & Cache Quota",
                color = TvFocusAccent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "• Hot-Plug Protected: Unplugging a USB drive falls back to internal TV storage automatically.\n• QR Code Auto-Hide: QR codes automatically hide on USB and SMB photos.",
                color = TvTextSecondary,
                fontSize = 12.sp
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TvActionButton(
                    label = if (prefs.enableUsbSource) "✓ USB Source Enabled" else "Enable USB Source",
                    accentColor = if (prefs.enableUsbSource) TvFocusAccent else TvTextSecondary,
                    onClick = { viewModel.updateSourceToggles(enableUsb = !prefs.enableUsbSource) }
                )
                TvActionButton(
                    label = "Pick USB Folder (SAF)",
                    onClick = onRequestUsbSafPicker
                )
                if (viewModel.canRequestAllFilesAccess && !viewModel.hasAllFilesAccess()) {
                    TvActionButton(
                        label = "Grant All-Files Access",
                        accentColor = TvZapGold,
                        onClick = onRequestAllFilesPermission
                    )
                }
            }

            if (!viewModel.canRequestAllFilesAccess) {
                Text(
                    text = "Tip: if your TV has no folder picker, copy photos into Android/data/${BuildConfig.APPLICATION_ID}/files on your USB drive, or use a Network Share (SMB).",
                    color = TvTextSecondary,
                    fontSize = 12.sp
                )
            }

            Text(
                text = "Detected USB Volumes:",
                color = TvTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            if (usbVolumes.isEmpty()) {
                Text(
                    text = "No external USB drive currently mounted. Using internal TV flash storage.",
                    color = TvTextSecondary,
                    fontSize = 12.sp
                )
            } else {
                usbVolumes.forEach { (label, path) ->
                    TvActionButton(
                        label = if (prefs.usbDirectoryPath == path) "✓ $label" else label,
                        accentColor = if (prefs.usbDirectoryPath == path) TvFocusAccent else TvTextPrimary,
                        onClick = {
                            viewModel.selectUsbVolumePath(path, prefs.useUsbForImageCache, prefs.cacheQuotaMb)
                        }
                    )
                }
            }

            Text(
                text = "Smart LRU Cache: $cacheUsageMb MB / ${prefs.cacheQuotaMb} MB Quota (Favorites Excluded)",
                color = TvTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(512, 1024, 2048, 4096, 8192).forEach { quota ->
                    val selected = prefs.cacheQuotaMb == quota
                    TvActionButton(
                        label = "${quota}MB",
                        accentColor = if (selected) TvFocusAccent else TvTextSecondary,
                        onClick = { viewModel.updateCacheQuota(quota, prefs.useUsbForImageCache) }
                    )
                }
            }
        }

        // Right Column: SMB / NAS Local Network Sync (jcifs-ng)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(TvSurfaceCard, RoundedCornerShape(14.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "2. Local Network Share (SMBv2 / SMBv3 NAS Sync)",
                color = TvFocusAccent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmbAuthMode.entries.forEach { mode ->
                    val selected = smbAuthMode == mode
                    TvActionButton(
                        label = if (selected) "✓ ${mode.label}" else mode.label,
                        accentColor = if (selected) TvFocusAccent else TvTextSecondary,
                        onClick = { smbAuthMode = mode }
                    )
                }
            }

            OutlinedTextField(
                value = smbHost,
                onValueChange = { smbHost = it },
                label = { Text("NAS / PC Host IP (e.g., 192.168.1.50)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Next,
                    autoCorrectEnabled = false
                ),
                colors = smbFieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = smbShare,
                onValueChange = { smbShare = it },
                label = { Text("Share Name & Folder Path (e.g., Photos/TVWallpapers)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    imeAction = if (smbAuthMode == SmbAuthMode.USER_PASSWORD) ImeAction.Next else ImeAction.Done,
                    autoCorrectEnabled = false
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (smbAuthMode == SmbAuthMode.GUEST_ANONYMOUS) submitSmb() }
                ),
                colors = smbFieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            if (smbAuthMode == SmbAuthMode.USER_PASSWORD) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = smbDomain,
                        onValueChange = { smbDomain = it },
                        label = { Text("Domain (Optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Next,
                            autoCorrectEnabled = false
                        ),
                        colors = smbFieldColors,
                        modifier = Modifier.weight(0.4f)
                    )
                    OutlinedTextField(
                        value = smbUser,
                        onValueChange = { smbUser = it },
                        label = { Text("Username") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Next,
                            autoCorrectEnabled = false
                        ),
                        colors = smbFieldColors,
                        modifier = Modifier.weight(0.6f)
                    )
                }
                // Masked like any password field; it's stored encrypted on the TV.
                OutlinedTextField(
                    value = smbPassword,
                    onValueChange = { smbPassword = it },
                    label = { Text("Password") },
                    supportingText = { Text("Saved encrypted on this TV only") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        autoCorrectEnabled = false
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitSmb() }),
                    colors = smbFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TvActionButton(
                    label = "Connect & Sync SMB Share",
                    accentColor = TvFocusAccent,
                    onClick = submitSmb
                )
                TvActionButton(
                    label = if (prefs.enableSmbSource) "✓ SMB Source Active" else "SMB Disabled",
                    accentColor = if (prefs.enableSmbSource) TvZapGold else TvTextSecondary,
                    onClick = { viewModel.updateSourceToggles(enableSmb = !prefs.enableSmbSource) }
                )
            }
        }
    }
}

@Composable
private fun OverlayStudioTab(
    prefs: UserPreferences,
    viewModel: MainViewModel
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left: Granular Controls for UI Scale, Positioning, Typography, QR & Motion
        Column(
            modifier = Modifier
                .weight(1.35f)
                .fillMaxHeight()
                .background(TvSurfaceCard, RoundedCornerShape(14.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "App Menu / UI Scale (Shrink or Enlarge Screen Menus & Text)",
                color = TvZapGold,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(UiScaleOption.entries) { scaleOpt ->
                    TvActionButton(
                        label = if (prefs.uiScale == scaleOpt) "✓ ${scaleOpt.label}" else scaleOpt.label,
                        accentColor = if (prefs.uiScale == scaleOpt) TvZapGold else TvTextSecondary,
                        onClick = { viewModel.updateUiScale(scaleOpt) }
                    )
                }
            }

            Text(
                text = "Independent Anchor Positioning",
                color = TvFocusAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            Text("Text Anchor (Photographer & Location):", color = TvTextSecondary, fontSize = 12.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(OverlayAnchor.entries) { anchor ->
                    TvActionButton(
                        label = if (prefs.textAnchor == anchor) "✓ ${anchor.label}" else anchor.label,
                        accentColor = if (prefs.textAnchor == anchor) TvFocusAccent else TvTextSecondary,
                        onClick = { viewModel.updateAnchors(anchor, prefs.qrAnchor) }
                    )
                }
            }

            Text("QR Code Anchor (Wikimedia only; auto-hidden on USB/SMB):", color = TvTextSecondary, fontSize = 12.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(OverlayAnchor.entries) { anchor ->
                    TvActionButton(
                        label = if (prefs.qrAnchor == anchor) "✓ ${anchor.label}" else anchor.label,
                        accentColor = if (prefs.qrAnchor == anchor) TvFocusAccent else TvTextSecondary,
                        onClick = { viewModel.updateAnchors(prefs.textAnchor, anchor) }
                    )
                }
            }

            Text(
                text = "Overlay Typography, Scale & Contrast",
                color = TvFocusAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FontFamilyOption.entries) { font ->
                    TvActionButton(
                        label = if (prefs.fontFamily == font) "✓ ${font.label}" else font.label,
                        accentColor = if (prefs.fontFamily == font) TvFocusAccent else TvTextSecondary,
                        onClick = {
                            viewModel.updateTypography(font, prefs.textScale, prefs.textColor, prefs.textContrastMode)
                        }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TextScaleOption.entries) { scale ->
                    TvActionButton(
                        label = if (prefs.textScale == scale) "✓ ${scale.label}" else scale.label,
                        accentColor = if (prefs.textScale == scale) TvFocusAccent else TvTextSecondary,
                        onClick = {
                            viewModel.updateTypography(prefs.fontFamily, scale, prefs.textColor, prefs.textContrastMode)
                        }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TextColorPreset.entries) { colorPreset ->
                    TvActionButton(
                        label = if (prefs.textColor == colorPreset) "✓ ${colorPreset.label}" else colorPreset.label,
                        accentColor = if (prefs.textColor == colorPreset) TvFocusAccent else TvTextSecondary,
                        onClick = {
                            viewModel.updateTypography(prefs.fontFamily, prefs.textScale, colorPreset, prefs.textContrastMode)
                        }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TextContrastMode.entries) { mode ->
                    TvActionButton(
                        label = if (prefs.textContrastMode == mode) "✓ ${mode.label}" else mode.label,
                        accentColor = if (prefs.textContrastMode == mode) TvFocusAccent else TvTextSecondary,
                        onClick = {
                            viewModel.updateTypography(prefs.fontFamily, prefs.textScale, prefs.textColor, mode)
                        }
                    )
                }
            }

            Text(
                text = "QR Theme, Visibility & Slideshow Motion",
                color = TvFocusAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvActionButton(
                    label = if (prefs.showLocation) "✓ Show Location" else "Hide Location",
                    accentColor = if (prefs.showLocation) TvFocusAccent else TvTextSecondary,
                    onClick = {
                        viewModel.updateQrAndVisibility(
                            showPhotographer = prefs.showPhotographerCredit,
                            showLocation = !prefs.showLocation,
                            showQrOnWikimedia = prefs.showQrCodeOnWikimedia,
                            qrColorTheme = prefs.qrColorTheme,
                            qrSizeDp = prefs.qrSizeDp,
                            qrQuietZone = prefs.qrQuietZoneModules,
                            edgePaddingDp = prefs.overlayEdgePaddingDp
                        )
                    }
                )
                TvActionButton(
                    label = if (prefs.showPhotographerCredit) "✓ Show Photographer" else "Hide Photographer",
                    accentColor = if (prefs.showPhotographerCredit) TvFocusAccent else TvTextSecondary,
                    onClick = {
                        viewModel.updateQrAndVisibility(
                            showPhotographer = !prefs.showPhotographerCredit,
                            showLocation = prefs.showLocation,
                            showQrOnWikimedia = prefs.showQrCodeOnWikimedia,
                            qrColorTheme = prefs.qrColorTheme,
                            qrSizeDp = prefs.qrSizeDp,
                            qrQuietZone = prefs.qrQuietZoneModules,
                            edgePaddingDp = prefs.overlayEdgePaddingDp
                        )
                    }
                )
                TvActionButton(
                    label = if (prefs.showQrCodeOnWikimedia) "✓ QR on Wikimedia" else "QR Disabled",
                    accentColor = if (prefs.showQrCodeOnWikimedia) TvFocusAccent else TvTextSecondary,
                    onClick = {
                        viewModel.updateQrAndVisibility(
                            showPhotographer = prefs.showPhotographerCredit,
                            showLocation = prefs.showLocation,
                            showQrOnWikimedia = !prefs.showQrCodeOnWikimedia,
                            qrColorTheme = prefs.qrColorTheme,
                            qrSizeDp = prefs.qrSizeDp,
                            qrQuietZone = prefs.qrQuietZoneModules,
                            edgePaddingDp = prefs.overlayEdgePaddingDp
                        )
                    }
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(QrColorTheme.entries) { theme ->
                    TvActionButton(
                        label = if (prefs.qrColorTheme == theme) "✓ ${theme.label}" else theme.label,
                        accentColor = if (prefs.qrColorTheme == theme) TvFocusAccent else TvTextSecondary,
                        onClick = {
                            viewModel.updateQrAndVisibility(
                                showPhotographer = prefs.showPhotographerCredit,
                                showLocation = prefs.showLocation,
                                showQrOnWikimedia = prefs.showQrCodeOnWikimedia,
                                qrColorTheme = theme,
                                qrSizeDp = prefs.qrSizeDp,
                                qrQuietZone = prefs.qrQuietZoneModules,
                                edgePaddingDp = prefs.overlayEdgePaddingDp
                            )
                        }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 30, 60, 300).forEach { sec ->
                    val label = if (sec >= 60) "${sec / 60}m Interval" else "${sec}s Interval"
                    TvActionButton(
                        label = if (prefs.slideIntervalSeconds == sec) "✓ $label" else label,
                        accentColor = if (prefs.slideIntervalSeconds == sec) TvFocusAccent else TvTextSecondary,
                        onClick = {
                            viewModel.updateSlideshowMotion(
                                intervalSeconds = sec,
                                enableKenBurns = prefs.enableKenBurnsEffect,
                                enableAmbientBlur = prefs.enableAmbientBlurBackdrop,
                                enableOledShift = prefs.enableOledBurnInShift
                            )
                        }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvActionButton(
                    label = if (prefs.enableKenBurnsEffect) "✓ Ken Burns Pan/Zoom" else "Ken Burns Off",
                    accentColor = if (prefs.enableKenBurnsEffect) TvFocusAccent else TvTextSecondary,
                    onClick = {
                        viewModel.updateSlideshowMotion(
                            intervalSeconds = prefs.slideIntervalSeconds,
                            enableKenBurns = !prefs.enableKenBurnsEffect,
                            enableAmbientBlur = prefs.enableAmbientBlurBackdrop,
                            enableOledShift = prefs.enableOledBurnInShift
                        )
                    }
                )
                TvActionButton(
                    label = if (prefs.enableOledBurnInShift) "✓ OLED Burn-In Shift" else "OLED Shift Off",
                    accentColor = if (prefs.enableOledBurnInShift) TvFocusAccent else TvTextSecondary,
                    onClick = {
                        viewModel.updateSlideshowMotion(
                            intervalSeconds = prefs.slideIntervalSeconds,
                            enableKenBurns = prefs.enableKenBurnsEffect,
                            enableAmbientBlur = prefs.enableAmbientBlurBackdrop,
                            enableOledShift = !prefs.enableOledBurnInShift
                        )
                    }
                )
            }
        }

        // Right: Live Interactive 16:9 TV Screen Simulator
        Column(
            modifier = Modifier
                .weight(0.85f)
                .fillMaxHeight()
                .background(TvSurfaceCard, RoundedCornerShape(14.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Live 16:9 Overlay Anchor Preview",
                color = TvTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "• Text: ${prefs.textAnchor.label}  • QR: ${prefs.qrAnchor.label}\n• Fit: ${prefs.photoDisplayMode.label}",
                color = TvTextSecondary,
                fontSize = 12.sp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0F172A))
                    .border(2.dp, TvFocusAccent, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = "Click Back to wake up TV",
                    color = TvFocusAccent,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .background(Color(0xCC090D16), RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )

                Text(
                    text = "📍 Matterhorn, Zermatt, Switzerland\n📷 Wikimedia Photographer",
                    color = Color(prefs.textColor.argbHex),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(
                            when (prefs.textAnchor) {
                                OverlayAnchor.TOP_LEFT -> Alignment.TopStart
                                OverlayAnchor.TOP_RIGHT -> Alignment.TopEnd
                                OverlayAnchor.BOTTOM_LEFT -> Alignment.BottomStart
                                OverlayAnchor.BOTTOM_RIGHT -> Alignment.BottomEnd
                                OverlayAnchor.CENTER_BOTTOM -> Alignment.BottomCenter
                            }
                        )
                        .background(Color(0xAA090D16), RoundedCornerShape(8.dp))
                        .padding(6.dp)
                )

                if (prefs.showQrCodeOnWikimedia) {
                    Box(
                        modifier = Modifier
                            .align(
                                when (prefs.qrAnchor) {
                                    OverlayAnchor.TOP_LEFT -> Alignment.TopStart
                                    OverlayAnchor.TOP_RIGHT -> Alignment.TopEnd
                                    OverlayAnchor.BOTTOM_LEFT -> Alignment.BottomStart
                                    OverlayAnchor.BOTTOM_RIGHT -> Alignment.BottomEnd
                                    OverlayAnchor.CENTER_BOTTOM -> Alignment.BottomCenter
                                }
                            )
                            .background(Color.White, RoundedCornerShape(6.dp))
                            .padding(5.dp)
                    ) {
                        Text("QR", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Scrollable Setup & Remote Control Guide for Android TV / Google TV devices.
 */
@Composable
private fun TvSetupGuideTab(
    onOpenSystemDreamSettings: () -> Unit,
    onLaunchPreview: () -> Unit
) {
    val remoteScrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    var remoteCardFocused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(TvSurfaceCard, RoundedCornerShape(14.dp))
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Screensaver Setup (Android TV / Google TV)",
                color = TvFocusAccent,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "1. Click 'Open Screensaver Settings' below. If nothing opens, go to your TV's Settings → System (or Device Preferences) → Screen saver / Ambient mode. The exact menu name varies by TV brand.\n" +
                    "2. Select 'TVFrame Photo Screensaver' as your active screensaver.\n" +
                    "3. Set 'When to start' to 5, 10, or 15 minutes of inactivity.\n" +
                    "4. Some Google TV devices hide the screensaver picker. In that case, set TVFrame from a computer via ADB:\n" +
                    "   adb shell settings put secure screensaver_components com.nostr.tvframe/.service.PhotoDreamService",
                color = TvTextPrimary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvActionButton(
                    label = "⚙ Open Screensaver Settings",
                    accentColor = TvFocusAccent,
                    onClick = onOpenSystemDreamSettings
                )
                TvActionButton(
                    label = "▶ Test Interactive Screensaver Now",
                    accentColor = TvZapGold,
                    onClick = onLaunchPreview
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .onFocusChanged { remoteCardFocused = it.isFocused || it.hasFocus }
                .border(
                    width = if (remoteCardFocused) 2.dp else 0.dp,
                    color = if (remoteCardFocused) TvFocusAccent else Color.Transparent,
                    shape = RoundedCornerShape(14.dp)
                )
                .background(TvSurfaceCard, RoundedCornerShape(14.dp))
                .dpadScrollKeys(remoteScrollState, scope)
                .focusable()
                .padding(18.dp)
                .verticalScroll(remoteScrollState),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Interactive Remote Controls During Screensaver",
                color = TvZapGold,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "While the screensaver or slideshow is running, your TV remote stays interactive:\n\n" +
                    "• ◀ / ▶ (D-Pad Left / Right): Skip to Previous or Next photo immediately.\n" +
                    "• ● / ▲ (D-Pad Center / Up): Add or remove the current photo from Favorites ♥.\n" +
                    "• ▼ (D-Pad Down / Info): Toggle the Photographer/Location & QR overlay on or off.\n" +
                    "• ↩ BACK Button: Wakes up the TV / exits the screensaver immediately.\n\n" +
                    "Whenever you press a D-Pad button to skip photos or favorite an item, an on-screen reminder ('Click Back to wake up TV') appears at the top of the screen.",
                color = TvTextPrimary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}

/**
 * About & Nostr screen featuring Primal (`primal.net/s`), full NPUB, Privacy summary,
 * and flavor-specific secondary QR (Google Play Store in the Play build, Lightning Zap in GitHub).
 */
@Composable
private fun AboutMeNostrZapsTab() {
    val context = LocalContext.current
    val aboutCopy = remember(context) { FlavorAboutConfig.copy(context) }
    val npub = stringResource(R.string.nostr_npub)
    val primalUrl = stringResource(R.string.nostr_primal_url)
    val primalDisplay = stringResource(R.string.nostr_primal_display)

    val primalQrBitmap = remember(primalUrl) {
        QrCodeGenerator.generateQrBitmap(
            content = primalUrl,
            sizePx = 360,
            quietZoneModules = 2,
            foregroundColorArgb = 0xFFFFFFFF.toInt(),
            backgroundColorArgb = 0xFF0F172A.toInt()
        )
    }

    val secondaryQr = aboutCopy.secondaryQr
    val secondaryQrBitmap = remember(secondaryQr) {
        secondaryQr?.let { qr ->
            QrCodeGenerator.generateQrBitmap(
                content = qr.qrContent,
                sizePx = 360,
                quietZoneModules = 2,
                foregroundColorArgb = qr.foregroundColorArgb,
                backgroundColorArgb = 0xFF0F172A.toInt()
            )
        }
    }

    val infoScrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    var infoColumnFocused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(TvSurfaceCard, RoundedCornerShape(16.dp))
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Column: Bio, Nostr Profile, NPUB, Privacy, and Version Info (D-Pad scrollable)
        Column(
            modifier = Modifier
                .weight(1.25f)
                .fillMaxHeight()
                .onFocusChanged { infoColumnFocused = it.isFocused || it.hasFocus }
                .border(
                    width = if (infoColumnFocused) 2.dp else 0.dp,
                    color = if (infoColumnFocused) TvFocusAccent else Color.Transparent,
                    shape = RoundedCornerShape(12.dp)
                )
                .dpadScrollKeys(infoScrollState, scope)
                .focusable()
                .padding(if (infoColumnFocused) 8.dp else 2.dp)
                .verticalScroll(infoScrollState),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = aboutCopy.headline,
                color = Color(aboutCopy.headlineAccentHex),
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Text(
                text = aboutCopy.introText,
                color = TvTextPrimary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF090D16), RoundedCornerShape(10.dp))
                    .border(1.dp, TvFocusAccent, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "🌐 Nostr Profile on Primal:  $primalDisplay  ($primalUrl)",
                    color = TvFocusAccent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                if (!aboutCopy.extraProfileLabel.isNullOrBlank() && !aboutCopy.extraProfileValue.isNullOrBlank()) {
                    Text(
                        text = "${aboutCopy.extraProfileLabel}  ${aboutCopy.extraProfileValue}",
                        color = TvZapGold,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "🔑 Nostr Public Key (NPUB):",
                    color = TvTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = npub,
                    color = TvTextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }

            // Privacy summary (full policy: PRIVACY.md in the repo / the Play Store listing)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A), RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "🔒 Privacy",
                    color = TvTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "No accounts, ads, analytics or tracking. Your settings, photos and SMB login stay on this TV. " +
                        "TVFrame only talks to Wikimedia Commons (to get photos) and to your own network share.",
                    color = TvTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Text(
                    text = aboutCopy.privacyPolicyNote,
                    color = TvTextSecondary,
                    fontSize = 11.sp
                )
            }

            // Version & Technical Build Metadata Box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A), RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ℹ Version: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    color = TvTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Package: ${BuildConfig.APPLICATION_ID} • Android TV 11+ (API 30+)",
                    color = TvTextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        // Right Column: Side-by-Side QR Codes (Nostr on Primal + Play Store or Lightning Zap)
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (primalQrBitmap != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(Color(0xFF090D16), RoundedCornerShape(12.dp))
                        .border(2.dp, TvFocusAccent, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Image(
                        bitmap = primalQrBitmap,
                        contentDescription = "Scan to Follow or Message on Nostr",
                        modifier = Modifier.size(140.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Follow on Nostr",
                        color = TvFocusAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = primalDisplay,
                        color = TvTextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            if (secondaryQr != null && secondaryQrBitmap != null) {
                val accent = Color(secondaryQr.accentColorHex)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(Color(0xFF090D16), RoundedCornerShape(12.dp))
                        .border(2.dp, accent, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Image(
                        bitmap = secondaryQrBitmap,
                        contentDescription = secondaryQr.contentDescription,
                        modifier = Modifier.size(140.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = secondaryQr.title,
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = secondaryQr.subtitle,
                        color = TvTextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

/**
 * Photo Grid Card used in both Gallery & Filters and Favorites.
 * Includes direct on-card buttons for Favorite (♥) and Delete (🗑), plus resolution badge.
 */
@Composable
private fun PhotoGridCard(
    photo: PhotoItem,
    isSelected: Boolean,
    onPrimaryClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDeletePhoto: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .tvFocusableCard(cornerRadiusDp = 10)
            .clip(RoundedCornerShape(10.dp))
            // Favorites keep their normal place in the Gallery; a coral outline and the ♥ badge
            // mark them.
            .then(
                if (photo.isFavorite) Modifier.border(2.dp, TvFavoriteCoral, RoundedCornerShape(10.dp))
                else Modifier
            )
            .clickable { onPrimaryClick() }
    ) {
        AsyncImage(
            model = photo.resolveDisplayModel(),
            contentDescription = photo.locationName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Top badge row showing Source/Resolution + Favorite (♥) + Delete (🗑)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val resLabel = if (photo.width >= 3840) "4K" else if (photo.width >= 2560) "2K" else "HD"
            val badgeText = when (photo.sourceType) {
                PhotoSourceType.WIKIMEDIA -> "WIKI • $resLabel"
                PhotoSourceType.USB -> "USB"
                PhotoSourceType.SMB -> "SMB"
            }
            Text(
                text = if (isSelected) "✓ SELECTED" else badgeText,
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(
                        if (isSelected) TvFocusAccent else Color(0xCC090D16),
                        RoundedCornerShape(5.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CardIconButton(
                    text = if (photo.isFavorite) "♥" else "♡",
                    textColor = if (photo.isFavorite) TvFavoriteCoral else Color.White,
                    background = Color(0xCC090D16),
                    contentDescription = if (photo.isFavorite) "Remove from favorites" else "Add to favorites",
                    onClick = onToggleFavorite
                )
                CardIconButton(
                    text = "🗑",
                    textColor = Color.White,
                    background = Color(0xCC7F1D1D),
                    contentDescription = "Delete photo",
                    onClick = onDeletePhoto
                )
            }
        }

        // Bottom caption showing Location + Photographer only
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color(0xCC090D16))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = photo.locationName.ifBlank { "Wikimedia Commons" },
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (photo.licenseShortName.isNotBlank()) {
                    "${photo.photographerName} · ${photo.licenseShortName}"
                } else {
                    photo.photographerName
                },
                color = TvTextSecondary,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Always-visible sync status: what is happening right now ("Downloading 12 of 30"), the result
 * of the last run (including "no new photos" and errors), and when the next automatic sync runs.
 */
@Composable
private fun SyncStatusCard(status: SyncStatus, scheduleLine: String) {
    val (icon, color) = when (status.phase) {
        SyncPhase.IDLE -> "⟳" to TvTextSecondary
        SyncPhase.SEARCHING, SyncPhase.SCANNING_LOCAL, SyncPhase.DOWNLOADING -> "⏳" to TvFocusAccent
        SyncPhase.DONE -> (if (status.newPhotos > 0) "✓" else "ℹ") to TvTextPrimary
        SyncPhase.ERROR -> "⚠" to TvFavoriteCoral
    }
    val headline = when {
        status.phase == SyncPhase.IDLE && status.message.isBlank() -> "Ready. Press ⟳ Sync to download photos."
        status.isRunning && status.queryLabel.isNotBlank() -> "${status.message}  ·  ${status.queryLabel}"
        else -> status.message
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(TvSurfaceCard, RoundedCornerShape(8.dp))
            .border(
                1.dp,
                if (status.phase == SyncPhase.ERROR) TvFavoriteCoral else Color(0xFF334155),
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = "$icon  $headline",
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (status.phase == SyncPhase.DOWNLOADING && status.progressTotal > 0) {
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { status.progressDone.toFloat() / status.progressTotal.toFloat() },
                color = TvFocusAccent,
                trackColor = Color(0xFF334155),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
            )
        } else if (status.isRunning) {
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                color = TvFocusAccent,
                trackColor = Color(0xFF334155),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
            )
        }
        if (scheduleLine.isNotBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = scheduleLine,
                color = TvTextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TvActionButton(
    label: String,
    accentColor: Color = TvTextPrimary,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .tvFocusableCard(cornerRadiusDp = 8)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = accentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * Small ♥ / 🗑 button on a photo card. When it has remote focus it gets a thick white outline
 * and grows slightly, so it's clear which button Select will press.
 */
@Composable
private fun CardIconButton(
    text: String,
    textColor: Color,
    background: Color,
    contentDescription: String,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(6.dp)
    Text(
        text = text,
        color = textColor,
        fontSize = if (isFocused) 15.sp else 13.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .border(
                width = if (isFocused) 2.dp else 0.dp,
                color = if (isFocused) Color.White else Color.Transparent,
                shape = shape
            )
            .background(if (isFocused) TvFocusAccent.copy(alpha = 0.85f) else background, shape)
            .semantics { this.contentDescription = contentDescription }
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

private data class ConfirmAction(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val onConfirm: () -> Unit
)

/**
 * D-Pad confirmation modal for destructive bulk actions (Clear Non-Favorites, Delete All
 * Favorites, Reset Seen History). Uses a real Dialog window so D-Pad focus cannot escape behind
 * the modal, and defaults focus to Cancel so an accidental double-press won't wipe data.
 */
@Composable
private fun TvConfirmDialog(
    action: ConfirmAction,
    onDismiss: () -> Unit
) {
    val cancelFocusRequester = remember { FocusRequester() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LaunchedEffect(action) {
            runCatching { cancelFocusRequester.requestFocus() }
        }

        Column(
            modifier = Modifier
                .widthIn(min = 380.dp, max = 560.dp)
                .background(TvSurfaceCard, RoundedCornerShape(16.dp))
                .border(2.dp, TvFavoriteCoral, RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = action.title,
                color = TvTextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = action.message,
                color = TvTextSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
            ) {
                TvActionButton(
                    label = "Cancel",
                    accentColor = TvTextPrimary,
                    modifier = Modifier.focusRequester(cancelFocusRequester),
                    onClick = onDismiss
                )
                TvActionButton(
                    label = action.confirmLabel,
                    accentColor = TvFavoriteCoral,
                    onClick = {
                        onDismiss()
                        action.onConfirm()
                    }
                )
            }
        }
    }
}

/**
 * Lets D-Pad Up/Down scroll a focusable read-only text column on Android TV when it overflows.
 * At the top or bottom edge, the event is left unconsumed so focus moves back to the tabs or neighbor.
 */
private fun Modifier.dpadScrollKeys(
    scrollState: ScrollState,
    scope: kotlinx.coroutines.CoroutineScope,
    stepPx: Int = 140
): Modifier = onKeyEvent { event ->
    if (event.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onKeyEvent false
    when (event.nativeKeyEvent.keyCode) {
        KeyEvent.KEYCODE_DPAD_DOWN -> {
            if (scrollState.value < scrollState.maxValue) {
                scope.launch {
                    scrollState.animateScrollTo((scrollState.value + stepPx).coerceAtMost(scrollState.maxValue))
                }
                true
            } else {
                false
            }
        }
        KeyEvent.KEYCODE_DPAD_UP -> {
            if (scrollState.value > 0) {
                scope.launch {
                    scrollState.animateScrollTo((scrollState.value - stepPx).coerceAtLeast(0))
                }
                true
            } else {
                false
            }
        }
        else -> false
    }
}

