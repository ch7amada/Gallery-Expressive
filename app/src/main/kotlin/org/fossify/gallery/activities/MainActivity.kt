package org.fossify.gallery.activities

import android.content.ClipData
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.provider.MediaStore
import android.provider.MediaStore.Images
import android.provider.MediaStore.Video
import android.view.View
import android.view.ViewGroup
import android.widget.RelativeLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.fossify.commons.dialogs.CreateNewFolderDialog
import org.fossify.commons.dialogs.FilePickerDialog
import org.fossify.commons.dialogs.RadioGroupDialog
import org.fossify.commons.extensions.appLaunched
import org.fossify.commons.extensions.appLockManager
import org.fossify.commons.extensions.areSystemAnimationsEnabled
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.checkWhatsNew
import org.fossify.commons.extensions.deleteFiles
import org.fossify.commons.extensions.ensureBasePadding
import org.fossify.commons.extensions.getDoesFilePathExist
import org.fossify.commons.extensions.getFileCount
import org.fossify.commons.extensions.getFilePublicUri
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.commons.extensions.getLatestMediaByDateId
import org.fossify.commons.extensions.getLatestMediaId
import org.fossify.commons.extensions.getMimeType
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperSize
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.getStorageDirectories
import org.fossify.commons.extensions.getTimeFormat
import org.fossify.commons.extensions.handleHiddenFolderPasswordProtection
import org.fossify.commons.extensions.handleLockedFolderOpening
import org.fossify.commons.extensions.hasAllPermissions
import org.fossify.commons.extensions.hasOTGConnected
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.extensions.hideKeyboard
import org.fossify.commons.extensions.internalStoragePath
import org.fossify.commons.extensions.isExternalStorageManager
import org.fossify.commons.extensions.isGif
import org.fossify.commons.extensions.isGone
import org.fossify.commons.extensions.isImageFast
import org.fossify.commons.extensions.isMediaFile
import org.fossify.commons.extensions.isPathOnOTG
import org.fossify.commons.extensions.isDynamicTheme
import org.fossify.commons.extensions.isRawFast
import org.fossify.commons.extensions.isSvg
import org.fossify.commons.extensions.isVideoFast
import org.fossify.commons.extensions.launchMoreAppsFromUsIntent
import org.fossify.commons.extensions.recycleBinPath
import org.fossify.commons.extensions.sdCardPath
import org.fossify.commons.extensions.showErrorToast
import org.fossify.commons.extensions.toFileDirItem
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.underlineText
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.DAY_SECONDS
import org.fossify.commons.helpers.FAVORITES
import org.fossify.commons.helpers.IS_FROM_GALLERY
import org.fossify.commons.helpers.PERMISSION_READ_STORAGE
import org.fossify.commons.helpers.SORT_BY_DATE_MODIFIED
import org.fossify.commons.helpers.SORT_BY_DATE_TAKEN
import org.fossify.commons.helpers.SORT_BY_SIZE
import org.fossify.commons.helpers.SORT_USE_NUMERIC_VALUE
import org.fossify.commons.helpers.VIEW_TYPE_GRID
import org.fossify.commons.helpers.VIEW_TYPE_LIST
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.helpers.isRPlus
import org.fossify.commons.models.FileDirItem
import org.fossify.commons.models.RadioItem
import org.fossify.commons.models.Release
import org.fossify.commons.views.MyGridLayoutManager
import org.fossify.commons.views.MyRecyclerView
import org.fossify.gallery.BuildConfig
import org.fossify.gallery.R
import org.fossify.gallery.adapters.DirectoryAdapter
import org.fossify.gallery.adapters.MediaAdapter
import org.fossify.gallery.asynctasks.GetMediaAsynctask
import org.fossify.gallery.databases.GalleryDatabase
import org.fossify.gallery.dialogs.ChangeSortingDialog
import org.fossify.gallery.dialogs.ChangeViewTypeDialog
import org.fossify.gallery.dialogs.FilterMediaDialog
import org.fossify.gallery.dialogs.GrantAllFilesDialog
import org.fossify.gallery.extensions.addTempFolderIfNeeded
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.createDirectoryFromMedia
import org.fossify.gallery.extensions.directoryDB
import org.fossify.gallery.extensions.getCachedDirectories
import org.fossify.gallery.extensions.getCachedMedia
import org.fossify.gallery.extensions.getDirectorySortingValue
import org.fossify.gallery.extensions.getDirsToShow
import org.fossify.gallery.extensions.getDistinctPath
import org.fossify.gallery.extensions.getFavoritePaths
import org.fossify.gallery.extensions.getNoMediaFoldersSync
import org.fossify.gallery.extensions.getOTGFolderChildrenNames
import org.fossify.gallery.extensions.getSortedDirectories
import org.fossify.gallery.extensions.handleExcludedFolderPasswordProtection
import org.fossify.gallery.extensions.handleMediaManagementPrompt
import org.fossify.gallery.extensions.isDownloadsFolder
import org.fossify.gallery.extensions.launchAbout
import org.fossify.gallery.extensions.launchCamera
import org.fossify.gallery.extensions.launchGesturePlayer
import org.fossify.gallery.extensions.launchSettings
import org.fossify.gallery.extensions.mediaDB
import org.fossify.gallery.extensions.movePathsInRecycleBin
import org.fossify.gallery.extensions.movePinnedDirectoriesToFront
import org.fossify.gallery.extensions.openPath
import org.fossify.gallery.extensions.openRecycleBin
import org.fossify.gallery.extensions.removeInvalidDBDirectories
import org.fossify.gallery.extensions.storeDirectoryItems
import org.fossify.gallery.extensions.tryDeleteFileDirItem
import org.fossify.gallery.extensions.updateDBDirectory
import org.fossify.gallery.extensions.updateWidgets
import org.fossify.gallery.helpers.DIRECTORY
import org.fossify.gallery.helpers.GET_ANY_INTENT
import org.fossify.gallery.helpers.GET_IMAGE_INTENT
import org.fossify.gallery.helpers.GridSpacingItemDecoration
import org.fossify.gallery.helpers.PATH
import org.fossify.gallery.helpers.GET_VIDEO_INTENT
import org.fossify.gallery.helpers.GROUP_BY_DATE_TAKEN_DAILY
import org.fossify.gallery.helpers.GROUP_BY_DATE_TAKEN_MONTHLY
import org.fossify.gallery.helpers.GROUP_BY_LAST_MODIFIED_DAILY
import org.fossify.gallery.helpers.GROUP_BY_LAST_MODIFIED_MONTHLY
import org.fossify.gallery.helpers.GROUP_DESCENDING
import org.fossify.gallery.helpers.IS_IN_RECYCLE_BIN
import org.fossify.gallery.helpers.LOCATION_INTERNAL
import org.fossify.gallery.helpers.MAX_COLUMN_COUNT
import org.fossify.gallery.helpers.MONTH_MILLISECONDS
import org.fossify.gallery.helpers.MediaFetcher
import org.fossify.gallery.helpers.PICKED_PATHS
import org.fossify.gallery.helpers.RECYCLE_BIN
import org.fossify.gallery.helpers.SET_WALLPAPER_INTENT
import org.fossify.gallery.helpers.SHOW_ALL
import org.fossify.gallery.helpers.SHOW_TEMP_HIDDEN_DURATION
import org.fossify.gallery.helpers.SKIP_AUTHENTICATION
import org.fossify.gallery.helpers.SLIDESHOW_START_ON_ENTER
import org.fossify.gallery.helpers.TYPE_GIFS
import org.fossify.gallery.helpers.TYPE_IMAGES
import org.fossify.gallery.helpers.TYPE_RAWS
import org.fossify.gallery.helpers.TYPE_SVGS
import org.fossify.gallery.helpers.TYPE_VIDEOS
import org.fossify.gallery.helpers.VIDEO_PLAYER_APP
import org.fossify.gallery.helpers.VIDEO_PLAYER_SYSTEM
import org.fossify.gallery.helpers.VIEWER_SEARCH_QUERY
import org.fossify.gallery.helpers.getDefaultFileFilter
import org.fossify.gallery.helpers.getPermissionToRequest
import org.fossify.gallery.helpers.getPermissionsToRequest
import org.fossify.gallery.immich.ImmichAsset
import org.fossify.gallery.immich.ImmichConnectionState
import org.fossify.gallery.immich.ImmichRepository
import org.fossify.gallery.immich.ui.ImmichBrowseGrid
import org.fossify.gallery.immich.ui.ImmichLoginDialog
import org.fossify.gallery.immich.ui.ImmichViewerActivity
import org.fossify.gallery.interfaces.DirectoryOperationsListener
import org.fossify.gallery.jobs.NewPhotoFetcher
import org.fossify.gallery.models.Directory
import org.fossify.gallery.models.Medium
import org.fossify.gallery.models.ThumbnailItem
import org.fossify.gallery.models.ThumbnailSection
import org.fossify.gallery.ui.GalleryAction
import org.fossify.gallery.ui.browse.BrowseReorderDoneBar
import org.fossify.gallery.ui.browse.BrowseSelectionToolbar
import org.fossify.gallery.ui.browse.FolderBrowseGrid
import org.fossify.gallery.ui.browse.FolderGridStyle
import org.fossify.gallery.ui.browse.MediaBrowseGrid
import org.fossify.gallery.ui.browse.MediaGridStyle
import org.fossify.gallery.ui.browse.RecentPhotoPreview
import org.fossify.gallery.ui.browse.RecentPhotosCarousel
import org.fossify.gallery.ui.browse.RootBrowseScreen
import org.fossify.gallery.ui.browse.RootDestination
import org.fossify.gallery.ui.browse.RootEmptyState
import org.fossify.gallery.ui.browse.recentPhotoPreview
import org.fossify.gallery.ui.theme.GalleryExpressiveTheme
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream

class MainActivity : SimpleActivity(), DirectoryOperationsListener, org.fossify.gallery.interfaces.MediaOperationsListener {
    override var isSearchBarEnabled = true
    
    companion object {
        private const val PICK_MEDIA = 2
        private const val PICK_WALLPAPER = 3
        private const val LAST_MEDIA_CHECK_PERIOD = 3000L
        private const val IMMICH_SEARCH_DEBOUNCE_MS = 300L
        private const val KEY_ROOT_ALL_MEDIA = "root_all_media"
        private const val KEY_ROOT_DESTINATION = "root_destination"
    }

    private var mIsPickImageIntent = false
    private var mIsPickVideoIntent = false
    private var mIsGetImageContentIntent = false
    private var mIsGetVideoContentIntent = false
    private var mIsGetAnyContentIntent = false
    private var mIsSetWallpaperIntent = false
    private var mAllowPickingMultiple = false
    private var mIsThirdPartyIntent = false
    private var mIsGettingDirs = false
    private var mLoadedInitialPhotos = false
    private var mShouldStopFetching = false
    private var mWasDefaultFolderChecked = false
    private var mWasMediaManagementPromptShown = false
    private var mLatestMediaId = 0L
    private var mLatestMediaDateId = 0L
    private var mDirectoriesGridBaseBottomPadding = 0

    // used at "Group direct subfolders" for navigation
    private var mCurrentPathPrefix = ""

    // used at "Group direct subfolders" for navigating Up with the back button
    private var mOpenedSubfolders = arrayListOf("")

    private var mDateFormat = ""
    private var mTimeFormat = ""
    private var mLastMediaHandler = Handler()
    private var mTempShowHiddenHandler = Handler()
    private var mLastMediaFetcher: MediaFetcher? = null
    private var mDirs = ArrayList<Directory>()
    private var mDirsIgnoringSearch = ArrayList<Directory>()

    private var mStoredAnimateGifs = true
    private var mStoredCropThumbnails = true
    private var mStoredScrollHorizontally = true
    private var mStoredTextColor = 0
    private var mStoredPrimaryColor = 0
    private var mStoredStyleString = ""
    private var mStoredAllMediaFilterState = ""
    private var mStoredDirColumnCnt = 0
    private var mStoredMediaColumnCnt = 0

    private var rootDestination by mutableStateOf(RootDestination.FOLDERS)
    private var displayedDirs by mutableStateOf<List<Directory>>(emptyList())
    private var rootMedia by mutableStateOf<List<ThumbnailItem>>(emptyList())
    private var displayedMedia by mutableStateOf<List<ThumbnailItem>>(emptyList())
    private var searchQuery by mutableStateOf("")
    private var displayedSearchQuery = ""
    private var isSearchActive by mutableStateOf(false)
    private var refreshState by mutableStateOf(false)
    private val destinationEmptyStates = mutableStateMapOf<RootDestination, RootEmptyState>()
    private var layoutRevision by mutableIntStateOf(0)

    private var selectedMediaKeys by mutableStateOf<Set<Int>>(emptySet())
    private var selectedDirKeys by mutableStateOf<Set<Int>>(emptySet())
    private var directoryReordering by mutableStateOf(false)
    private var reorderDirs by mutableStateOf<List<Directory>>(emptyList())

    private var rootMediaFetcher: GetMediaAsynctask? = null
    private var searchGeneration = 0
    private val folderScroll = HashMap<RootDestination, org.fossify.gallery.ui.browse.GridScroll>()
    private var rootSearchScroll: org.fossify.gallery.ui.browse.GridScroll? = null
    private val immichRepository by lazy { ImmichRepository.getInstance(applicationContext) }
    private var immichSearchJob: Job? = null
    private var showImmichReauthDialog by mutableStateOf(false)

    private val mediaSelectionActions by lazy {
        org.fossify.gallery.adapters.MediaSelectionActions(
            activity = this,
            listener = this,
            isAGetIntent = mIsGetImageContentIntent || mIsGetVideoContentIntent || mIsGetAnyContentIntent,
            allowMultiplePicks = mAllowPickingMultiple,
            path = "",
            selectedItemsProvider = { selectedMediaItems() },
            remainingMediaProvider = { ArrayList(displayedMedia) },
            onMediaDeleted = { removed ->
                rootMedia = rootMedia.filterNot { removed.contains(it) }
                displayedMedia = displayedMedia.filterNot { removed.contains(it) }
                selectedMediaKeys = emptySet()
                layoutRevision++
            },
            onSelectAll = { selectedMediaKeys = displayedMedia.filterIsInstance<Medium>().map { it.path.hashCode() }.toSet() },
            finishSelection = { selectedMediaKeys = emptySet() },
        )
    }

    private val directorySelectionActions by lazy {
        org.fossify.gallery.adapters.DirectorySelectionActions(
            activity = this,
            listener = this,
            isPickIntent = isPickIntent(intent) || isGetAnyContentIntent(intent),
            dirsProvider = { ArrayList(if (directoryReordering) reorderDirs else displayedDirs) },
            onDirsChanged = { newDirs ->
                if (directoryReordering) {
                    reorderDirs = ArrayList(newDirs)
                } else {
                    mDirs = ArrayList(newDirs)
                    displayedDirs = ArrayList(newDirs)
                }
                layoutRevision++
            },
            onStartReorder = {
                selectedDirKeys = emptySet()
                reorderDirs = ArrayList(displayedDirs)
                directoryReordering = true
                layoutRevision++
            },
            isReordering = { directoryReordering },
            onSelectAll = { selectedDirKeys = displayedDirs.map { it.path.hashCode() }.toSet() },
            finishSelection = { selectedDirKeys = emptySet() },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appLaunched(BuildConfig.APPLICATION_ID)

        if (savedInstanceState == null) {
            config.temporarilyShowHidden = false
            config.temporarilyShowExcluded = false
            config.tempSkipDeleteConfirmation = false
            config.tempSkipRecycleBin = false
            removeTempFolder()
            checkRecycleBinItems()
            startNewPhotoFetcher()
        }

        mIsPickImageIntent = isPickImageIntent(intent)
        mIsPickVideoIntent = isPickVideoIntent(intent)
        mIsGetImageContentIntent = isGetImageContentIntent(intent)
        mIsGetVideoContentIntent = isGetVideoContentIntent(intent)
        mIsGetAnyContentIntent = isGetAnyContentIntent(intent)
        mIsSetWallpaperIntent = isSetWallpaperIntent(intent)
        mAllowPickingMultiple = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
        mIsThirdPartyIntent = mIsPickImageIntent
                || mIsPickVideoIntent
                || mIsGetImageContentIntent
                || mIsGetVideoContentIntent
                || mIsGetAnyContentIntent
                || mIsSetWallpaperIntent

        // Picker launches always start in folders; the saved root preference belongs to browsing.
        rootDestination = if (mIsThirdPartyIntent) {
            RootDestination.FOLDERS
        } else {
            val savedDestination = savedInstanceState?.getString(KEY_ROOT_DESTINATION)
                ?.let { name -> runCatching { RootDestination.valueOf(name) }.getOrNull() }
            when {
                savedDestination != null -> savedDestination
                savedInstanceState != null -> {
                    if (savedInstanceState.getBoolean(KEY_ROOT_ALL_MEDIA)) {
                        RootDestination.ALL_MEDIA
                    } else {
                        RootDestination.FOLDERS
                    }
                }
                config.showAll -> RootDestination.ALL_MEDIA
                else -> RootDestination.FOLDERS
            }
        }
        storeStateVariables()
        checkWhatsNewDialog()
        setupLatestMediaId()

        if (!config.wereFavoritesPinned) {
            config.addPinnedFolders(hashSetOf(FAVORITES))
            config.wereFavoritesPinned = true
        }

        if (!config.wasRecycleBinPinned) {
            config.addPinnedFolders(hashSetOf(RECYCLE_BIN))
            config.wasRecycleBinPinned = true
            config.saveFolderGrouping(SHOW_ALL, GROUP_BY_DATE_TAKEN_DAILY or GROUP_DESCENDING)
        }

        if (!config.wasSVGShowingHandled) {
            config.wasSVGShowingHandled = true
            if (config.filterMedia and TYPE_SVGS == 0) {
                config.filterMedia += TYPE_SVGS
            }
        }

        if (!config.wasSortingByNumericValueAdded) {
            config.wasSortingByNumericValueAdded = true
            config.sorting = config.sorting or SORT_USE_NUMERIC_VALUE
        }

        updateWidgets()
        registerFileUpdateListener()

        setContent {
            GalleryExpressiveTheme {
                RootBrowseContent()
            }
        }

        // just request the permission, tryLoadGallery will then trigger in onResume
        handleMediaPermissions()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_ROOT_DESTINATION, rootDestination.name)
        outState.putBoolean(KEY_ROOT_ALL_MEDIA, rootDestination == RootDestination.ALL_MEDIA)
        super.onSaveInstanceState(outState)
    }

    @Composable
    private fun RootBrowseContent() {
        val revision = layoutRevision
        val immichConnectionState by immichRepository.connectionState.collectAsState()
        val immichFeedState by immichRepository.feedState.collectAsState()
        val isImmichConnected = immichConnectionState is ImmichConnectionState.Connected
        val mediaCount = remember(displayedMedia) { displayedMedia.count { it is Medium } }

        LaunchedEffect(immichConnectionState, rootDestination) {
            if (
                immichConnectionState is ImmichConnectionState.Disconnected &&
                rootDestination == RootDestination.IMMICH
            ) {
                showImmichReauthDialog = false
                switchRoot(RootDestination.FOLDERS)
            }
        }

        LaunchedEffect(rootDestination, immichConnectionState) {
            if (
                rootDestination == RootDestination.IMMICH &&
                immichConnectionState is ImmichConnectionState.Connected
            ) {
                immichRepository.ensureLoaded()
            }
        }

        BackHandler(enabled = selectedMediaKeys.isNotEmpty() || selectedDirKeys.isNotEmpty() || directoryReordering) {
            if (directoryReordering) {
                finishReordering()
            } else {
                selectedMediaKeys = emptySet()
                selectedDirKeys = emptySet()
            }
        }

        val countLabelFor: (RootDestination) -> String = { destination ->
            when (destination) {
                RootDestination.ALL_MEDIA -> resources.getQuantityString(
                    org.fossify.commons.R.plurals.items,
                    mediaCount,
                    mediaCount,
                )
                RootDestination.IMMICH -> if (immichFeedState.isInitialLoading && immichFeedState.items.isEmpty()) {
                    ""
                } else {
                    val count = immichFeedState.totalCount ?: immichFeedState.items.size
                    resources.getQuantityString(org.fossify.commons.R.plurals.items, count, count)
                }
                RootDestination.FOLDERS -> resources.getQuantityString(
                    org.fossify.commons.R.plurals.items,
                    displayedDirs.size,
                    displayedDirs.size,
                )
            }
        }
        val titleFor: (RootDestination) -> String = { destination ->
            when (destination) {
                RootDestination.ALL_MEDIA -> getString(R.string.browse_media_all)
                RootDestination.IMMICH -> getString(R.string.immich)
                RootDestination.FOLDERS -> getString(R.string.browse_heading)
            }
        }
        val countLabel = countLabelFor(rootDestination)
        val title = titleFor(rootDestination)
        val actionsFor: (RootDestination) -> List<GalleryAction> = { destination ->
            when (destination) {
                RootDestination.ALL_MEDIA -> mediaRootActions()
                RootDestination.IMMICH -> immichRootActions()
                RootDestination.FOLDERS -> folderRootActions()
            }
        }
        val actions = actionsFor(rootDestination)

        val mediaViewType = config.getFolderViewType(SHOW_ALL)
        val mediaIsListView = mediaViewType == VIEW_TYPE_LIST
        val mediaHorizontal = config.scrollHorizontally && mediaViewType == VIEW_TYPE_GRID
        val mediaColumnCount = if (mediaIsListView) 1 else config.mediaColumnCnt

        val folderViewType = config.viewTypeFolders
        val folderIsListView = folderViewType == VIEW_TYPE_LIST
        val folderHorizontal = config.scrollHorizontally && folderViewType == VIEW_TYPE_GRID
        val folderColumnCount = if (folderIsListView) 1 else config.dirColumnCnt

        val renderMedia = displayedMedia
        val sourceDirs = if (directoryReordering && reorderDirs.isNotEmpty()) reorderDirs else displayedDirs
        val renderDirs = sourceDirs
        val recentPreview = remember(displayedMedia, isSearchActive, searchQuery, mediaHorizontal) {
            if (!isSearchActive && searchQuery.isEmpty() && !mediaHorizontal) {
                recentPhotoPreview(displayedMedia)
            } else {
                null
            }
        }

        val mediaStyle = remember(mediaIsListView, mediaHorizontal, revision) {
            MediaGridStyle(
                list = mediaIsListView,
                horizontal = mediaHorizontal,
                displayFilenames = config.displayFileNames,
                showFileTypes = config.showThumbnailFileTypes,
                showVideoDuration = config.showThumbnailVideoDuration,
                markFavorites = config.markFavoriteItems,
                cropThumbnails = config.cropThumbnails,
                animateGifs = config.animateGifs,
                scrollHorizontally = config.scrollHorizontally,
                roundedCorners = config.fileRoundedCorners,
                spacingPx = config.thumbnailSpacing,
            )
        }
        val folderStyle = remember(folderIsListView, folderHorizontal, sourceDirs, revision) {
            FolderGridStyle(
                list = folderIsListView,
                horizontal = folderHorizontal,
                roundedCorners = config.folderStyle != org.fossify.gallery.helpers.FOLDER_STYLE_SQUARE,
                showMediaCount = config.showFolderMediaCount,
                limitFolderTitle = config.limitFolderTitle,
                groupDirectSubfolders = config.groupDirectSubfolders,
                cropThumbnails = config.cropThumbnails,
                animateGifs = config.animateGifs,
                scrollHorizontally = config.scrollHorizontally,
                pinnedPaths = config.pinnedFolders,
                lockedPaths = sourceDirs.filter { config.isFolderProtected(it.path) }.mapTo(HashSet()) { it.path },
                spacingPx = 0,
            )
        }

        val mediaSelectionBar: (@Composable () -> Unit)? = if (selectedMediaKeys.isNotEmpty()) {
            {
                BrowseSelectionToolbar(
                    selectionCount = selectedMediaKeys.size,
                    menuId = R.menu.cab_media,
                    selectionKey = selectedMediaKeys to revision,
                    prepareMenu = { menu -> mediaSelectionActions.prepareMenu(menu, selectedMediaItems()) },
                    onAction = { id -> mediaSelectionActions.actionItemPressed(id, selectedMediaItems()) },
                    onClear = { selectedMediaKeys = emptySet() },
                )
            }
        } else {
            null
        }
        val dirSelectionBar: (@Composable () -> Unit)? = when {
            directoryReordering -> {
                { BrowseReorderDoneBar(onDone = { finishReordering() }) }
            }
            selectedDirKeys.isNotEmpty() -> {
                {
                    BrowseSelectionToolbar(
                        selectionCount = selectedDirKeys.size,
                        menuId = R.menu.cab_directories,
                        selectionKey = selectedDirKeys to revision,
                        prepareMenu = { menu -> directorySelectionActions.prepareMenu(menu, selectedDirectoryItems()) },
                        onAction = { id -> directorySelectionActions.actionItemPressed(id, selectedDirectoryItems()) },
                        onClear = { selectedDirKeys = emptySet() },
                    )
                }
            }
            else -> null
        }

        RootBrowseScreen(
            selectedDestination = rootDestination,
            showNavigation = !mIsThirdPartyIntent && mCurrentPathPrefix.isEmpty() && !isSearchActive &&
                    !config.temporarilyShowHidden && !config.temporarilyShowExcluded && !directoryReordering,
            showImmich = isImmichConnected,
            onFolders = { switchRoot(RootDestination.FOLDERS) },
            onAllMedia = { switchRoot(RootDestination.ALL_MEDIA) },
            onImmich = { switchRoot(RootDestination.IMMICH) },
            title = title,
            countLabel = countLabel,
            query = searchQuery,
            onQueryChange = { text ->
                searchQuery = text
                applySearch(text)
            },
            searchActive = isSearchActive,
            onSearchActiveChange = { active ->
                if (active && rootDestination == RootDestination.FOLDERS && config.searchAllFilesByDefault) {
                    isSearchActive = false
                    launchSearchActivity()
                } else {
                    isSearchActive = active
                    if (!active) {
                        searchQuery = ""
                        applySearch("")
                    }
                }
            },
            searchHint = when (rootDestination) {
                RootDestination.ALL_MEDIA -> getString(org.fossify.commons.R.string.search_files)
                RootDestination.IMMICH -> getString(R.string.immich_search_hint)
                RootDestination.FOLDERS -> getString(org.fossify.commons.R.string.search_folders)
            },
            onSearch = { hideKeyboard() },
            actions = actions,
            emptyTitle = null,
            emptyBody = null,
            emptyActionLabel = null,
            onEmptyAction = null,
            pagerSwipeEnabled = selectedMediaKeys.isEmpty() && selectedDirKeys.isEmpty() &&
                !(rootDestination == RootDestination.ALL_MEDIA && mediaHorizontal) &&
                !(rootDestination == RootDestination.FOLDERS && folderHorizontal),
            selectionActive = selectedMediaKeys.isNotEmpty() || selectedDirKeys.isNotEmpty(),
            onDestinationPreview = { ensureDestinationLoaded(it) },
            destinationTitle = titleFor,
            destinationCountLabel = countLabelFor,
            destinationActions = actionsFor,
            destinationEmptyState = { destination ->
                if (destination == RootDestination.IMMICH) null else destinationEmptyStates[destination]
            },
            gridContent = { destination, modifier, topPadding, bottomClearance ->
                revision
                when (destination) {
                    RootDestination.ALL_MEDIA -> key(mediaViewType, isSearchActive) {
                        MediaBrowseGrid(
                            items = renderMedia,
                            style = mediaStyle,
                            columnCount = mediaColumnCount,
                            selectedKeys = selectedMediaKeys,
                            initialScroll = if (isSearchActive) rootSearchScroll else folderScroll[destination],
                            onScrollChanged = {
                                if (isSearchActive) rootSearchScroll = it else folderScroll[destination] = it
                            },
                            onItemClick = { medium ->
                                if (selectedMediaKeys.isEmpty()) {
                                    openRootMedia(medium.path)
                                } else {
                                    toggleMediaSelection(medium)
                                }
                            },
                            onItemLongClick = { toggleMediaSelection(it) },
                            isRefreshing = refreshState && rootDestination == RootDestination.ALL_MEDIA,
                            pullToRefresh = config.enablePullToRefresh,
                            onRefresh = {
                                refreshState = true
                                loadRootAllMedia()
                            },
                            bottomPadding = bottomClearance + if (selectedMediaKeys.isNotEmpty()) 84.dp else 12.dp,
                            topPadding = topPadding,
                            selectionBarBottomPadding = bottomClearance,
                            modifier = modifier,
                            recentStrip = recentPreview?.takeIf { it.photos.isNotEmpty() }?.let { preview ->
                                {
                                    RecentPhotosCarousel(
                                        preview = preview,
                                        style = mediaStyle,
                                        selectedKeys = selectedMediaKeys,
                                        onItemClick = { medium ->
                                            if (selectedMediaKeys.isEmpty()) {
                                                openRootMedia(medium.path)
                                            } else {
                                                toggleMediaSelection(medium)
                                            }
                                        },
                                        onItemLongClick = { toggleMediaSelection(it) },
                                    )
                                }
                            },
                            selectionBar = mediaSelectionBar,
                            onColumnCountChange = { updateColumnCount(allMedia = true, newCount = it) },
                        )
                    }

                    RootDestination.IMMICH -> key(isSearchActive) {
                        ImmichBrowseGrid(
                            feedState = immichFeedState,
                            columnCount = config.mediaColumnCnt,
                            cropThumbnails = config.cropThumbnails,
                            roundedCorners = config.fileRoundedCorners,
                            showVideoDuration = config.showThumbnailVideoDuration,
                            markFavorites = config.markFavoriteItems,
                            spacingPx = config.thumbnailSpacing,
                            pullToRefresh = config.enablePullToRefresh,
                            topPadding = topPadding,
                            bottomPadding = bottomClearance + 12.dp,
                            initialScroll = if (isSearchActive) rootSearchScroll else folderScroll[destination],
                            onScrollChanged = {
                                if (isSearchActive) rootSearchScroll = it else folderScroll[destination] = it
                            },
                            onRefresh = {
                                lifecycleScope.launch { immichRepository.refresh() }
                            },
                            onLoadMore = {
                                lifecycleScope.launch { immichRepository.loadNextPage() }
                            },
                            onAssetClick = { asset -> openImmichAsset(asset) },
                            onSignInAgain = { showImmichReauthDialog = true },
                            onColumnCountChange = { updateColumnCount(allMedia = true, newCount = it) },
                            modifier = modifier,
                        )
                    }

                    RootDestination.FOLDERS -> key(folderViewType, isSearchActive, directoryReordering) {
                        FolderBrowseGrid(
                            directories = renderDirs,
                            style = folderStyle,
                            columnCount = folderColumnCount,
                            selectedKeys = selectedDirKeys,
                            reordering = directoryReordering,
                            initialScroll = if (isSearchActive) rootSearchScroll else folderScroll[destination],
                            onScrollChanged = {
                                if (isSearchActive) rootSearchScroll = it else folderScroll[destination] = it
                            },
                            onItemClick = { directory ->
                                if (directoryReordering) return@FolderBrowseGrid
                                if (selectedDirKeys.isEmpty()) {
                                    folderClicked(directory)
                                } else {
                                    toggleDirectorySelection(directory)
                                }
                            },
                            onItemLongClick = { toggleDirectorySelection(it) },
                            onMoveUp = { moveFolder(it, -1) },
                            onMoveDown = { moveFolder(it, 1) },
                            isRefreshing = refreshState && rootDestination == RootDestination.FOLDERS,
                            pullToRefresh = config.enablePullToRefresh,
                            onRefresh = {
                                if (!mIsGettingDirs) {
                                    refreshState = true
                                    getDirectories()
                                }
                            },
                            bottomPadding = bottomClearance + if (
                                selectedDirKeys.isNotEmpty() || directoryReordering
                            ) {
                                84.dp
                            } else {
                                12.dp
                            },
                            topPadding = topPadding,
                            selectionBarBottomPadding = bottomClearance,
                            modifier = modifier,
                            selectionBar = dirSelectionBar,
                            onColumnCountChange = { updateColumnCount(allMedia = false, newCount = it) },
                        )
                    }
                }
            },
        )

        if (showImmichReauthDialog) {
            val currentAccount = (immichConnectionState as? ImmichConnectionState.Connected)?.account
            ImmichLoginDialog(
                initialServerUrl = currentAccount?.serverUrl.orEmpty(),
                initialEmail = currentAccount?.userEmail.orEmpty(),
                onDismiss = { showImmichReauthDialog = false },
                onLogin = { serverUrl, email, password ->
                    immichRepository.login(serverUrl, email, password)
                },
                onSuccess = {
                    showImmichReauthDialog = false
                    toast(R.string.immich_signed_in)
                    lifecycleScope.launch { immichRepository.refresh() }
                },
            )
        }
    }

    private fun selectedMediaItems(): ArrayList<Medium> {
        return displayedMedia.filterIsInstance<Medium>().filter { selectedMediaKeys.contains(it.path.hashCode()) } as ArrayList<Medium>
    }

    private fun selectedDirectoryItems(): ArrayList<Directory> {
        val source = if (directoryReordering) reorderDirs else displayedDirs
        return source.filter { selectedDirKeys.contains(it.path.hashCode()) } as ArrayList<Directory>
    }

    private fun toggleMediaSelection(medium: Medium) {
        val key = medium.path.hashCode()
        selectedMediaKeys = if (selectedMediaKeys.contains(key)) selectedMediaKeys - key else selectedMediaKeys + key
    }

    private fun toggleDirectorySelection(directory: Directory) {
        if (directoryReordering) return
        val key = directory.path.hashCode()
        selectedDirKeys = if (selectedDirKeys.contains(key)) selectedDirKeys - key else selectedDirKeys + key
    }

    private fun moveFolder(directory: Directory, direction: Int) {
        val items = ArrayList(reorderDirs)
        val index = items.indexOfFirst { it.path == directory.path }
        val target = index + direction
        if (index < 0 || target !in items.indices) return
        val item = items.removeAt(index)
        items.add(target, item)
        reorderDirs = items
        layoutRevision++
    }

    private fun finishReordering() {
        if (!directoryReordering) return
        val newDirs = ArrayList(reorderDirs)
        directorySelectionActions.saveCustomOrder(newDirs)
        mDirs = newDirs
        displayedDirs = newDirs
        directoryReordering = false
        selectedDirKeys = emptySet()
        layoutRevision++
        getDirectories()
    }

    private fun folderRootActions(): List<GalleryAction> {
        if (mIsThirdPartyIntent) return pickerRootActions()
        return arrayListOf<GalleryAction>().apply {
            add(GalleryAction(getString(org.fossify.commons.R.string.sort_by), Icons.Rounded.Sort) { showSortingDialog() })
            add(
                GalleryAction(
                    label = getString(R.string.filter_media),
                    icon = Icons.Rounded.FilterAlt,
                    active = config.filterMedia != getDefaultFileFilter(),
                ) { showFilterMediaDialog() }
            )
            add(GalleryAction(getString(org.fossify.commons.R.string.change_view_type), Icons.Rounded.GridView) { changeViewType() })
            add(GalleryAction(getString(R.string.open_camera), Icons.Rounded.PhotoCamera) { launchCamera() })
            if (config.viewTypeFolders == VIEW_TYPE_GRID) {
                add(GalleryAction(getString(org.fossify.commons.R.string.column_count), Icons.Rounded.MoreVert) { changeColumnCount() })
            }
            add(GalleryAction(getString(org.fossify.commons.R.string.create_new_folder), Icons.Rounded.CreateNewFolder) { createNewFolder() })

            if (!config.shouldShowHidden) {
                add(GalleryAction(getString(org.fossify.commons.R.string.temporarily_show_hidden), Icons.Rounded.Visibility) { tryToggleTemporarilyShowHidden() })
            } else if (!isRPlus() || isExternalStorageManager()) {
                add(GalleryAction(getString(org.fossify.commons.R.string.stop_showing_hidden), Icons.Rounded.Visibility) { tryToggleTemporarilyShowHidden() })
            }
            if (!config.temporarilyShowExcluded) {
                add(GalleryAction(getString(org.fossify.commons.R.string.temporarily_show_excluded), Icons.Rounded.VisibilityOff) { tryToggleTemporarilyShowExcluded() })
            } else {
                add(GalleryAction(getString(org.fossify.commons.R.string.stop_showing_excluded), Icons.Rounded.VisibilityOff) { tryToggleTemporarilyShowExcluded() })
            }
            if (config.defaultFolder.isNotEmpty()) {
                add(GalleryAction(getString(R.string.set_as_default_folder), Icons.Rounded.Folder) { setAsDefaultFolder() })
            }
            if (config.useRecycleBin && !config.showRecycleBinAtFolders) {
                add(GalleryAction(getString(org.fossify.commons.R.string.recycle_bin), Icons.Rounded.Delete) { openRecycleBin() })
            }
            add(GalleryAction(getString(org.fossify.commons.R.string.settings), Icons.Rounded.Settings) { launchSettings() })
            add(GalleryAction(getString(org.fossify.commons.R.string.about), Icons.Rounded.Info) { launchAbout() })
            if (resources.getBoolean(org.fossify.commons.R.bool.is_google_play_build)) {
                add(GalleryAction(getString(org.fossify.commons.R.string.more_fossify_apps), Icons.Rounded.Shop) { launchMoreAppsFromUsIntent() })
            }
        }
    }

    /** Picker launches only expose the temporary hidden/excluded toggles, matching menu_main_intent.xml. */
    private fun pickerRootActions(): List<GalleryAction> = arrayListOf<GalleryAction>().apply {
        if (!config.shouldShowHidden) {
            add(GalleryAction(getString(org.fossify.commons.R.string.temporarily_show_hidden), Icons.Rounded.Visibility) { tryToggleTemporarilyShowHidden() })
        } else if (!isRPlus() || isExternalStorageManager()) {
            add(GalleryAction(getString(org.fossify.commons.R.string.stop_showing_hidden), Icons.Rounded.Visibility) { tryToggleTemporarilyShowHidden() })
        }
        if (!config.temporarilyShowExcluded) {
            add(GalleryAction(getString(org.fossify.commons.R.string.temporarily_show_excluded), Icons.Rounded.VisibilityOff) { tryToggleTemporarilyShowExcluded() })
        } else {
            add(GalleryAction(getString(org.fossify.commons.R.string.stop_showing_excluded), Icons.Rounded.VisibilityOff) { tryToggleTemporarilyShowExcluded() })
        }
    }

    private fun mediaRootActions(): List<GalleryAction> = arrayListOf<GalleryAction>().apply {
        val viewType = config.getFolderViewType(SHOW_ALL)
        if (viewType == VIEW_TYPE_GRID) {
            add(GalleryAction(getString(org.fossify.commons.R.string.toggle_filename), Icons.Rounded.Visibility) { toggleFilenameVisibility() })
        }
        add(GalleryAction(getString(org.fossify.commons.R.string.sort_by), Icons.Rounded.Sort) { showSortingDialog() })
        add(
            GalleryAction(
                label = getString(R.string.filter_media),
                icon = Icons.Rounded.FilterAlt,
                active = config.allMediaFolderFilterEnabled || config.filterMedia != getDefaultFileFilter(),
            ) { showFilterMediaDialog() }
        )
        add(GalleryAction(getString(org.fossify.commons.R.string.change_view_type), Icons.Rounded.GridView) { changeViewType() })
        add(GalleryAction(getString(R.string.open_camera), Icons.Rounded.PhotoCamera) { launchCamera() })
        add(GalleryAction(getString(R.string.group_by), Icons.Rounded.Folder) { showGroupByDialog() })
        if (viewType == VIEW_TYPE_GRID) {
            add(GalleryAction(getString(org.fossify.commons.R.string.column_count), Icons.Rounded.Add) { changeColumnCount() })
        }
        add(GalleryAction(getString(R.string.slideshow), Icons.Rounded.Slideshow) { startSlideshow() })
        add(GalleryAction(getString(org.fossify.commons.R.string.settings), Icons.Rounded.Settings) { launchSettings() })
        add(GalleryAction(getString(org.fossify.commons.R.string.about), Icons.Rounded.Info) { launchAbout() })
        if (resources.getBoolean(org.fossify.commons.R.bool.is_google_play_build)) {
            add(GalleryAction(getString(org.fossify.commons.R.string.more_fossify_apps), Icons.Rounded.Shop) { launchMoreAppsFromUsIntent() })
        }
    }

    private fun immichRootActions(): List<GalleryAction> = listOf(
        GalleryAction(
            label = getString(R.string.immich_retry),
            icon = Icons.Rounded.Refresh,
        ) {
            lifecycleScope.launch { immichRepository.refresh() }
        },
        GalleryAction(
            label = getString(org.fossify.commons.R.string.settings),
            icon = Icons.Rounded.Settings,
        ) {
            launchSettings()
        },
    )

    private fun openImmichAsset(asset: ImmichAsset) {
        hideKeyboard()
        if (asset.id.isBlank()) return
        startActivity(ImmichViewerActivity.createIntent(this, asset.id))
    }

    private fun switchRoot(destination: RootDestination) {
        if (rootDestination == destination) {
            return
        }
        val previousDestination = rootDestination
        rootDestination = destination
        if (!mIsThirdPartyIntent && destination != RootDestination.IMMICH) {
            config.showAll = destination == RootDestination.ALL_MEDIA
        }
        immichSearchJob?.cancel()
        immichSearchJob = null
        if (previousDestination == RootDestination.IMMICH && searchQuery.isNotEmpty()) {
            lifecycleScope.launch { immichRepository.setSearchQuery("") }
        }
        searchQuery = ""
        isSearchActive = false
        selectedMediaKeys = emptySet()
        selectedDirKeys = emptySet()
        directoryReordering = false
        layoutRevision++
        when (destination) {
            RootDestination.ALL_MEDIA -> {
                if (rootMedia.isEmpty()) {
                    setDestinationEmptyState(RootDestination.ALL_MEDIA, null)
                    loadRootAllMedia()
                } else {
                    applySearch("")
                }
            }
            RootDestination.FOLDERS -> {
                if (mDirs.isEmpty()) {
                    setDestinationEmptyState(RootDestination.FOLDERS, null)
                    getDirectories()
                } else {
                    setupAdapter(mDirs, "")
                }
            }
            RootDestination.IMMICH -> {
                lifecycleScope.launch { immichRepository.ensureLoaded() }
            }
        }
    }

    private fun ensureDestinationLoaded(destination: RootDestination) {
        when (destination) {
            RootDestination.ALL_MEDIA -> if (rootMedia.isEmpty() && !refreshState) loadRootAllMedia()
            RootDestination.FOLDERS -> if (mDirs.isEmpty() && !mIsGettingDirs) getDirectories()
            RootDestination.IMMICH -> lifecycleScope.launch { immichRepository.ensureLoaded() }
        }
    }

    private fun setDestinationEmptyState(destination: RootDestination, state: RootEmptyState?) {
        if (state == null) {
            destinationEmptyStates.remove(destination)
        } else {
            destinationEmptyStates[destination] = state
        }
    }

    private fun folderClicked(directory: Directory) {
        val path = directory.path
        if (directory.subfoldersCount == 1 || !config.groupDirectSubfolders) {
            if (path != config.tempFolderPath) {
                itemClicked(path)
            }
        } else {
            mCurrentPathPrefix = path
            mOpenedSubfolders.add(path)
            setupAdapter(mDirs, "")
        }
    }

    private fun openRootMedia(path: String) {
        hideKeyboard()
        if (!path.isVideoFast()) {
            openRootInViewPager(path)
            return
        }

        when (config.videoPlayerType) {
            VIDEO_PLAYER_SYSTEM -> openRootSystemPlayer(path)
            VIDEO_PLAYER_APP -> if (config.gestureVideoPlayer) launchGesturePlayer(path) else openRootInViewPager(path)
            else -> openRootInViewPager(path)
        }
    }

    private fun openRootInViewPager(path: String) {
        val media = if (displayedSearchQuery.isEmpty()) rootMedia.ifEmpty { displayedMedia } else displayedMedia
        MediaActivity.mMedia = ArrayList(media)
        Intent(this, ViewPagerActivity::class.java).apply {
            putExtra(SKIP_AUTHENTICATION, shouldSkipAuthentication())
            putExtra(PATH, path)
            putExtra(SHOW_ALL, true)
            putExtra(VIEWER_SEARCH_QUERY, displayedSearchQuery)
            putExtra(IS_FROM_GALLERY, true)
            startActivity(this)
        }
    }

    private fun openRootSystemPlayer(path: String) {
        openPath(
            path = path,
            forceChooser = false,
            extras = hashMapOf<String, Boolean>().apply {
                if (path.startsWith(recycleBinPath)) put(IS_IN_RECYCLE_BIN, true)
                if (shouldSkipAuthentication()) put(SKIP_AUTHENTICATION, true)
            }
        )
    }

    private fun shouldSkipAuthentication() = intent.getBooleanExtra(SKIP_AUTHENTICATION, false)

    private fun loadRootAllMedia() {
        refreshState = true
        getCachedMedia("", mIsGetVideoContentIntent && !mIsGetImageContentIntent, mIsGetImageContentIntent && !mIsGetVideoContentIntent) { cached ->
            val cachedCopy = if (cached.isNotEmpty()) ArrayList(cached) else null
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                if (cachedCopy != null) {
                    rootMedia = cachedCopy
                    applySearch(searchQuery)
                }
                rootMediaFetcher?.stopFetching()
                rootMediaFetcher = GetMediaAsynctask(
                    context = applicationContext,
                    mPath = "",
                    isPickImage = mIsGetImageContentIntent && !mIsGetVideoContentIntent,
                    isPickVideo = mIsGetVideoContentIntent && !mIsGetImageContentIntent,
                    showAll = true,
                ) { media ->
                    val freshCopy = ArrayList(media)
                    val previous = rootMedia
                    ensureBackgroundThread {
                        val unchanged = previous.size == freshCopy.size && previous == freshCopy
                        runOnUiThread {
                            if (isDestroyed || isFinishing) return@runOnUiThread
                            refreshState = false
                            if (!unchanged || displayedMedia.isEmpty()) {
                                rootMedia = freshCopy
                                applySearch(searchQuery)
                            }
                        }
                    }
                }
                rootMediaFetcher!!.execute()
            }
        }
    }

    private fun applySearch(text: String) {
        if (rootDestination == RootDestination.IMMICH) {
            immichSearchJob?.cancel()
            immichSearchJob = lifecycleScope.launch {
                if (text.isNotEmpty()) {
                    delay(IMMICH_SEARCH_DEBOUNCE_MS)
                }
                immichRepository.setSearchQuery(text)
            }
            return
        }
        val generation = ++searchGeneration
        if (rootDestination == RootDestination.FOLDERS) {
            setupAdapter(mDirs, text)
            return
        }
        if (text.isEmpty()) {
            val allItems = rootMedia
            runOnUiThread {
                if (generation != searchGeneration) return@runOnUiThread
                if (allItems.isEmpty() && !refreshState) {
                    val hasActiveFilters = config.allMediaFolderFilterEnabled || config.filterMedia != getDefaultFileFilter()
                    setDestinationEmptyState(
                        RootDestination.ALL_MEDIA,
                        RootEmptyState(
                            title = getString(org.fossify.commons.R.string.no_items_found),
                            body = getString(R.string.no_media_with_filters),
                            actionLabel = if (hasActiveFilters) getString(R.string.change_filters) else null,
                            onAction = if (hasActiveFilters) ({ showFilterMediaDialog() }) else null,
                        ),
                    )
                } else {
                    setDestinationEmptyState(RootDestination.ALL_MEDIA, null)
                }
                displayedSearchQuery = ""
                if (displayedMedia !== allItems) {
                    displayedMedia = allItems
                }
            }
            return
        }
        val source = rootMedia
        ensureBackgroundThread {
            val filtered = source.filter { it is Medium && it.name.contains(text, true) }
            if (generation != searchGeneration) return@ensureBackgroundThread
            runOnUiThread {
                if (generation != searchGeneration) return@runOnUiThread
                if (filtered.isEmpty() && !refreshState) {
                    setDestinationEmptyState(
                        RootDestination.ALL_MEDIA,
                        RootEmptyState(
                            title = getString(R.string.no_search_matches, text),
                        ),
                    )
                } else {
                    setDestinationEmptyState(RootDestination.ALL_MEDIA, null)
                }
                displayedSearchQuery = text
                displayedMedia = filtered
            }
        }
    }

    private fun handleMediaPermissions(callback: (() -> Unit)? = null) {
        requestMediaPermissions(enableRationale = true) {
            callback?.invoke()
            if (isRPlus() && !mWasMediaManagementPromptShown) {
                mWasMediaManagementPromptShown = true
                handleMediaManagementPrompt { }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        mTempShowHiddenHandler.removeCallbacksAndMessages(null)
    }

    override fun onResume() {
        super.onResume()
        config.isThirdPartyIntent = false
        mDateFormat = config.dateFormat
        mTimeFormat = getTimeFormat()

        if (mStoredAnimateGifs != config.animateGifs || mStoredCropThumbnails != config.cropThumbnails) {
            layoutRevision++
        }

        if (mStoredScrollHorizontally != config.scrollHorizontally) {
            mLoadedInitialPhotos = false
            layoutRevision++
            getDirectories()
        }

        if (mStoredTextColor != getProperTextColor()) {
            layoutRevision++
        }

        val primaryColor = getProperPrimaryColor()
        if (mStoredPrimaryColor != primaryColor) {
            layoutRevision++
        }

        val styleString =
            "${config.folderStyle}${config.showFolderMediaCount}${config.limitFolderTitle}"
        if (mStoredStyleString != styleString) {
            setupAdapter(mDirs, searchQuery, forceRecreate = true)
        }

        val allMediaFilterState = currentAllMediaFilterState()
        val allMediaFilterChanged = mStoredAllMediaFilterState != allMediaFilterState
        if (allMediaFilterChanged) {
            mStoredAllMediaFilterState = allMediaFilterState
            layoutRevision++
        }

        if (mStoredDirColumnCnt != config.dirColumnCnt || mStoredMediaColumnCnt != config.mediaColumnCnt) {
            mStoredDirColumnCnt = config.dirColumnCnt
            mStoredMediaColumnCnt = config.mediaColumnCnt
            layoutRevision++
        }

        if (!isSearchActive) {
            when (rootDestination) {
                RootDestination.ALL_MEDIA -> {
                    if (rootMedia.isEmpty() || allMediaFilterChanged) loadRootAllMedia()
                }
                RootDestination.FOLDERS -> {
                    tryLoadGallery()
                }
                RootDestination.IMMICH -> Unit
            }
        }
    }

    override fun onPause() {
        super.onPause()
        refreshState = false
        mIsGettingDirs = false
        storeStateVariables()
        mLastMediaHandler.removeCallbacksAndMessages(null)
    }

    override fun onStop() {
        super.onStop()

        if (config.temporarilyShowHidden || config.tempSkipDeleteConfirmation || config.temporarilyShowExcluded) {
            mTempShowHiddenHandler.postDelayed({
                config.temporarilyShowHidden = false
                config.temporarilyShowExcluded = false
                config.tempSkipDeleteConfirmation = false
                config.tempSkipRecycleBin = false
            }, SHOW_TEMP_HIDDEN_DURATION)
        } else {
            mTempShowHiddenHandler.removeCallbacksAndMessages(null)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        immichSearchJob?.cancel()
        if (!isChangingConfigurations) {
            config.temporarilyShowHidden = false
            config.temporarilyShowExcluded = false
            config.tempSkipDeleteConfirmation = false
            config.tempSkipRecycleBin = false
            mTempShowHiddenHandler.removeCallbacksAndMessages(null)
            removeTempFolder()
            unregisterFileUpdateListener()
            rootMediaFetcher?.stopFetching()

            if (rootDestination != RootDestination.ALL_MEDIA) {
                mLastMediaFetcher?.shouldStop = true
                GalleryDatabase.destroyInstance()
            }
        }
    }

    override fun onBackPressedCompat(): Boolean {
        return if (isSearchActive || searchQuery.isNotEmpty()) {
            isSearchActive = false
            searchQuery = ""
            applySearch("")
            true
        } else if (config.groupDirectSubfolders) {
            if (mCurrentPathPrefix.isEmpty()) {
                appLockManager.lock()
                false
            } else {
                mOpenedSubfolders.removeAt(mOpenedSubfolders.lastIndex)
                mCurrentPathPrefix = mOpenedSubfolders.last()
                setupAdapter(mDirs, "")
                true
            }
        } else {
            appLockManager.lock()
            false
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, resultData: Intent?) {
        if (resultCode == RESULT_OK) {
            if (requestCode == PICK_MEDIA && resultData != null) {
                val resultIntent = Intent()
                var resultUri: Uri? = null
                if (mIsThirdPartyIntent) {
                    when {
                        intent.extras?.containsKey(MediaStore.EXTRA_OUTPUT) == true
                                && intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0 -> {
                            resultUri = fillExtraOutput(resultData)
                        }

                        resultData.extras?.containsKey(PICKED_PATHS) == true -> {
                            fillPickedPaths(resultData, resultIntent)
                        }

                        else -> fillIntentPath(resultData, resultIntent)
                    }
                }

                if (resultUri != null) {
                    resultIntent.data = resultUri
                    resultIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

                setResult(RESULT_OK, resultIntent)
                finish()
            } else if (requestCode == PICK_WALLPAPER) {
                setResult(RESULT_OK)
                finish()
            }
        }
        super.onActivityResult(requestCode, resultCode, resultData)
    }

    private fun storeStateVariables() {
        mStoredTextColor = getProperTextColor()
        mStoredPrimaryColor = getProperPrimaryColor()
        config.apply {
            mStoredAnimateGifs = animateGifs
            mStoredCropThumbnails = cropThumbnails
            mStoredScrollHorizontally = scrollHorizontally
            mStoredStyleString = "$folderStyle$showFolderMediaCount$limitFolderTitle"
            mStoredAllMediaFilterState = currentAllMediaFilterState()
            mStoredDirColumnCnt = dirColumnCnt
            mStoredMediaColumnCnt = mediaColumnCnt
        }
    }

    private fun currentAllMediaFilterState(): String {
        val included = config.allMediaIncludedFolders.sorted().joinToString("|")
        return "${config.filterMedia}|${config.allMediaFolderFilterEnabled}|$included"
    }

    private fun startNewPhotoFetcher() {
        val photoFetcher = NewPhotoFetcher()
        if (!photoFetcher.isScheduled(applicationContext)) {
            photoFetcher.scheduleJob(applicationContext)
        }
    }

    private fun removeTempFolder() {
        if (config.tempFolderPath.isNotEmpty()) {
            val newFolder = File(config.tempFolderPath)
            if (getDoesFilePathExist(newFolder.absolutePath) && newFolder.isDirectory) {
                if (
                    newFolder.getProperSize(true) == 0L
                    && newFolder.getFileCount(true) == 0
                    && newFolder.list()?.isEmpty() == true
                ) {
                    toast(
                        String.format(
                            getString(org.fossify.commons.R.string.deleting_folder),
                            config.tempFolderPath
                        ), Toast.LENGTH_LONG
                    )
                    tryDeleteFileDirItem(newFolder.toFileDirItem(applicationContext), true, true)
                }
            }
            config.tempFolderPath = ""
        }
    }

    private fun checkOTGPath() {
        ensureBackgroundThread {
            if (!config.wasOTGHandled && hasPermission(getPermissionToRequest()) && hasOTGConnected() && config.OTGPath.isEmpty()) {
                getStorageDirectories().firstOrNull {
                    it.trimEnd('/') != internalStoragePath
                            && it.trimEnd('/') != sdCardPath
                }?.apply {
                    config.wasOTGHandled = true
                    val otgPath = trimEnd('/')
                    config.OTGPath = otgPath
                    config.addIncludedFolder(otgPath)
                }
            }
        }
    }

    private fun checkDefaultSpamFolders() {
        if (!config.spamFoldersChecked) {
            val spamFolders = arrayListOf(
                "/storage/emulated/0/Android/data/com.facebook.orca/files/stickers"
            )

            val OTGPath = config.OTGPath
            spamFolders.forEach {
                if (getDoesFilePathExist(it, OTGPath)) {
                    config.addExcludedFolder(it)
                }
            }
            config.spamFoldersChecked = true
        }
    }

    private fun tryLoadGallery() {
        // avoid calling anything right after granting the permission, it will be called from onResume()
        val wasMissingPermission =
            config.appRunCount == 1 && !hasAllPermissions(getPermissionsToRequest())
        handleMediaPermissions {
            if (wasMissingPermission) {
                return@handleMediaPermissions
            }

            if (!mWasDefaultFolderChecked) {
                openDefaultFolder()
                mWasDefaultFolderChecked = true
            }

            checkOTGPath()
            checkDefaultSpamFolders()

            if (rootDestination == RootDestination.ALL_MEDIA) {
                loadRootAllMedia()
            } else {
                getDirectories()
            }
        }
    }

    private fun getDirectories() {
        if (mIsGettingDirs) {
            return
        }

        mShouldStopFetching = true
        mIsGettingDirs = true
        val getImages = mIsPickImageIntent || mIsGetImageContentIntent
        val getVideos = mIsPickVideoIntent || mIsGetVideoContentIntent

        getCachedDirectories(getVideos && !getImages, getImages && !getVideos) {
            gotDirectories(addTempFolderIfNeeded(it))
        }
    }

    private fun launchSearchActivity() {
        hideKeyboard()
        Intent(this, SearchActivity::class.java).apply {
            startActivity(this)
        }
        isSearchActive = false
        searchQuery = ""
    }

    private fun toggleFilenameVisibility() {
        config.displayFileNames = !config.displayFileNames
        layoutRevision++
    }

    private fun startSlideshow() {
        val item = rootMedia.firstOrNull { it is Medium } as? Medium ?: return
        hideKeyboard()
        MediaActivity.mMedia = ArrayList(rootMedia)
        Intent(this, ViewPagerActivity::class.java).apply {
            putExtra(SKIP_AUTHENTICATION, true)
            putExtra(PATH, item.path)
            putExtra(SHOW_ALL, true)
            putExtra(SLIDESHOW_START_ON_ENTER, true)
            startActivity(this)
        }
    }

    private fun showSortingDialog() {
        ChangeSortingDialog(this, true, false) {
            if (config.directorySorting and SORT_BY_DATE_MODIFIED != 0 || config.directorySorting and SORT_BY_DATE_TAKEN != 0) {
                getDirectories()
            } else {
                ensureBackgroundThread {
                    gotDirectories(getCurrentlyDisplayedDirs())
                }
            }

        }
    }

    private fun showFilterMediaDialog() {
        val previousMediaFilter = config.filterMedia
        val isAllMedia = rootDestination == RootDestination.ALL_MEDIA
        FilterMediaDialog(this, showFolderFilter = isAllMedia) {
            mStoredAllMediaFilterState = currentAllMediaFilterState()
            layoutRevision++
            if (isAllMedia) {
                if (config.filterMedia != previousMediaFilter) {
                    mDirs.clear()
                    displayedDirs = emptyList()
                }
                loadRootAllMedia()
            } else {
                if (config.filterMedia != previousMediaFilter) {
                    rootMedia = emptyList()
                    displayedMedia = emptyList()
                }
                mShouldStopFetching = true
                refreshState = true
                getDirectories()
            }
        }
    }

    private fun showAllMedia() {
        switchRoot(RootDestination.ALL_MEDIA)
    }

    private fun showGroupByDialog() {
        org.fossify.gallery.dialogs.ChangeGroupingDialog(this, SHOW_ALL) {
            rootMedia = emptyList()
            loadRootAllMedia()
        }
    }

    private fun changeViewType() {
        ChangeViewTypeDialog(this, true) {
            layoutRevision++
            setupAdapter(getCurrentlyDisplayedDirs())
        }
    }

    private fun tryToggleTemporarilyShowHidden() {
        if (config.temporarilyShowHidden) {
            toggleTemporarilyShowHidden(false)
        } else {
            if (isRPlus() && !isExternalStorageManager()) {
                GrantAllFilesDialog(this)
            } else {
                handleHiddenFolderPasswordProtection {
                    toggleTemporarilyShowHidden(true)
                }
            }
        }
    }

    private fun toggleTemporarilyShowHidden(show: Boolean) {
        mLoadedInitialPhotos = false
        config.temporarilyShowHidden = show
        layoutRevision++
        getDirectories()
    }

    private fun tryToggleTemporarilyShowExcluded() {
        if (config.temporarilyShowExcluded) {
            toggleTemporarilyShowExcluded(false)
        } else {
            handleExcludedFolderPasswordProtection {
                toggleTemporarilyShowExcluded(true)
            }
        }
    }

    private fun toggleTemporarilyShowExcluded(show: Boolean) {
        mLoadedInitialPhotos = false
        config.temporarilyShowExcluded = show
        layoutRevision++
        getDirectories()
    }

    override fun deleteFolders(folders: ArrayList<File>) {
        val fileDirItems = folders
            .asSequence()
            .filter { it.isDirectory }
            .map { FileDirItem(it.absolutePath, it.name, true) }
            .toMutableList() as ArrayList<FileDirItem>

        when {
            fileDirItems.isEmpty() -> return
            fileDirItems.size == 1 -> {
                try {
                    toast(
                        String.format(
                            getString(org.fossify.commons.R.string.deleting_folder),
                            fileDirItems.first().name
                        )
                    )
                } catch (e: Exception) {
                    showErrorToast(e)
                }
            }

            else -> {
                val baseString = if (config.useRecycleBin && !config.tempSkipRecycleBin) {
                    org.fossify.commons.R.plurals.moving_items_into_bin
                } else {
                    org.fossify.commons.R.plurals.delete_items
                }

                toast(
                    msg = resources.getQuantityString(
                        baseString, fileDirItems.size, fileDirItems.size
                    )
                )
            }
        }

        val itemsToDelete = ArrayList<FileDirItem>()
        val filter = config.filterMedia
        val showHidden = config.shouldShowHidden
        fileDirItems.filter { it.isDirectory }.forEach {
            val files = File(it.path).listFiles()
            files?.filter {
                it.absolutePath.isMediaFile()
                        && (showHidden || !it.name.startsWith('.'))
                        && ((it.isImageFast() && filter and TYPE_IMAGES != 0)
                        || (it.isVideoFast() && filter and TYPE_VIDEOS != 0)
                        || (it.isGif() && filter and TYPE_GIFS != 0)
                        || (it.isRawFast() && filter and TYPE_RAWS != 0)
                        || (it.isSvg() && filter and TYPE_SVGS != 0))
            }?.mapTo(itemsToDelete) { it.toFileDirItem(applicationContext) }
        }

        if (config.useRecycleBin && !config.tempSkipRecycleBin) {
            val pathsToDelete = ArrayList<String>()
            itemsToDelete.mapTo(pathsToDelete) { it.path }

            movePathsInRecycleBin(pathsToDelete) {
                if (it) {
                    deleteFilteredFileDirItems(itemsToDelete, folders)
                } else {
                    toast(org.fossify.commons.R.string.unknown_error_occurred)
                }
            }
        } else {
            deleteFilteredFileDirItems(itemsToDelete, folders)
        }
    }

    private fun deleteFilteredFileDirItems(
        fileDirItems: ArrayList<FileDirItem>,
        folders: ArrayList<File>
    ) {
        val OTGPath = config.OTGPath
        deleteFiles(fileDirItems) {
            runOnUiThread {
                refreshItems()
            }

            ensureBackgroundThread {
                folders.filter { !getDoesFilePathExist(it.absolutePath, OTGPath) }.forEach {
                    directoryDB.deleteDirPath(it.absolutePath)
                }

                if (config.deleteEmptyFolders) {
                    folders.filter {
                        !it.absolutePath.isDownloadsFolder()
                                && it.isDirectory
                                && it.toFileDirItem(this).getProperFileCount(this, true) == 0
                    }
                        .forEach {
                            tryDeleteFileDirItem(it.toFileDirItem(this), true, true)
                        }
                }
            }
        }
    }

    private fun setupLayoutManager() {
        layoutRevision++
    }

    private fun createNewFolder() {
        FilePickerDialog(this, internalStoragePath, false, config.shouldShowHidden, false, true) {
            CreateNewFolderDialog(this, it) {
                config.tempFolderPath = it
                ensureBackgroundThread {
                    gotDirectories(addTempFolderIfNeeded(getCurrentlyDisplayedDirs()))
                }
            }
        }
    }

    private fun changeColumnCount() {
        val items = ArrayList<RadioItem>()
        for (i in 1..MAX_COLUMN_COUNT) {
            items.add(
                RadioItem(
                    id = i,
                    title = resources.getQuantityString(
                        org.fossify.commons.R.plurals.column_counts, i, i
                    )
                )
            )
        }

        val allMedia = rootDestination == RootDestination.ALL_MEDIA
        val currentColumnCount = if (allMedia) config.mediaColumnCnt else config.dirColumnCnt
        RadioGroupDialog(this, items, currentColumnCount) {
            val newColumnCount = it as Int
            if (currentColumnCount != newColumnCount) {
                if (allMedia) config.mediaColumnCnt = newColumnCount else config.dirColumnCnt = newColumnCount
                columnCountChanged()
            }
        }
    }

    private fun increaseColumnCount() {
        if (rootDestination == RootDestination.ALL_MEDIA) {
            config.mediaColumnCnt += 1
        } else {
            config.dirColumnCnt += 1
        }
        columnCountChanged()
    }

    private fun reduceColumnCount() {
        if (rootDestination == RootDestination.ALL_MEDIA) {
            config.mediaColumnCnt -= 1
        } else {
            config.dirColumnCnt -= 1
        }
        columnCountChanged()
    }

    private fun updateColumnCount(allMedia: Boolean, newCount: Int) {
        val clamped = newCount.coerceIn(1, MAX_COLUMN_COUNT)
        val current = if (allMedia) config.mediaColumnCnt else config.dirColumnCnt
        if (current == clamped) return
        if (allMedia) {
            config.mediaColumnCnt = clamped
            mStoredMediaColumnCnt = clamped
        } else {
            config.dirColumnCnt = clamped
            mStoredDirColumnCnt = clamped
        }
        columnCountChanged()
    }

    private fun columnCountChanged() {
        layoutRevision++
    }

    private fun isPickImageIntent(intent: Intent): Boolean {
        return isPickIntent(intent) && (hasImageContentData(intent) || isImageType(intent))
    }

    private fun isPickVideoIntent(intent: Intent): Boolean {
        return isPickIntent(intent) && (hasVideoContentData(intent) || isVideoType(intent))
    }

    private fun isPickIntent(intent: Intent): Boolean {
        return intent.action == Intent.ACTION_PICK
    }

    private fun isGetContentIntent(intent: Intent): Boolean {
        return intent.action == Intent.ACTION_GET_CONTENT && intent.type != null
    }

    private fun anyExtraMimeTypeStartingWith(intent: Intent, mimeTypePrefix: String): Boolean {
        return intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)
            ?.any { it.startsWith(mimeTypePrefix) } == true
    }

    private fun isGetImageContentIntent(intent: Intent): Boolean {
        return isGetContentIntent(intent)
                && (intent.type!!.startsWith("image/")
                || intent.type == Images.Media.CONTENT_TYPE
                || anyExtraMimeTypeStartingWith(intent, "image/"))
    }

    private fun isGetVideoContentIntent(intent: Intent): Boolean {
        return isGetContentIntent(intent)
                && (intent.type!!.startsWith("video/")
                || intent.type == Video.Media.CONTENT_TYPE
                || anyExtraMimeTypeStartingWith(intent, "video/"))
    }

    private fun isGetAnyContentIntent(intent: Intent): Boolean {
        return isGetContentIntent(intent) && intent.type == "*/*"
    }

    private fun isSetWallpaperIntent(intent: Intent?): Boolean {
        return intent?.action == Intent.ACTION_SET_WALLPAPER
    }

    private fun hasImageContentData(intent: Intent): Boolean {
        return intent.data == Images.Media.EXTERNAL_CONTENT_URI
                || intent.data == Images.Media.INTERNAL_CONTENT_URI
    }

    private fun hasVideoContentData(intent: Intent): Boolean {
        return intent.data == Video.Media.EXTERNAL_CONTENT_URI
                || intent.data == Video.Media.INTERNAL_CONTENT_URI
    }

    private fun isImageType(intent: Intent): Boolean {
        return (intent.type?.startsWith("image/") == true
                || intent.type == Images.Media.CONTENT_TYPE)
    }

    private fun isVideoType(intent: Intent): Boolean {
        return (intent.type?.startsWith("video/") == true
                || intent.type == Video.Media.CONTENT_TYPE)
    }

    private fun fillExtraOutput(resultData: Intent): Uri? {
        val file = File(resultData.data!!.path!!)
        var inputStream: InputStream? = null
        var outputStream: OutputStream? = null
        try {
            val output = intent.extras!!.get(MediaStore.EXTRA_OUTPUT) as Uri
            inputStream = FileInputStream(file)
            outputStream = contentResolver.openOutputStream(output)
            inputStream.copyTo(outputStream!!)
        } catch (e: SecurityException) {
            showErrorToast(e)
        } catch (ignored: FileNotFoundException) {
            return getFilePublicUri(file, BuildConfig.APPLICATION_ID)
        } finally {
            inputStream?.close()
            outputStream?.close()
        }

        return null
    }

    private fun fillPickedPaths(resultData: Intent, resultIntent: Intent) {
        val paths = resultData.extras!!.getStringArrayList(PICKED_PATHS)
        val uris = paths!!
            .map { getFilePublicUri(File(it), BuildConfig.APPLICATION_ID) } as ArrayList
        val clipData = ClipData(
            "Attachment",
            arrayOf("image/*", "video/*"),
            ClipData.Item(uris.removeAt(0))
        )

        uris.forEach {
            clipData.addItem(ClipData.Item(it))
        }

        resultIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        resultIntent.clipData = clipData
    }

    private fun fillIntentPath(resultData: Intent, resultIntent: Intent) {
        val data = resultData.data
        val path = if (data.toString().startsWith("/")) data.toString() else data!!.path
        val uri = getFilePublicUri(File(path!!), BuildConfig.APPLICATION_ID)
        val type = path.getMimeType()
        resultIntent.setDataAndTypeAndNormalize(uri, type)
        resultIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun itemClicked(path: String) {
        handleLockedFolderOpening(path) { success ->
            if (success) {
                Intent(this, MediaActivity::class.java).apply {
                    putExtra(SKIP_AUTHENTICATION, true)
                    putExtra(DIRECTORY, path)
                    handleMediaIntent(this)
                }
            }
        }
    }

    private fun handleMediaIntent(intent: Intent) {
        hideKeyboard()
        intent.apply {
            if (mIsSetWallpaperIntent) {
                putExtra(SET_WALLPAPER_INTENT, true)
                startActivityForResult(this, PICK_WALLPAPER)
            } else {
                putExtra(GET_IMAGE_INTENT, mIsPickImageIntent || mIsGetImageContentIntent)
                putExtra(GET_VIDEO_INTENT, mIsPickVideoIntent || mIsGetVideoContentIntent)
                putExtra(GET_ANY_INTENT, mIsGetAnyContentIntent)
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, mAllowPickingMultiple)
                startActivityForResult(this, PICK_MEDIA)
            }
        }
    }

    private fun gotDirectories(newDirs: ArrayList<Directory>) {
        mIsGettingDirs = false
        mShouldStopFetching = false

        // if hidden item showing is disabled but all Favorite items are hidden, hide the Favorites folder
        if (!config.shouldShowHidden) {
            val favoritesFolder = newDirs.firstOrNull { it.areFavorites() }
            if (
                favoritesFolder != null
                && favoritesFolder.tmb.getFilenameFromPath().startsWith('.')
            ) {
                newDirs.remove(favoritesFolder)
            }
        }

        val dirs = getSortedDirectories(newDirs)
        if (config.groupDirectSubfolders) {
            mDirs = dirs.clone() as ArrayList<Directory>
        }

        var isPlaceholderVisible = dirs.isEmpty()

        runOnUiThread {
            checkPlaceholderVisibility(dirs)
            setupAdapter(dirs.clone() as ArrayList<Directory>)
        }

        // cached folders have been loaded, recheck folders one by one starting with the first displayed
        mLastMediaFetcher?.shouldStop = true
        mLastMediaFetcher = MediaFetcher(applicationContext)
        val getImages = mIsPickImageIntent || mIsGetImageContentIntent
        val getVideos = mIsPickVideoIntent || mIsGetVideoContentIntent
        val getImagesOnly = getImages && !getVideos
        val getVideosOnly = getVideos && !getImages
        val favoritePaths = getFavoritePaths()
        val hiddenString = getString(R.string.hidden)
        val albumCovers = config.parseAlbumCovers()
        val includedFolders = config.includedFolders
        val noMediaFolders = getNoMediaFoldersSync()
        val tempFolderPath = config.tempFolderPath
        val getProperFileSize = config.directorySorting and SORT_BY_SIZE != 0
        val dirPathsToRemove = ArrayList<String>()
        val lastModifieds = mLastMediaFetcher!!.getLastModifieds()
        val dateTakens = mLastMediaFetcher!!.getDateTakens()

        if (
            config.showRecycleBinAtFolders
            && !config.showRecycleBinLast
            && !dirs.map { it.path }.contains(RECYCLE_BIN)
        ) {
            try {
                if (mediaDB.getDeletedMediaCount() > 0) {
                    val recycleBin = Directory().apply {
                        path = RECYCLE_BIN
                        name = getString(org.fossify.commons.R.string.recycle_bin)
                        location = LOCATION_INTERNAL
                    }

                    dirs.add(0, recycleBin)
                }
            } catch (ignored: Exception) {
            }
        }

        if (dirs.map { it.path }.contains(FAVORITES)) {
            if (mediaDB.getFavoritesCount() > 0) {
                val favorites = Directory().apply {
                    path = FAVORITES
                    name = getString(org.fossify.commons.R.string.favorites)
                    location = LOCATION_INTERNAL
                }

                dirs.add(0, favorites)
            }
        }

        // fetch files from MediaStore only, unless the app has the MANAGE_EXTERNAL_STORAGE permission on Android 11+
        val android11Files = mLastMediaFetcher?.getAndroid11FolderMedia(
            isPickImage = getImagesOnly,
            isPickVideo = getVideosOnly,
            favoritePaths = favoritePaths,
            getFavoritePathsOnly = false,
            getProperDateTaken = true,
            dateTakens = dateTakens
        )
        try {
            for (directory in dirs) {
                if (mShouldStopFetching || isDestroyed || isFinishing) {
                    return
                }

                val sorting = config.getFolderSorting(directory.path)
                val grouping = config.getFolderGrouping(directory.path)
                val getProperDateTaken = config.directorySorting and SORT_BY_DATE_TAKEN != 0
                        || sorting and SORT_BY_DATE_TAKEN != 0
                        || grouping and GROUP_BY_DATE_TAKEN_DAILY != 0
                        || grouping and GROUP_BY_DATE_TAKEN_MONTHLY != 0

                val getProperLastModified =
                    config.directorySorting and SORT_BY_DATE_MODIFIED != 0
                            || sorting and SORT_BY_DATE_MODIFIED != 0
                            || grouping and GROUP_BY_LAST_MODIFIED_DAILY != 0
                            || grouping and GROUP_BY_LAST_MODIFIED_MONTHLY != 0

                val curMedia = mLastMediaFetcher!!.getFilesFrom(
                    curPath = directory.path,
                    isPickImage = getImagesOnly,
                    isPickVideo = getVideosOnly,
                    getProperDateTaken = getProperDateTaken,
                    getProperLastModified = getProperLastModified,
                    getProperFileSize = getProperFileSize,
                    favoritePaths = favoritePaths,
                    getVideoDurations = false,
                    lastModifieds = lastModifieds,
                    dateTakens = dateTakens,
                    android11Files = android11Files
                )

                val newDir = if (curMedia.isEmpty()) {
                    if (directory.path != tempFolderPath) {
                        dirPathsToRemove.add(directory.path)
                    }
                    directory
                } else {
                    createDirectoryFromMedia(
                        path = directory.path,
                        curMedia = curMedia,
                        albumCovers = albumCovers,
                        hiddenString = hiddenString,
                        includedFolders = includedFolders,
                        getProperFileSize = getProperFileSize,
                        noMediaFolders = noMediaFolders
                    )
                }

                // we are looping through the already displayed folders looking for changes, do not do anything if nothing changed
                if (directory.copy(subfoldersCount = 0, subfoldersMediaCount = 0) == newDir) {
                    continue
                }

                directory.apply {
                    tmb = newDir.tmb
                    name = newDir.name
                    mediaCnt = newDir.mediaCnt
                    modified = newDir.modified
                    taken = newDir.taken
                    this@apply.size = newDir.size
                    types = newDir.types
                    sortValue = getDirectorySortingValue(curMedia, path, name, size, mediaCnt)
                }

                val dirsSnapshot = ArrayList(dirs)
                runOnUiThread { setupAdapter(dirsSnapshot) }

                // update directories and media files in the local db, delete invalid items. Intentionally creating a new thread
                updateDBDirectory(directory)
                if (!directory.isRecycleBin() && !directory.areFavorites()) {
                    Thread {
                        try {
                            mediaDB.insertAll(curMedia)
                        } catch (ignored: Exception) {
                        }
                    }.start()
                }

                if (!directory.isRecycleBin()) {
                    val curMediaPaths = curMedia.mapTo(HashSet(curMedia.size)) { it.path }
                    getCachedMedia(directory.path, getVideosOnly, getImagesOnly) {
                        val mediaToDelete = ArrayList<Medium>()
                        it.forEach {
                            val medium = it as? Medium
                            if (medium != null && !curMediaPaths.contains(medium.path)) {
                                mediaToDelete.add(medium)
                            }
                        }
                        if (mediaToDelete.isNotEmpty()) {
                            mediaDB.deleteMedia(*mediaToDelete.toTypedArray())
                        }
                    }
                }
            }

            if (dirPathsToRemove.isNotEmpty()) {
                val dirsToRemove = dirs.filter { dirPathsToRemove.contains(it.path) }
                dirsToRemove.forEach {
                    directoryDB.deleteDirPath(it.path)
                }
                dirs.removeAll(dirsToRemove)
                val dirsSnapshot = ArrayList(dirs)
                runOnUiThread { setupAdapter(dirsSnapshot) }
            }
        } catch (ignored: Exception) {
        }

        val foldersToScan = mLastMediaFetcher!!.getFoldersToScan()
        foldersToScan.remove(FAVORITES)
        foldersToScan.add(0, FAVORITES)
        if (config.showRecycleBinAtFolders) {
            if (foldersToScan.contains(RECYCLE_BIN)) {
                foldersToScan.remove(RECYCLE_BIN)
                foldersToScan.add(0, RECYCLE_BIN)
            } else {
                foldersToScan.add(0, RECYCLE_BIN)
            }
        } else {
            foldersToScan.remove(RECYCLE_BIN)
        }

        dirs.filterNot { it.path == RECYCLE_BIN || it.path == FAVORITES }.forEach {
            foldersToScan.remove(it.path)
        }

        // check the remaining folders which were not cached at all yet
        for (folder in foldersToScan) {
            if (mShouldStopFetching || isDestroyed || isFinishing) {
                return
            }

            val sorting = config.getFolderSorting(folder)
            val grouping = config.getFolderGrouping(folder)
            val getProperDateTaken = config.directorySorting and SORT_BY_DATE_TAKEN != 0
                    || sorting and SORT_BY_DATE_TAKEN != 0
                    || grouping and GROUP_BY_DATE_TAKEN_DAILY != 0
                    || grouping and GROUP_BY_DATE_TAKEN_MONTHLY != 0

            val getProperLastModified = config.directorySorting and SORT_BY_DATE_MODIFIED != 0
                    || sorting and SORT_BY_DATE_MODIFIED != 0
                    || grouping and GROUP_BY_LAST_MODIFIED_DAILY != 0
                    || grouping and GROUP_BY_LAST_MODIFIED_MONTHLY != 0

            val newMedia = mLastMediaFetcher!!.getFilesFrom(
                curPath = folder,
                isPickImage = getImagesOnly,
                isPickVideo = getVideosOnly,
                getProperDateTaken = getProperDateTaken,
                getProperLastModified = getProperLastModified,
                getProperFileSize = getProperFileSize,
                favoritePaths = favoritePaths,
                getVideoDurations = false,
                lastModifieds = lastModifieds,
                dateTakens = dateTakens,
                android11Files = android11Files
            )

            if (newMedia.isEmpty()) {
                continue
            }

            if (isPlaceholderVisible) {
                isPlaceholderVisible = false
                runOnUiThread {
                    setDestinationEmptyState(RootDestination.FOLDERS, null)
                }
            }

            val newDir = createDirectoryFromMedia(
                path = folder,
                curMedia = newMedia,
                albumCovers = albumCovers,
                hiddenString = hiddenString,
                includedFolders = includedFolders,
                getProperFileSize = getProperFileSize,
                noMediaFolders = noMediaFolders
            )
            dirs.add(newDir)
            val dirsSnapshot = ArrayList(dirs)
            runOnUiThread { setupAdapter(dirsSnapshot) }

            // make sure to create a new thread for these operations, dont just use the common bg thread
            Thread {
                try {
                    directoryDB.insert(newDir)
                    if (folder != RECYCLE_BIN && folder != FAVORITES) {
                        mediaDB.insertAll(newMedia)
                    }
                } catch (ignored: Exception) {
                }
            }.start()
        }

        mLoadedInitialPhotos = true
        if (config.appRunCount > 1) {
            checkLastMediaChanged()
        }

        runOnUiThread {
            refreshState = false
            checkPlaceholderVisibility(dirs)
        }

        checkInvalidDirectories(dirs)
        if (mDirs.size > 50) {
            excludeSpamFolders()
        }

        val excludedFolders = config.excludedFolders
        val everShownFolders = config.everShownFolders.toMutableSet() as HashSet<String>

        // do not add excluded folders and their subfolders at everShownFolders
        dirs.filter { dir ->
            return@filter !excludedFolders.any { dir.path.startsWith(it) }
        }.mapTo(everShownFolders) { it.path }

        try {
            // scan the internal storage from time to time for new folders
            if (config.appRunCount == 1 || config.appRunCount % 30 == 0) {
                everShownFolders.addAll(getFoldersWithMedia(config.internalStoragePath))
            }

            // catch some extreme exceptions like too many everShownFolders for storing, shouldnt really happen
            config.everShownFolders = everShownFolders
        } catch (e: Exception) {
            config.everShownFolders = HashSet()
        }

        mDirs = dirs.clone() as ArrayList<Directory>
    }

    private fun setAsDefaultFolder() {
        config.defaultFolder = ""
        layoutRevision++
    }

    private fun openDefaultFolder() {
        if (config.defaultFolder.isEmpty()) {
            return
        }

        val defaultDir = File(config.defaultFolder)

        if ((!defaultDir.exists() || !defaultDir.isDirectory) && (config.defaultFolder != RECYCLE_BIN && config.defaultFolder != FAVORITES)) {
            config.defaultFolder = ""
            return
        }

        Intent(this, MediaActivity::class.java).apply {
            putExtra(DIRECTORY, config.defaultFolder)
            handleMediaIntent(this)
        }
    }

    private fun checkPlaceholderVisibility(dirs: ArrayList<Directory>) {
        if (rootDestination != RootDestination.FOLDERS) return
        val visible = if (isSearchActive || searchQuery.isNotEmpty()) {
            dirs.filter { it.name.contains(searchQuery, true) }
        } else {
            dirs
        }
        if (visible.isNotEmpty() || !mLoadedInitialPhotos) {
            setDestinationEmptyState(RootDestination.FOLDERS, null)
            return
        }

        if (searchQuery.isNotEmpty()) {
            setDestinationEmptyState(
                RootDestination.FOLDERS,
                RootEmptyState(title = getString(R.string.no_search_matches, searchQuery)),
            )
        } else if (config.filterMedia == getDefaultFileFilter()) {
            if (isRPlus() && !isExternalStorageManager()) {
                setDestinationEmptyState(
                    RootDestination.FOLDERS,
                    RootEmptyState(title = getString(org.fossify.commons.R.string.no_items_found)),
                )
            } else {
                setDestinationEmptyState(
                    RootDestination.FOLDERS,
                    RootEmptyState(
                        title = getString(R.string.no_media_add_included),
                        actionLabel = getString(R.string.add_folder),
                        onAction = { showAddIncludedFolderDialog { refreshItems() } },
                    ),
                )
            }
        } else {
            setDestinationEmptyState(
                RootDestination.FOLDERS,
                RootEmptyState(
                    title = getString(R.string.no_media_with_filters),
                    actionLabel = getString(R.string.change_filters_underlined),
                    onAction = { showFilterMediaDialog() },
                ),
            )
        }
    }

    private fun setupAdapter(
        dirs: ArrayList<Directory>,
        textToSearch: String = searchQuery,
        forceRecreate: Boolean = false
    ) {
        mDirsIgnoringSearch = dirs
        val distinctDirs = dirs
            .distinctBy { it.path.getDistinctPath() }
            .toMutableList() as ArrayList<Directory>

        val sortedDirs = getSortedDirectories(distinctDirs)
        var dirsToShow = getDirsToShow(
            dirs = sortedDirs,
            allDirs = mDirs,
            currentPathPrefix = mCurrentPathPrefix
        ).clone() as ArrayList<Directory>

        if (textToSearch.isNotEmpty()) {
            dirsToShow = dirsToShow
                .filter { it.name.contains(textToSearch, true) }
                .sortedBy { !it.name.startsWith(textToSearch, true) }
                .toMutableList() as ArrayList
        }

        if (forceRecreate) {
            layoutRevision++
        }
        checkPlaceholderVisibility(dirsToShow)
        displayedDirs = dirsToShow
        layoutRevision++
    }

    private fun checkInvalidDirectories(dirs: ArrayList<Directory>) {
        val invalidDirs = ArrayList<Directory>()
        val OTGPath = config.OTGPath
        dirs.filter { !it.areFavorites() && !it.isRecycleBin() }.forEach {
            if (!getDoesFilePathExist(it.path, OTGPath)) {
                invalidDirs.add(it)
            } else if (it.path != config.tempFolderPath && (!isRPlus() || isExternalStorageManager())) {
                // avoid calling file.list() or listfiles() on Android 11+, it became way too slow
                val children = if (isPathOnOTG(it.path)) {
                    getOTGFolderChildrenNames(it.path)
                } else {
                    File(it.path).list()?.asList()
                }

                val hasMediaFile = children?.any {
                    it != null && (
                            it.isMediaFile()
                                    || (it.startsWith("img_", true)
                                    && File(it).isDirectory)
                            )
                } == true

                if (!hasMediaFile) {
                    invalidDirs.add(it)
                }
            }
        }

        if (getFavoritePaths().isEmpty()) {
            val favoritesFolder = dirs.firstOrNull { it.areFavorites() }
            if (favoritesFolder != null) {
                invalidDirs.add(favoritesFolder)
            }
        }

        if (config.useRecycleBin) {
            try {
                val binFolder = dirs.firstOrNull { it.path == RECYCLE_BIN }
                if (binFolder != null && mediaDB.getDeletedMedia().isEmpty()) {
                    invalidDirs.add(binFolder)
                }
            } catch (ignored: Exception) {
            }
        }

        if (invalidDirs.isNotEmpty()) {
            dirs.removeAll(invalidDirs)
            val dirsSnapshot = ArrayList(dirs)
            runOnUiThread { setupAdapter(dirsSnapshot) }
            invalidDirs.forEach {
                try {
                    directoryDB.deleteDirPath(it.path)
                } catch (ignored: Exception) {
                }
            }
        }
    }

    private fun getCurrentlyDisplayedDirs() = ArrayList(displayedDirs)

    private fun setupLatestMediaId() {
        ensureBackgroundThread {
            if (hasPermission(PERMISSION_READ_STORAGE)) {
                mLatestMediaId = getLatestMediaId()
                mLatestMediaDateId = getLatestMediaByDateId()
            }
        }
    }

    private fun checkLastMediaChanged() {
        if (isDestroyed) {
            return
        }

        mLastMediaHandler.postDelayed({
            ensureBackgroundThread {
                val mediaId = getLatestMediaId()
                val mediaDateId = getLatestMediaByDateId()
                if (mLatestMediaId != mediaId || mLatestMediaDateId != mediaDateId) {
                    mLatestMediaId = mediaId
                    mLatestMediaDateId = mediaDateId
                    runOnUiThread {
                        getDirectories()
                    }
                } else {
                    mLastMediaHandler.removeCallbacksAndMessages(null)
                    checkLastMediaChanged()
                }
            }
        }, LAST_MEDIA_CHECK_PERIOD)
    }

    private fun checkRecycleBinItems() {
        if (config.useRecycleBin && config.lastBinCheck < System.currentTimeMillis() - DAY_SECONDS * 1000) {
            config.lastBinCheck = System.currentTimeMillis()
            Handler().postDelayed({
                ensureBackgroundThread {
                    try {
                        val filesToDelete = mediaDB.getOldRecycleBinItems(
                            System.currentTimeMillis() - MONTH_MILLISECONDS
                        )
                        filesToDelete.forEach {
                            if (File(it.path.replaceFirst(RECYCLE_BIN, recycleBinPath)).delete()) {
                                mediaDB.deleteMediumPath(it.path)
                            }
                        }
                    } catch (e: Exception) {
                    }
                }
            }, 3000L)
        }
    }

    // exclude probably unwanted folders, for example facebook stickers are split between hundreds of separate folders like
    // /storage/emulated/0/Android/data/com.facebook.orca/files/stickers/175139712676531/209575122566323
    // /storage/emulated/0/Android/data/com.facebook.orca/files/stickers/497837993632037/499671223448714
    private fun excludeSpamFolders() {
        ensureBackgroundThread {
            try {
                val internalPath = internalStoragePath
                val checkedPaths = ArrayList<String>()
                val oftenRepeatedPaths = ArrayList<String>()
                val paths = mDirs
                    .map { it.path.removePrefix(internalPath) }
                    .toMutableList() as ArrayList<String>
                paths.forEach {
                    val parts = it.split("/")
                    var currentString = ""
                    for (i in 0 until parts.size) {
                        currentString += "${parts[i]}/"

                        if (!checkedPaths.contains(currentString)) {
                            val cnt = paths.count { it.startsWith(currentString) }
                            if (cnt > 50 && currentString.startsWith("/Android/data", true)) {
                                oftenRepeatedPaths.add(currentString)
                            }
                        }

                        checkedPaths.add(currentString)
                    }
                }

                val substringToRemove = oftenRepeatedPaths.filter {
                    val path = it
                    it == "/" || oftenRepeatedPaths.any { it != path && it.startsWith(path) }
                }

                oftenRepeatedPaths.removeAll(substringToRemove)
                val OTGPath = config.OTGPath
                oftenRepeatedPaths.forEach {
                    val file = File("$internalPath/$it")
                    if (getDoesFilePathExist(file.absolutePath, OTGPath)) {
                        config.addExcludedFolder(file.absolutePath)
                    }
                }
            } catch (e: Exception) {
            }
        }
    }

    private fun getFoldersWithMedia(path: String): HashSet<String> {
        val folders = HashSet<String>()
        try {
            val files = File(path).listFiles()
            if (files != null) {
                files.sortBy { !it.isDirectory }
                for (file in files) {
                    if (file.isDirectory && !file.startsWith("${config.internalStoragePath}/Android")) {
                        folders.addAll(getFoldersWithMedia(file.absolutePath))
                    } else if (file.isFile && file.isMediaFile()) {
                        folders.add(file.parent ?: "")
                        break
                    }
                }
            }
        } catch (ignored: Exception) {
        }

        return folders
    }

    override fun refreshItems() {
        getDirectories()
    }

    override fun recheckPinnedFolders() {
        ensureBackgroundThread {
            gotDirectories(movePinnedDirectoriesToFront(getCurrentlyDisplayedDirs()))
        }
    }

    override fun updateDirectories(directories: ArrayList<Directory>) {
        ensureBackgroundThread {
            storeDirectoryItems(directories)
            removeInvalidDBDirectories()
        }
    }

    private fun checkWhatsNewDialog() {
        arrayListOf<Release>().apply {
            checkWhatsNew(this, BuildConfig.VERSION_CODE)
        }
    }

    override fun tryDeleteFiles(fileDirItems: ArrayList<FileDirItem>, skipRecycleBin: Boolean) {
        val filtered = fileDirItems.filter { it.path.isMediaFile() } as ArrayList
        if (filtered.isEmpty()) return
        deleteFiles(filtered) {
            if (!it) {
                toast(org.fossify.commons.R.string.unknown_error_occurred)
                return@deleteFiles
            }
            loadRootAllMedia()
        }
    }

    override fun selectedPaths(paths: ArrayList<String>) {
        // Root browsing is not a picker; selection is handled by the concrete activity.
    }

    override fun updateMediaGridDecoration(media: ArrayList<ThumbnailItem>) {
        layoutRevision++
    }
}
