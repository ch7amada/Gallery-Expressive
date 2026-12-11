package org.fossify.gallery.activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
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
import org.fossify.commons.extensions.*
import org.fossify.commons.helpers.VIEW_TYPE_GRID
import org.fossify.commons.helpers.VIEW_TYPE_LIST
import org.fossify.commons.views.MyGridLayoutManager
import org.fossify.commons.views.MyRecyclerView
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.FileDirItem
import org.fossify.gallery.R
import org.fossify.gallery.adapters.MediaAdapter
import org.fossify.gallery.asynctasks.GetMediaAsynctask
import org.fossify.gallery.extensions.*
import org.fossify.gallery.helpers.APPLY_ALL_MEDIA_FOLDER_FILTER
import org.fossify.gallery.helpers.GridSpacingItemDecoration
import org.fossify.gallery.helpers.MAX_COLUMN_COUNT
import org.fossify.gallery.helpers.MediaFetcher
import org.fossify.gallery.helpers.PATH
import org.fossify.gallery.helpers.SHOW_ALL
import org.fossify.gallery.helpers.VIDEO_PLAYER_APP
import org.fossify.gallery.helpers.VIDEO_PLAYER_SYSTEM
import org.fossify.gallery.helpers.VIEWER_SEARCH_QUERY
import org.fossify.gallery.interfaces.MediaOperationsListener
import org.fossify.gallery.models.Medium
import org.fossify.gallery.models.ThumbnailItem
import org.fossify.gallery.ui.GalleryAction
import org.fossify.gallery.ui.browse.BrowseSelectionToolbar
import org.fossify.gallery.ui.browse.MediaBrowseGrid
import org.fossify.gallery.ui.browse.MediaGridStyle
import org.fossify.gallery.ui.browse.RootBrowseScreen
import org.fossify.gallery.ui.browse.RootDestination
import org.fossify.gallery.ui.theme.GalleryExpressiveTheme
import java.io.File

class SearchActivity : SimpleActivity(), MediaOperationsListener {
    override var isSearchBarEnabled = true
    
    private var mLastSearchedText = ""

    private var mCurrAsyncTask: GetMediaAsynctask? = null
    private var mAllMedia = ArrayList<ThumbnailItem>()


    private var displayedMedia by mutableStateOf<List<ThumbnailItem>>(emptyList())
    private var queryState by mutableStateOf("")
    private var displayedSearchQuery = ""
    private var emptyText by mutableStateOf<String?>(null)
    private var layoutRevision by mutableIntStateOf(0)
    private var selectedMediaKeys by mutableStateOf<Set<Int>>(emptySet())
    private var searchGeneration = 0
    private var searchScroll: org.fossify.gallery.ui.browse.GridScroll? = null
    private var mStoredMediaColumnCnt = 0

    private val mediaSelectionActions by lazy {
        org.fossify.gallery.adapters.MediaSelectionActions(
            activity = this,
            listener = this,
            isAGetIntent = false,
            allowMultiplePicks = false,
            path = "",
            selectedItemsProvider = { selectedMediaItems() },
            remainingMediaProvider = { ArrayList(displayedMedia) },
            onMediaDeleted = { removed ->
                mAllMedia.removeAll(removed)
                displayedMedia = displayedMedia.filterNot { removed.contains(it) }
                selectedMediaKeys = emptySet()
                layoutRevision++
            },
            onSelectAll = { selectedMediaKeys = displayedMedia.filterIsInstance<Medium>().map { it.path.hashCode() }.toSet() },
            finishSelection = { selectedMediaKeys = emptySet() },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mStoredMediaColumnCnt = config.mediaColumnCnt
        setContent {
            GalleryExpressiveTheme {
                SearchContent()
            }
        }
        getAllMedia()
    }

    @Composable
    private fun SearchContent() {
        val revision = layoutRevision
        BackHandler(enabled = selectedMediaKeys.isNotEmpty()) {
            selectedMediaKeys = emptySet()
        }
        val viewType = config.getFolderViewType(SHOW_ALL)
        val isListView = viewType == VIEW_TYPE_LIST
        val horizontal = config.scrollHorizontally && viewType == VIEW_TYPE_GRID
        val columnCount = if (isListView) 1 else config.mediaColumnCnt
        val mediaCount = remember(displayedMedia) { displayedMedia.count { it is Medium } }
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
            selectedDestination = RootDestination.ALL_MEDIA,
            showNavigation = false,
            onFolders = {},
            onAllMedia = {},
            title = getString(org.fossify.commons.R.string.search),
            countLabel = resources.getQuantityString(
                org.fossify.commons.R.plurals.items,
                mediaCount,
                mediaCount
            ),
            query = queryState,
            onQueryChange = { text ->
                queryState = text
                mLastSearchedText = text
                textChanged(text)
            },
            searchActive = true,
            onSearchActiveChange = { active ->
                if (!active) finish()
            },
            searchHint = getString(org.fossify.commons.R.string.search_files),
            onSearch = { hideKeyboard() },
            actions = listOf(
                GalleryAction(getString(org.fossify.commons.R.string.toggle_filename), Icons.Rounded.Visibility) {
                    toggleFilenameVisibility()
                }
            ),
            emptyTitle = emptyText,
            emptyBody = null,
            emptyActionLabel = null,
            onEmptyAction = null,
            gridContent = { _, modifier, topPadding, bottomClearance ->
                revision
                key(viewType, queryState.isEmpty()) {
                    MediaBrowseGrid(
                        items = displayedMedia,
                        style = style,
                        columnCount = columnCount,
                        selectedKeys = selectedMediaKeys,
                        initialScroll = searchScroll,
                        onScrollChanged = { searchScroll = it },
                        onItemClick = { medium ->
                            if (selectedMediaKeys.isEmpty()) itemClicked(medium.path) else toggleMediaSelection(medium)
                        },
                        onItemLongClick = { toggleMediaSelection(it) },
                        isRefreshing = false,
                        pullToRefresh = false,
                        onRefresh = {},
                        bottomPadding = bottomClearance + if (selectedMediaKeys.isNotEmpty()) 84.dp else 12.dp,
                        topPadding = topPadding,
                        selectionBarBottomPadding = bottomClearance,
                        modifier = modifier,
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

    override fun onResume() {
        super.onResume()
        if (mStoredMediaColumnCnt != config.mediaColumnCnt) {
            mStoredMediaColumnCnt = config.mediaColumnCnt
            layoutRevision++
        }
    }

    private fun updateMediaColumnCount(newCount: Int) {
        val clamped = newCount.coerceIn(1, MAX_COLUMN_COUNT)
        if (config.mediaColumnCnt == clamped) return
        config.mediaColumnCnt = clamped
        mStoredMediaColumnCnt = clamped
        layoutRevision++
    }

    override fun onDestroy() {
        super.onDestroy()
        mCurrAsyncTask?.stopFetching()
    }

    private fun textChanged(text: String) {
        val generation = ++searchGeneration
        if (text.isEmpty()) {
            val allItems = ArrayList(mAllMedia)
            runOnUiThread {
                if (generation != searchGeneration) return@runOnUiThread
                emptyText = null
                displayedSearchQuery = ""
                displayedMedia = allItems
            }
            return
        }
        val source = ArrayList(mAllMedia)
        ensureBackgroundThread {
            try {
                val filtered = source.filter { it is Medium && it.name.contains(text, true) } as ArrayList
                filtered.sortBy { it is Medium && !it.name.startsWith(text, true) }
                val grouped = MediaFetcher(applicationContext).groupMedia(filtered as ArrayList<Medium>, "")
                if (generation != searchGeneration) return@ensureBackgroundThread
                runOnUiThread {
                    if (generation != searchGeneration) return@runOnUiThread
                    emptyText = if (grouped.isEmpty()) {
                        getString(R.string.no_search_matches, text)
                    } else {
                        null
                    }
                    displayedSearchQuery = text
                    displayedMedia = grouped
                }
            } catch (ignored: Exception) {
            }
        }
    }

    private fun setupAdapter() {
        if (mLastSearchedText.isEmpty()) {
            displayedSearchQuery = ""
            displayedMedia = ArrayList(mAllMedia)
        } else {
            textChanged(mLastSearchedText)
        }
        layoutRevision++
    }

    private fun toggleFilenameVisibility() {
        config.displayFileNames = !config.displayFileNames
        layoutRevision++
    }

    private fun itemClicked(path: String) {
        if (!path.isVideoFast()) {
            openInViewPager(path)
            return
        }

        when (config.videoPlayerType) {
            VIDEO_PLAYER_SYSTEM -> openPath(path = path, forceChooser = false)
            VIDEO_PLAYER_APP -> if (config.gestureVideoPlayer) launchGesturePlayer(path) else openInViewPager(path)
            else -> openInViewPager(path) // unreachable by design
        }
    }

    private fun openInViewPager(path: String) {
        val searching = displayedSearchQuery.isNotEmpty()
        MediaActivity.mMedia = if (searching) ArrayList(displayedMedia) else ArrayList()
        Intent(this, ViewPagerActivity::class.java).apply {
            putExtra(PATH, path)
            putExtra(SHOW_ALL, searching)
            putExtra(VIEWER_SEARCH_QUERY, displayedSearchQuery)
            putExtra(APPLY_ALL_MEDIA_FOLDER_FILTER, false)
            startActivity(this)
        }
    }

    private fun getAllMedia() {
        getCachedMedia("", applyAllMediaFolderFilter = false) {
            if (it.isNotEmpty()) {
                mAllMedia = it.clone() as ArrayList<ThumbnailItem>
            }
            runOnUiThread {
                setupAdapter()
            }
            startAsyncTask(false)
        }
    }

    private fun startAsyncTask(updateItems: Boolean) {
        mCurrAsyncTask?.stopFetching()
        mCurrAsyncTask = GetMediaAsynctask(
            context = applicationContext,
            mPath = "",
            showAll = true,
            applyAllMediaFolderFilter = false,
        ) {
            mAllMedia = it.clone() as ArrayList<ThumbnailItem>
            runOnUiThread {
                if (updateItems) {
                    textChanged(mLastSearchedText)
                } else {
                    setupAdapter()
                }
            }
        }

        mCurrAsyncTask!!.execute()
    }

    override fun refreshItems() {
        startAsyncTask(true)
    }

    override fun tryDeleteFiles(fileDirItems: ArrayList<FileDirItem>, skipRecycleBin: Boolean) {
        val filtered = fileDirItems.filter { File(it.path).isFile && it.path.isMediaFile() } as ArrayList
        if (filtered.isEmpty()) {
            return
        }

        if (config.useRecycleBin && !skipRecycleBin && !filtered.first().path.startsWith(recycleBinPath)) {
            val movingItems = resources.getQuantityString(org.fossify.commons.R.plurals.moving_items_into_bin, filtered.size, filtered.size)
            toast(movingItems)

            movePathsInRecycleBin(filtered.map { it.path } as ArrayList<String>) {
                if (it) {
                    deleteFilteredFiles(filtered)
                } else {
                    toast(org.fossify.commons.R.string.unknown_error_occurred)
                }
            }
        } else {
            val deletingItems = resources.getQuantityString(org.fossify.commons.R.plurals.deleting_items, filtered.size, filtered.size)
            toast(deletingItems)
            deleteFilteredFiles(filtered)
        }
    }

    private fun deleteFilteredFiles(filtered: ArrayList<FileDirItem>) {
        deleteFiles(filtered) {
            if (!it) {
                toast(org.fossify.commons.R.string.unknown_error_occurred)
                return@deleteFiles
            }

            mAllMedia.removeAll { filtered.map { it.path }.contains((it as? Medium)?.path) }

            ensureBackgroundThread {
                val useRecycleBin = config.useRecycleBin
                filtered.forEach {
                    if (it.path.startsWith(recycleBinPath) || !useRecycleBin) {
                        deleteDBPath(it.path)
                    }
                }
            }
        }
    }

    override fun selectedPaths(paths: ArrayList<String>) {}

    override fun updateMediaGridDecoration(media: ArrayList<ThumbnailItem>) {}
}
