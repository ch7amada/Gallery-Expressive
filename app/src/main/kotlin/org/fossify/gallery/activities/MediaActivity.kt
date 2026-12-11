package org.fossify.gallery.activities

import android.app.WallpaperManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.view.ViewGroup
import android.widget.RelativeLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.core.net.toUri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.SimpleTarget
import com.bumptech.glide.request.transition.Transition
import org.fossify.commons.dialogs.CreateNewFolderDialog
import org.fossify.commons.dialogs.RadioGroupDialog
import org.fossify.commons.extensions.appLockManager
import org.fossify.commons.extensions.areSystemAnimationsEnabled
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.deleteFiles
import org.fossify.commons.extensions.ensureBasePadding
import org.fossify.commons.extensions.getDoesFilePathExist
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.commons.extensions.getIsPathDirectory
import org.fossify.commons.extensions.getLatestMediaByDateId
import org.fossify.commons.extensions.getLatestMediaId
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.getTimeFormat
import org.fossify.commons.extensions.handleHiddenFolderPasswordProtection
import org.fossify.commons.extensions.handleLockedFolderOpening
import org.fossify.commons.extensions.hideKeyboard
import org.fossify.commons.extensions.isExternalStorageManager
import org.fossify.commons.extensions.isGone
import org.fossify.commons.extensions.isMediaFile
import org.fossify.commons.extensions.isVideoFast
import org.fossify.commons.extensions.isVisible
import org.fossify.commons.extensions.isDynamicTheme
import org.fossify.commons.extensions.recycleBinPath
import org.fossify.commons.extensions.showErrorToast
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.FAVORITES
import org.fossify.commons.helpers.IS_FROM_GALLERY
import org.fossify.commons.helpers.REQUEST_EDIT_IMAGE
import org.fossify.commons.helpers.SORT_BY_RANDOM
import org.fossify.commons.helpers.VIEW_TYPE_GRID
import org.fossify.commons.helpers.VIEW_TYPE_LIST
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.helpers.isRPlus
import org.fossify.commons.models.FileDirItem
import org.fossify.commons.models.RadioItem
import org.fossify.commons.views.MyGridLayoutManager
import org.fossify.commons.views.MyRecyclerView
import org.fossify.gallery.R
import org.fossify.gallery.adapters.MediaAdapter
import org.fossify.gallery.asynctasks.GetMediaAsynctask
import org.fossify.gallery.databases.GalleryDatabase
import org.fossify.gallery.dialogs.ChangeGroupingDialog
import org.fossify.gallery.dialogs.ChangeSortingDialog
import org.fossify.gallery.dialogs.ChangeViewTypeDialog
import org.fossify.gallery.dialogs.FilterMediaDialog
import org.fossify.gallery.dialogs.GrantAllFilesDialog
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.deleteDBPath
import org.fossify.gallery.extensions.directoryDB
import org.fossify.gallery.extensions.emptyAndDisableTheRecycleBin
import org.fossify.gallery.extensions.emptyTheRecycleBin
import org.fossify.gallery.extensions.favoritesDB
import org.fossify.gallery.extensions.getCachedMedia
import org.fossify.gallery.extensions.getHumanizedFilename
import org.fossify.gallery.extensions.isDownloadsFolder
import org.fossify.gallery.extensions.launchAbout
import org.fossify.gallery.extensions.launchCamera
import org.fossify.gallery.extensions.launchSettings
import org.fossify.gallery.extensions.launchGesturePlayer
import org.fossify.gallery.extensions.mediaDB
import org.fossify.gallery.extensions.movePathsInRecycleBin
import org.fossify.gallery.extensions.openPath
import org.fossify.gallery.extensions.openRecycleBin
import org.fossify.gallery.extensions.restoreRecycleBinPaths
import org.fossify.gallery.extensions.showRecycleBinEmptyingDialog
import org.fossify.gallery.extensions.showRestoreConfirmationDialog
import org.fossify.gallery.extensions.tryDeleteFileDirItem
import org.fossify.gallery.extensions.updateWidgets
import org.fossify.gallery.helpers.DIRECTORY
import org.fossify.gallery.helpers.GET_ANY_INTENT
import org.fossify.gallery.helpers.GET_IMAGE_INTENT
import org.fossify.gallery.helpers.GET_VIDEO_INTENT
import org.fossify.gallery.helpers.GridSpacingItemDecoration
import org.fossify.gallery.helpers.IS_IN_RECYCLE_BIN
import org.fossify.gallery.helpers.MAX_COLUMN_COUNT
import org.fossify.gallery.helpers.MediaFetcher
import org.fossify.gallery.helpers.PATH
import org.fossify.gallery.helpers.PICKED_PATHS
import org.fossify.gallery.helpers.RECYCLE_BIN
import org.fossify.gallery.helpers.SET_WALLPAPER_INTENT
import org.fossify.gallery.helpers.SHOW_ALL
import org.fossify.gallery.helpers.SHOW_FAVORITES
import org.fossify.gallery.helpers.SHOW_RECYCLE_BIN
import org.fossify.gallery.helpers.SHOW_TEMP_HIDDEN_DURATION
import org.fossify.gallery.helpers.SKIP_AUTHENTICATION
import org.fossify.gallery.helpers.SLIDESHOW_START_ON_ENTER
import org.fossify.gallery.helpers.VIDEO_PLAYER_APP
import org.fossify.gallery.helpers.VIDEO_PLAYER_SYSTEM
import org.fossify.gallery.helpers.VIEWER_SEARCH_QUERY
import org.fossify.gallery.helpers.getDefaultFileFilter
import org.fossify.gallery.interfaces.MediaOperationsListener
import org.fossify.gallery.models.Medium
import org.fossify.gallery.models.ThumbnailItem
import org.fossify.gallery.ui.GalleryAction
import org.fossify.gallery.ui.browse.BrowseSelectionToolbar
import org.fossify.gallery.ui.browse.MediaBrowseGrid
import org.fossify.gallery.ui.browse.MediaGridStyle
import org.fossify.gallery.ui.browse.RecentPhotosCarousel
import org.fossify.gallery.ui.browse.RootBrowseScreen
import org.fossify.gallery.ui.browse.RootDestination
import org.fossify.gallery.ui.browse.recentPhotoPreview
import org.fossify.gallery.ui.theme.GalleryExpressiveTheme
import java.io.File
import java.io.IOException

class MediaActivity : SimpleActivity(), MediaOperationsListener {
    override var isSearchBarEnabled = true
    
    private val LAST_MEDIA_CHECK_PERIOD = 3000L

    private var mPath = ""
    private var mIsGetImageIntent = false
    private var mIsGetVideoIntent = false
    private var mIsGetAnyIntent = false
    private var mIsGettingMedia = false
    private var mAllowPickingMultiple = false
    private var mShowAll = false
    private var mLoadedInitialPhotos = false
    private var mShowLoadingIndicator = true
    private var mWasFullscreenViewOpen = false
    private var mLastSearchedText = ""
    private var mLatestMediaId = 0L
    private var mLatestMediaDateId = 0L
    private var mMediaGridBaseBottomPadding = 0
    private var mLastMediaHandler = Handler()
    private var mTempShowHiddenHandler = Handler()
    private var mCurrAsyncTask: GetMediaAsynctask? = null

    private var mStoredAnimateGifs = true
    private var mStoredCropThumbnails = true
    private var mStoredScrollHorizontally = true
    private var mStoredShowFileTypes = true
    private var mStoredRoundedCorners = false
    private var mStoredMarkFavoriteItems = true
    private var mStoredTextColor = 0
    private var mStoredPrimaryColor = 0
    private var mStoredThumbnailSpacing = 0
    private var mStoredMediaColumnCnt = 0


    private var displayedMedia by mutableStateOf<List<ThumbnailItem>>(emptyList())
    private var queryState by mutableStateOf("")
    private var displayedSearchQuery = ""
    private var searchActiveState by mutableStateOf(false)
    private var refreshState by mutableStateOf(false)
    private var loadingState by mutableStateOf(true)
    private var emptyTitleState by mutableStateOf<String?>(null)
    private var emptyBodyState by mutableStateOf<String?>(null)
    private var emptyActionState by mutableStateOf<String?>(null)
    private var emptyActionCallback: (() -> Unit)? = null
    private var layoutRevision by mutableIntStateOf(0)
    private var selectedMediaKeys by mutableStateOf<Set<Int>>(emptySet())
    private var searchGeneration = 0
    private var mediaScroll: org.fossify.gallery.ui.browse.GridScroll? = null
    private var searchMediaScroll: org.fossify.gallery.ui.browse.GridScroll? = null

    private val mediaSelectionActions by lazy {
        org.fossify.gallery.adapters.MediaSelectionActions(
            activity = this,
            listener = this,
            isAGetIntent = mIsGetImageIntent || mIsGetVideoIntent || mIsGetAnyIntent,
            allowMultiplePicks = mAllowPickingMultiple,
            path = mPath,
            selectedItemsProvider = { selectedMediaItems() },
            remainingMediaProvider = { ArrayList(displayedMedia) },
            onMediaDeleted = { removed ->
                mMedia.removeAll(removed)
                displayedMedia = displayedMedia.filterNot { removed.contains(it) }
                selectedMediaKeys = emptySet()
                layoutRevision++
            },
            onSelectAll = { selectedMediaKeys = displayedMedia.filterIsInstance<Medium>().map { it.path.hashCode() }.toSet() },
            finishSelection = { selectedMediaKeys = emptySet() },
        )
    }

    companion object {
        var mMedia = ArrayList<ThumbnailItem>()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        intent.apply {
            mIsGetImageIntent = getBooleanExtra(GET_IMAGE_INTENT, false)
            mIsGetVideoIntent = getBooleanExtra(GET_VIDEO_INTENT, false)
            mIsGetAnyIntent = getBooleanExtra(GET_ANY_INTENT, false)
            mAllowPickingMultiple = getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
        }

        try {
            mPath = intent.getStringExtra(DIRECTORY) ?: ""
        } catch (e: Exception) {
            showErrorToast(e)
            finish()
            return
        }

        storeStateVariables()
        mMedia = ArrayList()

        setContent {
            GalleryExpressiveTheme {
                MediaBrowseContent()
            }
        }

        if (mShowAll) {
            registerFileUpdateListener()
        }

        updateWidgets()
    }

    @Composable
    private fun MediaBrowseContent() {
        val revision = layoutRevision
        val mediaCount = remember(displayedMedia) { displayedMedia.count { it is Medium } }
        BackHandler(enabled = selectedMediaKeys.isNotEmpty()) {
            selectedMediaKeys = emptySet()
        }
        val canSwitchRoot = !mIsGetImageIntent && !mIsGetVideoIntent && !mIsGetAnyIntent &&
                !isSetWallpaperIntent() && mPath != RECYCLE_BIN && !config.temporarilyShowHidden &&
                !config.temporarilyShowExcluded && !searchActiveState
        val viewType = config.getFolderViewType(if (mShowAll) SHOW_ALL else mPath)
        val isListView = viewType == VIEW_TYPE_LIST
        val horizontal = config.scrollHorizontally && viewType == VIEW_TYPE_GRID
        val columnCount = if (isListView) 1 else config.mediaColumnCnt
        val renderMedia = displayedMedia
        val recentPreview = remember(displayedMedia, mShowAll, searchActiveState, queryState, horizontal) {
            if (mShowAll && !searchActiveState && queryState.isEmpty() && !horizontal) {
                recentPhotoPreview(displayedMedia)
            } else {
                null
            }
        }
        val style = remember(isListView, horizontal, revision) {
            MediaGridStyle(
                list = isListView,
                horizontal = horizontal,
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
        val selectionBar: (@Composable () -> Unit)? = if (selectedMediaKeys.isNotEmpty()) {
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

        RootBrowseScreen(
            selectedDestination = if (mShowAll) RootDestination.ALL_MEDIA else RootDestination.FOLDERS,
            showNavigation = canSwitchRoot && mShowAll && !searchActiveState,
            onFolders = { switchToRoot(folders = true) },
            onAllMedia = { switchToRoot(folders = false) },
            onNavigateUp = if (!mShowAll) ({ performDefaultBack() }) else null,
            title = getDirectoryName(),
            countLabel = resources.getQuantityString(org.fossify.commons.R.plurals.items, mediaCount, mediaCount),
            query = queryState,
            onQueryChange = { text ->
                queryState = text
                searchQueryChanged(text)
            },
            searchActive = searchActiveState,
            onSearchActiveChange = { active ->
                searchActiveState = active
                if (!active) {
                    queryState = ""
                    searchQueryChanged("")
                }
            },
            searchHint = if (mShowAll) {
                getString(org.fossify.commons.R.string.search_files)
            } else {
                getString(org.fossify.commons.R.string.search_in_placeholder, getDirectoryName())
            },
            onSearch = { hideKeyboard() },
            actions = mediaActions(),
            emptyTitle = emptyTitleState,
            emptyBody = emptyBodyState,
            emptyActionLabel = emptyActionState,
            onEmptyAction = emptyActionCallback,
            gridContent = { _, modifier, topPadding, bottomClearance ->
                revision
                key(viewType, searchActiveState, queryState.isEmpty()) {
                    MediaBrowseGrid(
                        items = renderMedia,
                        style = style,
                        columnCount = columnCount,
                        selectedKeys = selectedMediaKeys,
                        initialScroll = if (searchActiveState || queryState.isNotEmpty()) searchMediaScroll else mediaScroll,
                        onScrollChanged = {
                            if (searchActiveState || queryState.isNotEmpty()) searchMediaScroll = it else mediaScroll = it
                        },
                        onItemClick = { medium ->
                            if (selectedMediaKeys.isEmpty()) itemClicked(medium.path) else toggleMediaSelection(medium)
                        },
                        onItemLongClick = { toggleMediaSelection(it) },
                        isRefreshing = refreshState,
                        pullToRefresh = config.enablePullToRefresh,
                        onRefresh = {
                            if (!mIsGettingMedia) {
                                refreshState = true
                                getMedia()
                            }
                        },
                        bottomPadding = bottomClearance + if (selectedMediaKeys.isNotEmpty()) 84.dp else 12.dp,
                        topPadding = topPadding,
                        selectionBarBottomPadding = bottomClearance,
                        modifier = modifier,
                        recentStrip = recentPreview?.takeIf { it.photos.isNotEmpty() }?.let { preview ->
                            {
                                RecentPhotosCarousel(
                                    preview = preview,
                                    style = style,
                                    selectedKeys = selectedMediaKeys,
                                    onItemClick = { medium ->
                                        if (selectedMediaKeys.isEmpty()) itemClicked(medium.path) else toggleMediaSelection(medium)
                                    },
                                    onItemLongClick = { toggleMediaSelection(it) },
                                )
                            }
                        },
                        selectionBar = selectionBar,
                        onColumnCountChange = { updateMediaColumnCount(it) },
                    )
                }
            },
        )
    }

    private fun selectedMediaItems(): ArrayList<Medium> {
        return displayedMedia.filterIsInstance<Medium>().filter { selectedMediaKeys.contains(it.path.hashCode()) } as ArrayList<Medium>
    }

    private fun toggleMediaSelection(medium: Medium) {
        val key = medium.path.hashCode()
        selectedMediaKeys = if (selectedMediaKeys.contains(key)) selectedMediaKeys - key else selectedMediaKeys + key
    }

    private fun mediaActions(): List<GalleryAction> = arrayListOf(
        GalleryAction(getString(org.fossify.commons.R.string.search), Icons.Rounded.Search) {
            searchActiveState = true
        },
        GalleryAction(getString(org.fossify.commons.R.string.sort_by), Icons.Rounded.Sort) { showSortingDialog() },
        GalleryAction(
            label = getString(R.string.filter_media),
            icon = Icons.Rounded.FilterAlt,
            active = config.filterMedia != getDefaultFileFilter() || (mShowAll && config.allMediaFolderFilterEnabled),
        ) { showFilterMediaDialog() },
        GalleryAction(getString(org.fossify.commons.R.string.change_view_type), Icons.Rounded.GridView) { changeViewType() },
        GalleryAction(getString(R.string.group_by), Icons.Rounded.Folder) { showGroupByDialog() },
        GalleryAction(getString(org.fossify.commons.R.string.column_count), Icons.Rounded.Add) { changeColumnCount() },
        GalleryAction(getString(R.string.open_camera), Icons.Rounded.PhotoCamera) { launchCamera() },
        GalleryAction(getString(org.fossify.commons.R.string.create_new_folder), Icons.Rounded.CreateNewFolder) { createNewFolder() },
        GalleryAction(getString(R.string.slideshow), Icons.Rounded.Slideshow) { startSlideshow() },
        GalleryAction(getString(org.fossify.commons.R.string.recycle_bin), Icons.Rounded.Delete) { openRecycleBin() },
        GalleryAction(getString(org.fossify.commons.R.string.settings), Icons.Rounded.Settings) { launchSettings() },
        GalleryAction(getString(org.fossify.commons.R.string.about), Icons.Rounded.Info) { launchAbout() },
    )

    private fun switchToRoot(folders: Boolean) {
        config.showAll = !folders
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        )
        finish()
    }

    override fun onStart() {
        super.onStart()
        mTempShowHiddenHandler.removeCallbacksAndMessages(null)
    }

    override fun onResume() {
        super.onResume()
        if (mStoredAnimateGifs != config.animateGifs || mStoredCropThumbnails != config.cropThumbnails) {
            layoutRevision++
        }

        if (mStoredScrollHorizontally != config.scrollHorizontally) {
            mLoadedInitialPhotos = false
            layoutRevision++
            getMedia()
        }

        if (mStoredShowFileTypes != config.showThumbnailFileTypes) {
            layoutRevision++
        }

        if (mStoredTextColor != getProperTextColor()) {
            layoutRevision++
        }

        if (mStoredPrimaryColor != getProperPrimaryColor()) {
            layoutRevision++
        }

        if (mStoredMediaColumnCnt != config.mediaColumnCnt) {
            mStoredMediaColumnCnt = config.mediaColumnCnt
            layoutRevision++
        }

        if (
            mStoredThumbnailSpacing != config.thumbnailSpacing
            || mStoredRoundedCorners != config.fileRoundedCorners
            || mStoredMarkFavoriteItems != config.markFavoriteItems
        ) {
            layoutRevision++
            setupAdapter()
        }

        // do not refresh Random sorted files after opening a fullscreen image and going Back
        val isRandomSorting = config.getFolderSorting(mPath) and SORT_BY_RANDOM != 0
        if (mMedia.isEmpty() || !isRandomSorting || (isRandomSorting && !mWasFullscreenViewOpen)) {
            if (shouldSkipAuthentication()) {
                tryLoadGallery()
            } else {
                handleLockedFolderOpening(mPath) { success ->
                    if (success) {
                        tryLoadGallery()
                    } else {
                        finish()
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        mIsGettingMedia = false
        refreshState = false
        storeStateVariables()
        mLastMediaHandler.removeCallbacksAndMessages(null)

        if (!mMedia.isEmpty()) {
            mCurrAsyncTask?.stopFetching()
        }
    }

    override fun onStop() {
        super.onStop()

        if (config.temporarilyShowHidden || config.tempSkipDeleteConfirmation) {
            mTempShowHiddenHandler.postDelayed({
                config.temporarilyShowHidden = false
                config.tempSkipDeleteConfirmation = false
                config.tempSkipRecycleBin = false
            }, SHOW_TEMP_HIDDEN_DURATION)
        } else {
            mTempShowHiddenHandler.removeCallbacksAndMessages(null)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (mShowAll && !isChangingConfigurations) {
            config.temporarilyShowHidden = false
            config.tempSkipDeleteConfirmation = false
            config.tempSkipRecycleBin = false
            unregisterFileUpdateListener()
            GalleryDatabase.destroyInstance()
        }

        mTempShowHiddenHandler.removeCallbacksAndMessages(null)
    }

    override fun onBackPressedCompat(): Boolean {
        return if (searchActiveState || queryState.isNotEmpty()) {
            searchActiveState = false
            queryState = ""
            searchQueryChanged("")
            true
        } else {
            if (mShowAll) {
                appLockManager.lock()
            }
            false
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, resultData: Intent?) {
        if (requestCode == REQUEST_EDIT_IMAGE) {
            if (resultCode == RESULT_OK && resultData != null) {
                mMedia.clear()
                refreshItems()
            }
        }
        super.onActivityResult(requestCode, resultCode, resultData)
    }

    private fun startSlideshow() {
        if (mMedia.isNotEmpty()) {
            hideKeyboard()
            Intent(this, ViewPagerActivity::class.java).apply {
                val item = mMedia.firstOrNull { it is Medium } as? Medium ?: return
                putExtra(SKIP_AUTHENTICATION, shouldSkipAuthentication())
                putExtra(PATH, item.path)
                putExtra(SHOW_ALL, mShowAll)
                putExtra(SLIDESHOW_START_ON_ENTER, true)
                startActivity(this)
            }
        }
    }

    private fun storeStateVariables() {
        mStoredTextColor = getProperTextColor()
        mStoredPrimaryColor = getProperPrimaryColor()
        config.apply {
            mStoredAnimateGifs = animateGifs
            mStoredCropThumbnails = cropThumbnails
            mStoredScrollHorizontally = scrollHorizontally
            mStoredShowFileTypes = showThumbnailFileTypes
            mStoredMarkFavoriteItems = markFavoriteItems
            mStoredThumbnailSpacing = thumbnailSpacing
            mStoredRoundedCorners = fileRoundedCorners
            mStoredMediaColumnCnt = mediaColumnCnt
            mShowAll = mPath.isEmpty()
        }
    }

    private fun searchQueryChanged(text: String) {
        mLastSearchedText = text
        val generation = ++searchGeneration
        if (text.isEmpty()) {
            val allItems = ArrayList(mMedia)
            runOnUiThread {
                if (generation != searchGeneration) return@runOnUiThread
                emptyTitleState = null
                emptyBodyState = null
                displayedSearchQuery = ""
                displayedMedia = allItems
            }
            return
        }
        val source = ArrayList(mMedia)
        ensureBackgroundThread {
            try {
                val filtered = source
                    .filter { it is Medium && it.name.contains(text, true) } as ArrayList
                filtered.sortBy { it is Medium && !it.name.startsWith(text, true) }
                val grouped = MediaFetcher(applicationContext).groupMedia(
                    media = filtered as ArrayList<Medium>, path = mPath
                )
                if (generation != searchGeneration) return@ensureBackgroundThread
                runOnUiThread {
                    if (generation != searchGeneration) return@runOnUiThread
                    if (grouped.isEmpty()) {
                        emptyTitleState = getString(R.string.no_search_matches, text)
                        emptyBodyState = null
                        emptyActionState = null
                        emptyActionCallback = null
                    } else {
                        emptyTitleState = null
                        emptyBodyState = null
                    }
                    displayedSearchQuery = text
                    displayedMedia = grouped
                }
            } catch (ignored: Exception) {
            }
        }
    }

    private fun tryLoadGallery() {
        requestMediaPermissions {
            if (mShowLoadingIndicator) {
                loadingState = true
                mShowLoadingIndicator = false
            }

            getMedia()
            setupLayoutManager()
        }
    }

    private fun getDirectoryName() = when (mPath) {
        FAVORITES -> getString(org.fossify.commons.R.string.favorites)
        RECYCLE_BIN -> getString(org.fossify.commons.R.string.recycle_bin)
        config.OTGPath -> getString(org.fossify.commons.R.string.usb)
        else -> getHumanizedFilename(mPath)
    }

    private fun setupAdapter() {
        if (!mShowAll && isDirEmpty()) {
            return
        }
        if (mLastSearchedText.isEmpty()) {
            displayedSearchQuery = ""
            displayedMedia = ArrayList(mMedia)
            layoutRevision++
        } else {
            searchQueryChanged(mLastSearchedText)
        }
    }

    private fun checkLastMediaChanged() {
        if (isDestroyed || config.getFolderSorting(mPath) and SORT_BY_RANDOM != 0) {
            return
        }

        mLastMediaHandler.removeCallbacksAndMessages(null)
        mLastMediaHandler.postDelayed({
            ensureBackgroundThread {
                val mediaId = getLatestMediaId()
                val mediaDateId = getLatestMediaByDateId()
                if (mLatestMediaId != mediaId || mLatestMediaDateId != mediaDateId) {
                    mLatestMediaId = mediaId
                    mLatestMediaDateId = mediaDateId
                    runOnUiThread {
                        getMedia()
                    }
                } else {
                    checkLastMediaChanged()
                }
            }
        }, LAST_MEDIA_CHECK_PERIOD)
    }

    private fun showSortingDialog() {
        ChangeSortingDialog(this, false, true, mPath) {
            mLoadedInitialPhotos = false
            getMedia()
        }
    }

    private fun showFilterMediaDialog() {
        FilterMediaDialog(this, showFolderFilter = mShowAll) {
            layoutRevision++
            mLoadedInitialPhotos = false
            refreshState = true
            getMedia()
        }
    }

    private fun emptyRecycleBin() {
        showRecycleBinEmptyingDialog {
            emptyTheRecycleBin {
                finish()
            }
        }
    }

    private fun emptyAndDisableRecycleBin() {
        showRecycleBinEmptyingDialog {
            emptyAndDisableTheRecycleBin {
                finish()
            }
        }
    }

    private fun restoreAllFiles() {
        val paths = mMedia.filter { it is Medium }.map { (it as Medium).path } as ArrayList<String>
        showRestoreConfirmationDialog(paths.size) {
            restoreRecycleBinPaths(paths) {
                ensureBackgroundThread {
                    directoryDB.deleteDirPath(RECYCLE_BIN)
                }
                finish()
            }
        }
    }

    private fun toggleFilenameVisibility() {
        config.displayFileNames = !config.displayFileNames
        layoutRevision++
    }

    private fun switchToFolderView() {
        hideKeyboard()
        config.showAll = false
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun changeViewType() {
        ChangeViewTypeDialog(this, false, mPath) {
            layoutRevision++
            setupAdapter()
        }
    }

    private fun showGroupByDialog() {
        ChangeGroupingDialog(this, mPath) {
            mLoadedInitialPhotos = false
            getMedia()
        }
    }

    private fun deleteDirectoryIfEmpty() {
        if (config.deleteEmptyFolders) {
            val fileDirItem = FileDirItem(mPath, mPath.getFilenameFromPath(), true)
            if (!fileDirItem.isDownloadsFolder() && fileDirItem.isDirectory) {
                ensureBackgroundThread {
                    if (fileDirItem.getProperFileCount(this, true) == 0) {
                        tryDeleteFileDirItem(fileDirItem, true, true)
                    }
                }
            }
        }
    }

    private fun getMedia() {
        if (mIsGettingMedia) {
            return
        }

        mIsGettingMedia = true
        if (mLoadedInitialPhotos) {
            startAsyncTask()
        } else {
            getCachedMedia(
                mPath,
                mIsGetVideoIntent && !mIsGetImageIntent,
                mIsGetImageIntent && !mIsGetVideoIntent
            ) {
                if (it.isEmpty()) {
                    runOnUiThread {
                        refreshState = true
                    }
                } else {
                    gotMedia(it, true)
                }
                startAsyncTask()
            }
        }

        mLoadedInitialPhotos = true
    }

    private fun startAsyncTask() {
        mCurrAsyncTask?.stopFetching()
        mCurrAsyncTask = GetMediaAsynctask(
            context = applicationContext,
            mPath = mPath,
            isPickImage = mIsGetImageIntent && !mIsGetVideoIntent,
            isPickVideo = mIsGetVideoIntent && !mIsGetImageIntent,
            showAll = mShowAll
        ) {
            ensureBackgroundThread {
                val oldMedia = mMedia.clone() as ArrayList<ThumbnailItem>
                val newMedia = it
                try {
                    gotMedia(newMedia, false)

                    // remove cached files that are no longer valid for whatever reason
                    val newPaths = newMedia.mapNotNull { (it as? Medium)?.path }.toHashSet()
                    oldMedia
                        .mapNotNull { it as? Medium }
                        .filter { !newPaths.contains(it.path) }
                        .forEach {
                            if (mPath == FAVORITES && getDoesFilePathExist(it.path)) {
                                favoritesDB.deleteFavoritePath(it.path)
                                mediaDB.updateFavorite(it.path, false)
                            } else {
                                mediaDB.deleteMediumPath(it.path)
                            }
                        }
                } catch (e: Exception) {
                }
            }
        }

        mCurrAsyncTask!!.execute()
    }

    private fun isDirEmpty(): Boolean {
        return if (mMedia.isEmpty() && config.filterMedia > 0) {
            if (mPath != FAVORITES && mPath != RECYCLE_BIN) {
                deleteDirectoryIfEmpty()
                deleteDBDirectory()
            }

            if (mPath == FAVORITES) {
                ensureBackgroundThread {
                    directoryDB.deleteDirPath(FAVORITES)
                }
            }

            if (mPath == RECYCLE_BIN) {
                emptyTitleState = getString(org.fossify.commons.R.string.no_items_found)
                emptyBodyState = null
                emptyActionState = null
                emptyActionCallback = null
            } else {
                finish()
            }

            true
        } else {
            false
        }
    }

    private fun deleteDBDirectory() {
        ensureBackgroundThread {
            try {
                directoryDB.deleteDirPath(mPath)
            } catch (ignored: Exception) {
            }
        }
    }

    private fun createNewFolder() {
        CreateNewFolderDialog(this, mPath) {
            config.tempFolderPath = it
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
        getMedia()
    }

    private fun setupLayoutManager() {
        layoutRevision++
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

        val currentColumnCount = config.mediaColumnCnt
        RadioGroupDialog(this, items, currentColumnCount) {
            val newColumnCount = it as Int
            if (currentColumnCount != newColumnCount) {
                config.mediaColumnCnt = newColumnCount
                columnCountChanged()
            }
        }
    }

    private fun increaseColumnCount() {
        config.mediaColumnCnt += 1
        columnCountChanged()
    }

    private fun reduceColumnCount() {
        config.mediaColumnCnt -= 1
        columnCountChanged()
    }

    private fun updateMediaColumnCount(newCount: Int) {
        val clamped = newCount.coerceIn(1, MAX_COLUMN_COUNT)
        if (config.mediaColumnCnt == clamped) return
        config.mediaColumnCnt = clamped
        mStoredMediaColumnCnt = clamped
        columnCountChanged()
    }

    private fun columnCountChanged() {
        layoutRevision++
    }

    private fun isSetWallpaperIntent() = intent.getBooleanExtra(SET_WALLPAPER_INTENT, false)

    private fun itemClicked(path: String) {
        hideKeyboard()
        if (isSetWallpaperIntent()) {
            toast(R.string.setting_wallpaper)

            val wantedWidth = wallpaperDesiredMinimumWidth
            val wantedHeight = wallpaperDesiredMinimumHeight
            val ratio = wantedWidth.toFloat() / wantedHeight

            val options = RequestOptions()
                .override((wantedWidth * ratio).toInt(), wantedHeight)
                .fitCenter()

            Glide.with(this)
                .asBitmap()
                .load(File(path))
                .apply(options)
                .into(object : SimpleTarget<Bitmap>() {
                    override fun onResourceReady(
                        resource: Bitmap,
                        transition: Transition<in Bitmap>?
                    ) {
                        try {
                            WallpaperManager.getInstance(applicationContext).setBitmap(resource)
                            setResult(RESULT_OK)
                        } catch (ignored: IOException) {
                        }

                        finish()
                    }
                })
        } else if (mIsGetImageIntent || mIsGetVideoIntent || mIsGetAnyIntent) {
            Intent().apply {
                data = path.toUri()
                setResult(RESULT_OK, this)
            }
            finish()
        } else {
            mWasFullscreenViewOpen = true
            if (!path.isVideoFast()) {
                openInViewPager(path)
                return
            }

            when (config.videoPlayerType) {
                VIDEO_PLAYER_SYSTEM -> openSystemDefaultPlayer(path)
                VIDEO_PLAYER_APP -> if (config.gestureVideoPlayer) launchGesturePlayer(path) else openInViewPager(path)
                else -> openInViewPager(path) // unreachable by design
            }
        }
    }

    private fun openInViewPager(path: String) {
        Intent(this, ViewPagerActivity::class.java).apply {
            putExtra(SKIP_AUTHENTICATION, shouldSkipAuthentication())
            putExtra(PATH, path)
            putExtra(SHOW_ALL, mShowAll)
            putExtra(VIEWER_SEARCH_QUERY, displayedSearchQuery)
            putExtra(SHOW_FAVORITES, mPath == FAVORITES)
            putExtra(SHOW_RECYCLE_BIN, mPath == RECYCLE_BIN)
            putExtra(IS_FROM_GALLERY, true)
            startActivity(this)
        }
    }

    private fun openSystemDefaultPlayer(path: String) {
        openPath(
            path = path,
            forceChooser = false,
            extras = hashMapOf(SHOW_FAVORITES to (mPath == FAVORITES)).apply {
                if (path.startsWith(recycleBinPath)) put(IS_IN_RECYCLE_BIN, true)
                if (shouldSkipAuthentication()) put(SKIP_AUTHENTICATION, true)
            }
        )
    }

    private fun gotMedia(media: ArrayList<ThumbnailItem>, isFromCache: Boolean) {
        mIsGettingMedia = false
        checkLastMediaChanged()
        val unchanged = !isFromCache && mMedia.size == media.size && mMedia == media
        mMedia = media

        runOnUiThread {
            loadingState = false
            refreshState = false
            if (media.isEmpty() && !isFromCache) {
                emptyTitleState = getString(R.string.no_media_with_filters)
                emptyBodyState = null
                emptyActionState = getString(R.string.change_filters_underlined)
                emptyActionCallback = { showFilterMediaDialog() }
            } else {
                emptyTitleState = null
                emptyBodyState = null
                emptyActionState = null
                emptyActionCallback = null
            }
            if (!unchanged || displayedMedia.isEmpty()) {
                setupAdapter()
            }
        }

        mLatestMediaId = getLatestMediaId()
        mLatestMediaDateId = getLatestMediaByDateId()
        if (!isFromCache) {
            val mediaToInsert = mMedia
                .filter { it is Medium && it.deletedTS == 0L }.map { it as Medium }
            Thread {
                try {
                    mediaDB.insertAll(mediaToInsert)
                } catch (e: Exception) {
                }
            }.start()
        }
    }

    override fun tryDeleteFiles(fileDirItems: ArrayList<FileDirItem>, skipRecycleBin: Boolean) {
        val filtered = fileDirItems
            .filter { !getIsPathDirectory(it.path) && it.path.isMediaFile() } as ArrayList
        if (filtered.isEmpty()) {
            return
        }

        if (
            config.useRecycleBin
            && !skipRecycleBin
            && !filtered.first().path.startsWith(recycleBinPath)
        ) {
            val movingItems = resources.getQuantityString(
                org.fossify.commons.R.plurals.moving_items_into_bin,
                filtered.size,
                filtered.size
            )
            toast(movingItems)

            movePathsInRecycleBin(filtered.map { it.path } as ArrayList<String>) {
                if (it) {
                    deleteFilteredFiles(filtered)
                } else {
                    toast(org.fossify.commons.R.string.unknown_error_occurred)
                }
            }
        } else {
            val deletingItems = resources.getQuantityString(
                org.fossify.commons.R.plurals.deleting_items,
                filtered.size,
                filtered.size
            )
            toast(deletingItems)
            deleteFilteredFiles(filtered)
        }
    }

    private fun shouldSkipAuthentication(): Boolean {
        return intent.getBooleanExtra(SKIP_AUTHENTICATION, false)
    }

    private fun deleteFilteredFiles(filtered: ArrayList<FileDirItem>) {
        deleteFiles(filtered) {
            if (!it) {
                toast(org.fossify.commons.R.string.unknown_error_occurred)
                return@deleteFiles
            }

            mMedia.removeAll { filtered.map { it.path }.contains((it as? Medium)?.path) }

            ensureBackgroundThread {
                val useRecycleBin = config.useRecycleBin
                filtered.forEach {
                    if (it.path.startsWith(recycleBinPath) || !useRecycleBin) {
                        deleteDBPath(it.path)
                    }
                }
            }

            if (mMedia.isEmpty()) {
                deleteDirectoryIfEmpty()
                deleteDBDirectory()
                finish()
            }
        }
    }

    override fun refreshItems() {
        getMedia()
    }

    override fun selectedPaths(paths: ArrayList<String>) {
        Intent().apply {
            putExtra(PICKED_PATHS, paths)
            setResult(RESULT_OK, this)
        }
        finish()
    }

    override fun updateMediaGridDecoration(media: ArrayList<ThumbnailItem>) {
        layoutRevision++
    }

    private fun setAsDefaultFolder() {
        config.defaultFolder = mPath
    }

    private fun unsetAsDefaultFolder() {
        config.defaultFolder = ""
    }
}
