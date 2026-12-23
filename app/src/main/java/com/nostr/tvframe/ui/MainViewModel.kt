package com.nostr.tvframe.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nostr.tvframe.TVFrameApp
import com.nostr.tvframe.data.local.SmbCredentials
import com.nostr.tvframe.data.safety.FlavorSafeSearch
import com.nostr.tvframe.data.safety.SafeSearchPolicy
import com.nostr.tvframe.data.storage.UsbVolumeInfo
import com.nostr.tvframe.data.sync.SyncStatus
import com.nostr.tvframe.data.sync.SyncTrigger
import com.nostr.tvframe.data.worker.PrefetchWorker
import com.nostr.tvframe.domain.model.FontFamilyOption
import com.nostr.tvframe.domain.model.OrientationFilter
import com.nostr.tvframe.domain.model.OverlayAnchor
import com.nostr.tvframe.domain.model.PhotoDisplayMode
import com.nostr.tvframe.domain.model.PhotoItem
import com.nostr.tvframe.domain.model.QrColorTheme
import com.nostr.tvframe.domain.model.ResolutionFloor
import com.nostr.tvframe.domain.model.ScreensaverMode
import com.nostr.tvframe.domain.model.SmbAuthMode
import com.nostr.tvframe.domain.model.TextColorPreset
import com.nostr.tvframe.domain.model.TextContrastMode
import com.nostr.tvframe.domain.model.TextScaleOption
import android.text.format.DateUtils
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.nostr.tvframe.domain.model.UiScaleOption
import com.nostr.tvframe.domain.model.UserPreferences
import com.nostr.tvframe.domain.model.WikimediaCategoryFilter
import com.nostr.tvframe.util.StoreFlavor
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Shared ViewModel driving the Android TV Leanback Compose UI, UI scale control,
 * full-screen & 4K filters, Gallery & Favorites deletion, USB/SMB management, and Overlay Studio.
 */
class MainViewModel : ViewModel() {

    private val app = TVFrameApp.instance
    private val repository = app.photoRepository
    private val prefsRepo = app.preferencesRepository
    private val usbSource = app.usbStorageDataSource
    private val smbSource = app.smbNetworkDataSource
    private val smbCredentialStore = app.smbCredentialStore
    private val cacheManager = app.smartCacheManager

    val userPreferences: StateFlow<UserPreferences> = prefsRepo.userPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val activePlaylist: StateFlow<List<PhotoItem>> = repository.activePlaylistFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoritePhotos: StateFlow<List<PhotoItem>> = repository.favoritePhotosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val usbBannerMessage: StateFlow<String?> = usbSource.statusBannerMessage

    private val syncTracker = app.syncStatusTracker

    /** Live sync state: phase, "Downloading X of N" progress and the result message. */
    val syncStatus: StateFlow<SyncStatus> = syncTracker.status

    val isRefreshing: StateFlow<Boolean> = syncTracker.status
        .map { it.isRunning }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /**
     * One line with the persisted last sync (time, trigger, result) and roughly when the
     * background worker will run next, e.g.
     * "Last sync 14:32 (manual), 12 new · Next automatic sync around 20:32".
     */
    val syncScheduleLine: StateFlow<String> = combine(
        syncTracker.lastSync,
        WorkManager.getInstance(app).getWorkInfosForUniqueWorkFlow(PrefetchWorker.WORK_NAME)
    ) { last, workInfos ->
        val lastPart = if (last == null) {
            "No sync yet"
        } else {
            val result = if (last.isError) "failed" else "${last.newPhotos} new"
            "Last sync ${formatTime(last.finishedAtEpochMs)} (${last.trigger.label}), $result"
        }
        val info = workInfos.firstOrNull()
        val nextPart = when {
            info == null -> "Automatic sync not scheduled"
            info.state == WorkInfo.State.RUNNING -> "Automatic sync running now"
            info.nextScheduleTimeMillis in 1 until Long.MAX_VALUE ->
                "Next automatic sync around ${formatTime(info.nextScheduleTimeMillis)} (needs internet)"
            else -> "Automatic sync every 6 hours"
        }
        "$lastPart · $nextPart"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private var syncJob: Job? = null

    /** What "Sync New" will download, e.g. "Landscapes" or "“Swiss Alps”". */
    val activeQueryLabel: StateFlow<String> = prefsRepo.userPreferencesFlow
        .map { repository.describeActiveQuery(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _detectedUsbVolumes = MutableStateFlow<List<UsbVolumeInfo>>(emptyList())
    val detectedUsbVolumes: StateFlow<List<UsbVolumeInfo>> = _detectedUsbVolumes.asStateFlow()

    private val _cacheUsageMb = MutableStateFlow(0L)
    val cacheUsageMb: StateFlow<Long> = _cacheUsageMb.asStateFlow()

    // Multi-selection set for Gallery bulk deletion
    private val _selectedGalleryIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedGalleryIds: StateFlow<Set<String>> = _selectedGalleryIds.asStateFlow()

    // Multi-selection set for Favorites bulk deletion
    private val _selectedFavoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedFavoriteIds: StateFlow<Set<String>> = _selectedFavoriteIds.asStateFlow()

    init {
        refreshUsbAndCacheMetrics()
        viewModelScope.launch {
            if (repository.isAutoSyncDue()) refreshSources(SyncTrigger.APP_START)
        }
    }

    fun updateUiScale(uiScale: UiScaleOption) {
        viewModelScope.launch {
            prefsRepo.updateUiScale(uiScale)
        }
    }

    fun cycleUiScale() {
        val entries = UiScaleOption.entries
        val current = userPreferences.value.uiScale
        val next = entries[(entries.indexOf(current) + 1) % entries.size]
        updateUiScale(next)
    }

    fun updatePhotoDisplayMode(displayMode: PhotoDisplayMode) {
        viewModelScope.launch {
            prefsRepo.updatePhotoDisplayMode(displayMode)
        }
    }

    /**
     * Starts a sync. A manual tap while a sync is already running is ignored (the status line
     * already shows progress); a filter change cancels the running UI sync and starts over with
     * the new filter. The result is shown in the Gallery status card, not as a toast.
     */
    fun refreshSources(trigger: SyncTrigger = SyncTrigger.MANUAL) {
        if (trigger == SyncTrigger.MANUAL && syncStatus.value.isRunning) return
        if (trigger == SyncTrigger.FILTER_CHANGE) syncJob?.cancel()
        syncJob = viewModelScope.launch {
            repository.refreshEnabledSources(trigger)
            refreshUsbAndCacheMetrics()
        }
    }

    private fun formatTime(epochMs: Long): String {
        val flags = if (DateUtils.isToday(epochMs)) {
            DateUtils.FORMAT_SHOW_TIME
        } else {
            DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
        }
        return DateUtils.formatDateTime(app, epochMs, flags)
    }

    fun refreshUsbAndCacheMetrics() {
        viewModelScope.launch {
            _detectedUsbVolumes.value = usbSource.detectMountedUsbVolumes()
            _cacheUsageMb.value = cacheManager.calculateCurrentCacheUsageMb()
        }
    }

    fun hasAllFilesAccess(): Boolean = usbSource.hasAllFilesAccessPermission()

    /** False in the Play build, which doesn't declare All Files Access. */
    val canRequestAllFilesAccess: Boolean = StoreFlavor.allowAllFilesAccess

    /**
     * Turns a category on or off (several can be selected; a sync mixes them). This doesn't
     * start a download by itself, so you can change several things and then press Sync once.
     */
    fun toggleCategory(category: WikimediaCategoryFilter) {
        viewModelScope.launch {
            val before = prefsRepo.userPreferencesFlow.first()
            val after = prefsRepo.toggleCategory(category)
            if (after == before.activeCategories) {
                _statusToast.value = "Keep at least one category selected."
                return@launch
            }
            showApplyHint()
        }
    }

    fun submitCustomSearch(text: String) {
        if (!StoreFlavor.allowCustomSearch) return
        // Play build: adult words are refused before anything is saved or sent.
        if (!FlavorSafeSearch.policy.isQueryAllowed(text)) {
            _statusToast.value = SafeSearchPolicy.BLOCKED_QUERY_MESSAGE
            return
        }
        viewModelScope.launch {
            prefsRepo.updateWikimediaFilter(customQuery = text.trim())
            prefsRepo.ensureCategorySelected(WikimediaCategoryFilter.CUSTOM_QUERY)
            refreshSources(SyncTrigger.FILTER_CHANGE)
        }
    }

    val seenCount: StateFlow<Int> = repository.seenCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun resetSeenHistory() {
        viewModelScope.launch {
            repository.resetSeenHistory()
            _statusToast.value = "Seen history cleared. The next sync can bring back photos you've had before."
        }
    }

    private fun showApplyHint() {
        val count = userPreferences.value.photosPerSync
        app.syncStatusTracker.hint("Selection changed. Press ⟳ Sync $count New to download photos for it.")
    }

    /** Remembered until changed; doesn't start a sync by itself. */
    fun updatePhotosPerSync(count: Int) {
        viewModelScope.launch { prefsRepo.updatePhotosPerSync(count) }
    }

    fun updatePhotoFilters(
        orientation: OrientationFilter? = null,
        resolutionFloor: ResolutionFloor? = null
    ) {
        viewModelScope.launch {
            prefsRepo.updateWikimediaFilter(orientation = orientation, resolutionFloor = resolutionFloor)
            showApplyHint()
        }
    }

    fun togglePhotoFavorite(photo: PhotoItem) {
        viewModelScope.launch {
            repository.toggleFavorite(photo.id)
        }
    }

    fun markPhotoViewed(photo: PhotoItem) {
        viewModelScope.launch {
            repository.markPhotoViewed(photo.id)
        }
    }

    // Gallery Photo Deletion (Single, Multi-Select, and Clear All Non-Favorites)
    fun deleteSinglePhoto(photoId: String) {
        viewModelScope.launch {
            repository.deletePhotosFromGallery(listOf(photoId))
            _selectedGalleryIds.value = _selectedGalleryIds.value - photoId
            _selectedFavoriteIds.value = _selectedFavoriteIds.value - photoId
            _statusToast.value = "Deleted photo from TVFrame."
            refreshUsbAndCacheMetrics()
        }
    }

    fun toggleGallerySelection(photoId: String) {
        val current = _selectedGalleryIds.value.toMutableSet()
        if (!current.add(photoId)) {
            current.remove(photoId)
        }
        _selectedGalleryIds.value = current
    }

    fun selectAllGalleryPhotos() {
        _selectedGalleryIds.value = activePlaylist.value.map { it.id }.toSet()
    }

    fun clearGallerySelection() {
        _selectedGalleryIds.value = emptySet()
    }

    fun deleteSelectedGalleryPhotos() {
        viewModelScope.launch {
            val ids = _selectedGalleryIds.value.toList()
            repository.deletePhotosFromGallery(ids)
            _selectedGalleryIds.value = emptySet()
            _statusToast.value = "Deleted ${ids.size} photo(s) from Gallery."
            refreshUsbAndCacheMetrics()
        }
    }

    /**
     * Removes every non-favorite photo and does nothing else: no sync starts. A sync started from
     * the app that is still running is cancelled first, so it can't refill the gallery right after
     * the clear. New photos only come from the Sync button or the 6-hourly automatic sync.
     */
    fun deleteAllNonFavoriteGalleryPhotos() {
        viewModelScope.launch {
            syncJob?.cancel()
            syncJob?.join()
            val removed = repository.deleteAllNonFavoritePhotos()
            _selectedGalleryIds.value = emptySet()
            refreshUsbAndCacheMetrics()
            val count = userPreferences.value.photosPerSync
            syncTracker.hint(
                "Cleared $removed photo${if (removed == 1) "" else "s"}. Favorites were kept. " +
                    "Press ⟳ Sync $count New to get new photos."
            )
        }
    }

    // Favorites Multi-Select & Bulk Delete
    fun toggleFavoriteSelection(photoId: String) {
        val current = _selectedFavoriteIds.value.toMutableSet()
        if (!current.add(photoId)) {
            current.remove(photoId)
        }
        _selectedFavoriteIds.value = current
    }

    fun selectAllFavorites() {
        _selectedFavoriteIds.value = favoritePhotos.value.map { it.id }.toSet()
    }

    fun clearFavoriteSelection() {
        _selectedFavoriteIds.value = emptySet()
    }

    fun deleteSelectedFavorites(deleteFromDiskToo: Boolean) {
        viewModelScope.launch {
            val ids = _selectedFavoriteIds.value.toList()
            repository.deleteSelectedFavorites(ids, deleteFromDiskToo)
            _selectedFavoriteIds.value = emptySet()
            _statusToast.value = if (deleteFromDiskToo) {
                "Deleted ${ids.size} favorite photo(s) from disk."
            } else {
                "Unfavorited ${ids.size} photo(s)."
            }
            refreshUsbAndCacheMetrics()
        }
    }

    fun deleteAllFavorites(deleteFromDiskToo: Boolean) {
        viewModelScope.launch {
            repository.deleteAllFavorites(deleteFromDiskToo)
            _selectedFavoriteIds.value = emptySet()
            _statusToast.value = "Cleared all Favorites."
            refreshUsbAndCacheMetrics()
        }
    }

    // Overlay & Motion Customization
    fun updateAnchors(textAnchor: OverlayAnchor, qrAnchor: OverlayAnchor) {
        viewModelScope.launch {
            prefsRepo.updateOverlayAnchors(textAnchor, qrAnchor)
        }
    }

    fun updateTypography(
        fontFamily: FontFamilyOption,
        textScale: TextScaleOption,
        textColor: TextColorPreset,
        contrastMode: TextContrastMode
    ) {
        viewModelScope.launch {
            prefsRepo.updateTypography(fontFamily, textScale, textColor, contrastMode)
        }
    }

    fun updateQrAndVisibility(
        showPhotographer: Boolean,
        showLocation: Boolean,
        showQrOnWikimedia: Boolean,
        qrColorTheme: QrColorTheme,
        qrSizeDp: Int,
        qrQuietZone: Int,
        edgePaddingDp: Int
    ) {
        viewModelScope.launch {
            prefsRepo.updateQrAndVisibility(
                showPhotographer = showPhotographer,
                showLocation = showLocation,
                showQrOnWikimedia = showQrOnWikimedia,
                qrColorTheme = qrColorTheme,
                qrSizeDp = qrSizeDp,
                qrQuietZone = qrQuietZone,
                edgePaddingDp = edgePaddingDp
            )
        }
    }

    fun updateSlideshowMotion(
        intervalSeconds: Int,
        enableKenBurns: Boolean,
        enableAmbientBlur: Boolean,
        enableOledShift: Boolean
    ) {
        viewModelScope.launch {
            prefsRepo.updateSlideshowMotion(
                intervalSeconds = intervalSeconds,
                enableKenBurns = enableKenBurns,
                enableAmbientBlur = enableAmbientBlur,
                enableOledShift = enableOledShift
            )
        }
    }

    fun updateSourceToggles(
        enableWikimedia: Boolean? = null,
        enableUsb: Boolean? = null,
        enableSmb: Boolean? = null
    ) {
        viewModelScope.launch {
            prefsRepo.updateSources(enableWikimedia, enableUsb, enableSmb)
            // Only a source being switched on has anything new to fetch.
            if (enableWikimedia == true || enableUsb == true || enableSmb == true) {
                refreshSources(SyncTrigger.FILTER_CHANGE)
            }
        }
    }

    fun updateScreensaverMode(mode: ScreensaverMode) {
        viewModelScope.launch { prefsRepo.updateScreensaverMode(mode) }
    }

    // USB Configuration
    fun selectUsbVolumePath(path: String, useForCache: Boolean, quotaMb: Int) {
        viewModelScope.launch {
            prefsRepo.updateUsbConfiguration(
                directoryPath = path,
                useUsbForCache = useForCache,
                enableUsbSource = true,
                cacheQuotaMb = quotaMb
            )
            _statusToast.value = "Selected USB path: $path"
            refreshSources(SyncTrigger.FILTER_CHANGE)
        }
    }

    fun onUsbSafTreeSelected(uriString: String) {
        viewModelScope.launch {
            prefsRepo.updateUsbConfiguration(
                treeUriString = uriString,
                enableUsbSource = true
            )
            _statusToast.value = "Granted USB folder access via Android TV SAF."
            refreshSources(SyncTrigger.FILTER_CHANGE)
        }
    }

    fun onUsbSafPickerUnavailable() {
        _statusToast.value = if (canRequestAllFilesAccess) {
            "This TV doesn't include Android's folder picker. Use 'Grant All-Files Access' to read any USB folder, or connect a Network Share (SMB)."
        } else {
            "This TV doesn't include Android's folder picker. Put photos in Android/data/${app.packageName}/files on your USB drive, or connect a Network Share (SMB)."
        }
    }

    fun showNotice(message: String) {
        _statusToast.value = message
    }

    fun updateCacheQuota(quotaMb: Int, useUsbForCache: Boolean) {
        viewModelScope.launch {
            prefsRepo.updateUsbConfiguration(
                useUsbForCache = useUsbForCache,
                cacheQuotaMb = quotaMb
            )
            cacheManager.enforceStorageQuota()
            refreshUsbAndCacheMetrics()
        }
    }

    // SMB / NAS Configuration
    suspend fun loadSavedSmbCredentials(): SmbCredentials = smbCredentialStore.getCredentialsAsync()

    fun saveAndTestSmbShare(
        hostIp: String,
        shareAndPath: String,
        authMode: SmbAuthMode,
        domain: String,
        username: String,
        password: String
    ) {
        viewModelScope.launch {
            if (authMode == SmbAuthMode.USER_PASSWORD) {
                val saved = smbCredentialStore.saveCredentialsAsync(domain, username, password)
                if (!saved) {
                    _statusToast.value = "Could not store encrypted SMB login on this TV's keystore."
                    return@launch
                }
            }
            prefsRepo.updateSmbConfiguration(
                hostIp = hostIp,
                shareAndPath = shareAndPath,
                authMode = authMode,
                enableSmbSource = true
            )
            _statusToast.value = "Testing SMB connection to smb://$hostIp/$shareAndPath…"
            val testResult = smbSource.testSmbConnection(hostIp, shareAndPath, authMode)
            testResult.onSuccess { count ->
                _statusToast.value = "SMB Connected! Found $count photos in root. Syncing…"
                refreshSources(SyncTrigger.FILTER_CHANGE)
            }.onFailure { err ->
                _statusToast.value = "SMB Error: ${err.localizedMessage ?: "Check IP, Share name, or credentials"}"
            }
        }
    }

    /**
     * Dismiss button on the banner. The banner shows either a status message or a USB
     * plug/unplug message, so clear whichever one is showing (the status message first).
     */
    fun dismissToast() {
        if (_statusToast.value != null) {
            _statusToast.value = null
        } else {
            usbSource.clearStatusBanner()
        }
    }
}
