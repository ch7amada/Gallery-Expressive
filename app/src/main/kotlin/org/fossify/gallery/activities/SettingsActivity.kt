package org.fossify.gallery.activities

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.text.TextUtils
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.launch
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.fossify.commons.dialogs.*
import org.fossify.commons.extensions.*
import org.fossify.commons.helpers.*
import org.fossify.commons.models.RadioItem
import org.fossify.gallery.R
import org.fossify.gallery.dialogs.*
import org.fossify.gallery.extensions.*
import org.fossify.gallery.helpers.*
import org.fossify.gallery.immich.ImmichAccount
import org.fossify.gallery.immich.ImmichConnectionState
import org.fossify.gallery.immich.ImmichRepository
import org.fossify.gallery.immich.ui.ImmichLoginDialog
import org.fossify.gallery.immich.ui.ImmichSignOutDialog
import org.fossify.gallery.models.AlbumCover
import org.fossify.gallery.ui.ExpressiveSwitch
import org.fossify.gallery.ui.connectedSegmentedShape
import org.fossify.gallery.ui.theme.GalleryExpressiveTheme
import org.fossify.gallery.ui.theme.LocalGalleryAppearance
import org.fossify.gallery.ui.theme.galleryColorScheme
import org.fossify.commons.R as CommonsR
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import kotlin.system.exitProcess

private val GalleryThemeMode.label: Int
    get() = when (this) {
        GalleryThemeMode.System -> R.string.gallery_appearance_follow_system
        GalleryThemeMode.Dark -> CommonsR.string.dark_theme
        GalleryThemeMode.Light -> CommonsR.string.light_theme
    }

private val GalleryThemePalette.label: Int
    get() = when (this) {
        GalleryThemePalette.System -> R.string.gallery_appearance_follow_system
        GalleryThemePalette.Indigo -> R.string.gallery_appearance_palette_indigo
        GalleryThemePalette.Teal -> R.string.gallery_appearance_palette_teal
        GalleryThemePalette.Violet -> R.string.gallery_appearance_palette_violet
        GalleryThemePalette.Plum -> R.string.gallery_appearance_palette_plum
    }

private class SettingSpec(
    val title: () -> String,
    val value: (() -> String?)? = null,
    val checked: (() -> Boolean)? = null,
    val visible: () -> Boolean = { true },
    val onClick: () -> Unit,
)

private class SettingsGroup(val title: () -> String, val items: List<SettingSpec>)

class SettingsActivity : SimpleActivity() {
    companion object {
        private const val PICK_IMPORT_SOURCE_INTENT = 1
        private const val SELECT_EXPORT_FAVORITES_FILE_INTENT = 2
        private const val SELECT_IMPORT_FAVORITES_FILE_INTENT = 3
    }

    private var mRecycleBinContentSize = 0L
    private var revision by mutableIntStateOf(0)
    private var cacheSize by mutableStateOf("")
    private var recycleBinSize by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { GalleryExpressiveTheme { SettingsContent() } }
    }

    override fun onResume() {
        super.onResume()
        revision++
        refreshSizes()
    }

    private fun refreshSizes() {
        ensureBackgroundThread {
            cacheSize = cacheDir.getProperSize(true).formatSize()
            val size = try {
                mediaDB.getDeletedMedia().sumByLong { medium ->
                    val mediumSize = medium.size
                    if (mediumSize == 0L) {
                        File(medium.path.removePrefix(RECYCLE_BIN).prependIndent(recycleBinPath)).length()
                    } else {
                        mediumSize
                    }
                }
            } catch (ignored: Exception) {
                0L
            }
            mRecycleBinContentSize = size
            recycleBinSize = size.formatSize()
            runOnUiThread { revision++ }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    private fun SettingsContent() {
        val revisionValue = revision
        val context = LocalContext.current
        val immichRepository = remember(applicationContext) { ImmichRepository.getInstance(applicationContext) }
        val immichState by immichRepository.connectionState.collectAsState()
        var showImmichLogin by rememberSaveable { mutableStateOf(false) }
        var showImmichSignOut by rememberSaveable { mutableStateOf(false) }
        val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            topBar = { SettingsTopBar(scrollBehavior) },
        ) { contentPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .consumeWindowInsets(contentPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                val gutter = if (maxWidth < 360.dp) 14.dp else 20.dp
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = gutter, vertical = 12.dp),
                ) {
                    AppearancePanel(
                        onSelectTheme = { context.config.themeMode = it },
                        onSelectPalette = { context.config.colorPalette = it },
                    )
                    val immichGroup = immichSettingsGroup(
                        connectionState = immichState,
                        onOpenLogin = { showImmichLogin = true },
                        onOpenSignOut = { showImmichSignOut = true },
                    )
                    (listOf(immichGroup) + settingsGroups()).forEach { group ->
                        val items = group.items.filter { it.visible() }
                        if (items.isNotEmpty()) {
                            SettingsSection(group.title(), items)
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }

        if (showImmichLogin) {
            val currentAccount = (immichState as? ImmichConnectionState.Connected)?.account
            ImmichLoginDialog(
                initialServerUrl = currentAccount?.serverUrl.orEmpty(),
                initialEmail = currentAccount?.userEmail.orEmpty(),
                onDismiss = { showImmichLogin = false },
                onLogin = { serverUrl, email, password ->
                    immichRepository.login(serverUrl, email, password)
                },
                onSuccess = {
                    showImmichLogin = false
                    toast(R.string.immich_signed_in)
                },
            )
        }

        if (showImmichSignOut) {
            val currentAccount = (immichState as? ImmichConnectionState.Connected)?.account
            if (currentAccount != null) {
                ImmichSignOutDialog(
                    accountSummary = immichAccountSummary(currentAccount),
                    onDismiss = { showImmichSignOut = false },
                    onConfirm = {
                        showImmichSignOut = false
                        lifecycleScope.launch {
                            immichRepository.logout()
                            toast(R.string.immich_signed_out)
                        }
                    },
                )
            } else {
                showImmichSignOut = false
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    private fun SettingsTopBar(scrollBehavior: TopAppBarScrollBehavior) {
        val colors = MaterialTheme.colorScheme
        MediumFlexibleTopAppBar(
            title = {
                Text(
                    text = stringResource(org.fossify.commons.R.string.settings),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            },
            navigationIcon = {
                IconButton(onClick = { finish() }) {
                    Icon(
                        painter = painterResource(org.fossify.commons.R.drawable.ic_arrow_left_vector),
                        contentDescription = stringResource(org.fossify.commons.R.string.back),
                    )
                }
            },
            windowInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = colors.surface,
                scrolledContainerColor = colors.surfaceContainer,
                titleContentColor = colors.onSurface,
                navigationIconContentColor = colors.onSurface,
            ),
            scrollBehavior = scrollBehavior,
        )
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    private fun AppearancePanel(
        onSelectTheme: (GalleryThemeMode) -> Unit,
        onSelectPalette: (GalleryThemePalette) -> Unit,
    ) {
        val appearance = LocalGalleryAppearance.current
        val colors = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(CommonsR.string.color_customization),
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                        )
                        Text(
                            text = "${stringResource(appearance.mode.label)} · ${stringResource(appearance.palette.label)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onPrimaryContainer.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = MaterialShapes.Cookie9Sided.toShape(),
                        color = colors.primary,
                        contentColor = colors.onPrimary,
                    ) {
                        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = connectedSegmentedShape(index = 0, count = 2),
                        color = colors.surfaceContainerLow,
                        contentColor = colors.onSurface,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.gallery_appearance_theme),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurfaceVariant,
                            )
                            val modes = listOf(
                                Triple(GalleryThemeMode.System, Icons.Rounded.BrightnessAuto, ButtonGroupDefaults.connectedLeadingButtonShapes()),
                                Triple(GalleryThemeMode.Light, Icons.Rounded.LightMode, ButtonGroupDefaults.connectedMiddleButtonShapes()),
                                Triple(GalleryThemeMode.Dark, Icons.Rounded.DarkMode, ButtonGroupDefaults.connectedTrailingButtonShapes()),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().selectableGroup(),
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                            ) {
                                modes.forEach { (mode, icon, shapes) ->
                                    val selected = appearance.mode == mode
                                    val weight = if (mode == GalleryThemeMode.System) 1.45f else 1f
                                    FilledTonalToggleButton(
                                        checked = selected,
                                        onCheckedChange = { onSelectTheme(mode) },
                                        modifier = Modifier.weight(weight).height(44.dp),
                                        shapes = shapes,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    ) {
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(mode.label),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 12.sp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = connectedSegmentedShape(index = 1, count = 2),
                        color = colors.surfaceContainerLow,
                        contentColor = colors.onSurface,
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.gallery_appearance_color_palette),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                modifier = Modifier.fillMaxWidth().selectableGroup(),
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(GalleryThemePalette.entries) { palette ->
                                    PaletteChip(
                                        palette = palette,
                                        selected = appearance.palette == palette,
                                        onClick = { onSelectPalette(palette) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun PaletteChip(
        palette: GalleryThemePalette,
        selected: Boolean,
        onClick: () -> Unit,
    ) {
        val mode = LocalGalleryAppearance.current.mode
        val previewScheme = LocalContext.current.galleryColorScheme(palette, mode.isDark(isSystemInDarkTheme()))
        val colors = MaterialTheme.colorScheme
        Surface(
            shape = CircleShape,
            color = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
            contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
            border = if (selected) {
                BorderStroke(1.5.dp, colors.primary)
            } else {
                BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f))
            },
            modifier = Modifier
                .clip(CircleShape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(previewScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = previewScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(13.dp)
                                .background(previewScheme.tertiaryContainer),
                        )
                    }
                }
                Text(
                    text = stringResource(palette.label),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    private fun SettingsSection(title: String, items: List<SettingSpec>) {
        Column(Modifier.fillMaxWidth().padding(top = 22.dp)) {
            Text(
                text = title,
                modifier = Modifier
                    .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                items.forEachIndexed { index, item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = connectedSegmentedShape(index, items.size),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        SettingsRow(item)
                    }
                }
            }
        }
    }

    @Composable
    private fun SettingsRow(item: SettingSpec) {
        val checked = item.checked?.invoke()
        val summary = item.value?.invoke()
        val interaction = if (checked != null) {
            Modifier.toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = { item.onClick() },
            )
        } else {
            Modifier.clickable(role = Role.Button, onClick = item.onClick)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .then(interaction)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!summary.isNullOrBlank()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (checked != null) {
                ExpressiveSwitch(checked = checked, onCheckedChange = null)
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                )
            }
        }
    }

    private fun immichSettingsGroup(
        connectionState: ImmichConnectionState,
        onOpenLogin: () -> Unit,
        onOpenSignOut: () -> Unit,
    ): SettingsGroup {
        val items = when (connectionState) {
            ImmichConnectionState.Disconnected -> listOf(
                SettingSpec(
                    title = { getString(R.string.immich_server) },
                    value = { getString(R.string.immich_not_connected) },
                    onClick = onOpenLogin,
                ),
            )
            is ImmichConnectionState.Connected -> listOf(
                SettingSpec(
                    title = { getString(R.string.immich_server) },
                    value = { immichAccountSummary(connectionState.account) },
                    onClick = onOpenLogin,
                ),
                SettingSpec(
                    title = { getString(R.string.immich_sign_out) },
                    onClick = onOpenSignOut,
                ),
            )
        }
        return SettingsGroup({ getString(R.string.immich) }, items)
    }

    private fun immichAccountSummary(account: ImmichAccount): String =
        "${account.userName.ifBlank { account.userEmail }} · ${hostOf(account.serverUrl)}"

    private fun hostOf(serverUrl: String): String {
        val parsed = serverUrl.toHttpUrlOrNull() ?: return serverUrl
        val isDefaultPort = parsed.port == HttpUrl.defaultPort(parsed.scheme)
        return if (isDefaultPort) parsed.host else "${parsed.host}:${parsed.port}"
    }

    private fun settingsGroups(): List<SettingsGroup> = listOf(
        SettingsGroup({ getString(org.fossify.commons.R.string.general_settings) }, listOf(
            SettingSpec(
                { getString(org.fossify.commons.R.string.use_english_language) },
                checked = { config.useEnglish },
                visible = { (config.wasUseEnglishToggled || Locale.getDefault().language != "en") && !isTiramisuPlus() },
                onClick = { config.useEnglish = !config.useEnglish; config.wasUseEnglishToggled = true; exitProcess(0) },
            ),
            SettingSpec(
                { getString(org.fossify.commons.R.string.language) },
                value = { Locale.getDefault().displayLanguage },
                visible = { isTiramisuPlus() },
                onClick = { launchChangeAppLanguageIntent() },
            ),
            SettingSpec({ getString(org.fossify.commons.R.string.change_date_and_time_format) }, value = { config.dateFormat }) {
                ChangeDateTimeFormatDialog(this) { revision++ }
            },
            SettingSpec(
                { getString(R.string.file_loading_priority) },
                value = { getFileLoadingPriorityText() },
                visible = { !(isRPlus() && !isExternalStorageManager()) },
            ) {
                val items = arrayListOf(
                    RadioItem(PRIORITY_SPEED, getString(R.string.speed)),
                    RadioItem(PRIORITY_COMPROMISE, getString(R.string.compromise)),
                    RadioItem(PRIORITY_VALIDITY, getString(R.string.avoid_showing_invalid_files)),
                )
                RadioGroupDialog(this, items, config.fileLoadingPriority) {
                    config.fileLoadingPriority = it as Int
                    revision++
                }
            },
            SettingSpec({ getString(R.string.manage_included_folders) }) {
                if (isRPlus() && !isExternalStorageManager()) {
                    GrantAllFilesDialog(this)
                } else {
                    startActivity(Intent(this, IncludedFoldersActivity::class.java))
                }
            },
            SettingSpec({ getString(org.fossify.commons.R.string.manage_excluded_folders) }) {
                handleExcludedFolderPasswordProtection { startActivity(Intent(this, ExcludedFoldersActivity::class.java)) }
            },
            SettingSpec({ getString(R.string.manage_hidden_folders) }, visible = { !isQPlus() }) {
                handleHiddenFolderPasswordProtection { startActivity(Intent(this, HiddenFoldersActivity::class.java)) }
            },
            SettingSpec(
                { getString(org.fossify.commons.R.string.show_hidden_items) },
                checked = { config.showHiddenMedia },
            ) {
                if (isRPlus() && !isExternalStorageManager()) {
                    GrantAllFilesDialog(this)
                } else if (config.showHiddenMedia) {
                    config.showHiddenMedia = false
                    revision++
                } else {
                    handleHiddenFolderPasswordProtection { config.showHiddenMedia = true; revision++ }
                }
            },
            SettingSpec({ getString(R.string.search_all_files) }, checked = { config.searchAllFilesByDefault }) {
                config.searchAllFilesByDefault = !config.searchAllFilesByDefault
                revision++
            },
        )),
        SettingsGroup({ getString(R.string.videos) }, listOf(
            SettingSpec({ getString(R.string.autoplay_videos) }, checked = { config.autoplayVideos }) { config.autoplayVideos = !config.autoplayVideos; revision++ },
            SettingSpec({ getString(R.string.remember_last_video_position) }, checked = { config.rememberLastVideoPosition }) { config.rememberLastVideoPosition = !config.rememberLastVideoPosition; revision++ },
            SettingSpec({ getString(R.string.loop_videos) }, checked = { config.loopVideos }) { config.loopVideos = !config.loopVideos; revision++ },
            SettingSpec({ getString(R.string.open_videos_on_separate_screen) }, checked = { config.gestureVideoPlayer }) { config.gestureVideoPlayer = !config.gestureVideoPlayer; revision++ },
            SettingSpec({ getString(R.string.allow_video_gestures) }, checked = { config.allowVideoGestures }) { config.allowVideoGestures = !config.allowVideoGestures; revision++ },
            SettingSpec({ getString(R.string.on_video_tap) }, value = { getVideoPlayerTypeText() }) {
                val items = arrayListOf(
                    RadioItem(VIDEO_PLAYER_APP, getString(R.string.open_in_app_player)),
                    RadioItem(VIDEO_PLAYER_SYSTEM, getString(R.string.open_system_default_player)),
                )
                RadioGroupDialog(this, items, config.videoPlayerType) { config.videoPlayerType = it as Int; revision++ }
            },
        )),
        SettingsGroup({ getString(org.fossify.commons.R.string.thumbnails) }, listOf(
            SettingSpec({ getString(R.string.crop_thumbnails) }, checked = { config.cropThumbnails }) { config.cropThumbnails = !config.cropThumbnails; revision++ },
            SettingSpec({ getString(R.string.animate_gifs) }, checked = { config.animateGifs }) { config.animateGifs = !config.animateGifs; revision++ },
            SettingSpec({ getString(R.string.file_thumbnail_style) }) { ChangeFileThumbnailStyleDialog(this) },
            SettingSpec({ getString(R.string.folder_thumbnail_style) }, value = { getFolderStyleText() }) { ChangeFolderThumbnailStyleDialog(this) { revision++ } },
        )),
        SettingsGroup({ getString(org.fossify.commons.R.string.scrolling) }, listOf(
            SettingSpec({ getString(R.string.scroll_thumbnails_horizontally) }, checked = { config.scrollHorizontally }) {
                config.scrollHorizontally = !config.scrollHorizontally
                if (config.scrollHorizontally) config.enablePullToRefresh = false
                revision++
            },
            SettingSpec({ getString(org.fossify.commons.R.string.enable_pull_to_refresh) }, checked = { config.enablePullToRefresh }) { config.enablePullToRefresh = !config.enablePullToRefresh; revision++ },
        )),
        SettingsGroup({ getString(R.string.fullscreen_media) }, listOf(
            SettingSpec({ getString(R.string.max_brightness) }, checked = { config.maxBrightness }) { config.maxBrightness = !config.maxBrightness; revision++ },
            SettingSpec({ getString(R.string.render_ultra_hdr_photos) }, checked = { config.ultraHdrRendering }, visible = { ColorModeHelper.isGainmapSupported() }) { config.ultraHdrRendering = !config.ultraHdrRendering; revision++ },
            SettingSpec({ getString(R.string.black_background_at_fullscreen) }, checked = { config.blackBackground }) { config.blackBackground = !config.blackBackground; revision++ },
            SettingSpec({ getString(R.string.hide_system_ui_at_fullscreen) }, checked = { config.hideSystemUI }) { config.hideSystemUI = !config.hideSystemUI; revision++ },
            SettingSpec({ getString(R.string.allow_instant_change) }, checked = { config.allowInstantChange }) { config.allowInstantChange = !config.allowInstantChange; revision++ },
            SettingSpec({ getString(R.string.keep_screen_on_fullscreen_photos) }, checked = { config.keepScreenOn }) { config.keepScreenOn = !config.keepScreenOn; revision++ },
            SettingSpec({ getString(R.string.allow_photo_gestures) }, checked = { config.allowPhotoGestures }) { config.allowPhotoGestures = !config.allowPhotoGestures; revision++ },
            SettingSpec({ getString(R.string.allow_down_gesture) }, checked = { config.allowDownGesture }) { config.allowDownGesture = !config.allowDownGesture; revision++ },
            SettingSpec({ getString(R.string.show_notch) }, checked = { config.showNotch }, visible = { isPiePlus() }) { config.showNotch = !config.showNotch; revision++ },
            SettingSpec({ getString(R.string.screen_rotation_by) }, value = { getScreenRotationText() }) {
                val items = arrayListOf(
                    RadioItem(ROTATE_BY_SYSTEM_SETTING, getString(R.string.screen_rotation_system_setting)),
                    RadioItem(ROTATE_BY_DEVICE_ROTATION, getString(R.string.screen_rotation_device_rotation)),
                    RadioItem(ROTATE_BY_ASPECT_RATIO, getString(R.string.screen_rotation_aspect_ratio)),
                )
                RadioGroupDialog(this, items, config.screenRotation) { config.screenRotation = it as Int; revision++ }
            },
        )),
        SettingsGroup({ getString(R.string.deep_zoomable_images) }, listOf(
            SettingSpec({ getString(R.string.allow_deep_zooming_images) }, checked = { config.allowZoomingImages }) { config.allowZoomingImages = !config.allowZoomingImages; revision++ },
            SettingSpec({ getString(R.string.allow_rotating_gestures) }, checked = { config.allowRotatingWithGestures }, visible = { config.allowZoomingImages }) { config.allowRotatingWithGestures = !config.allowRotatingWithGestures; revision++ },
            SettingSpec({ getString(R.string.show_highest_quality) }, checked = { config.showHighestQuality }, visible = { config.allowZoomingImages }) { config.showHighestQuality = !config.showHighestQuality; revision++ },
            SettingSpec({ getString(R.string.allow_one_to_one_zoom) }, checked = { config.allowOneToOneZoom }, visible = { config.allowZoomingImages }) { config.allowOneToOneZoom = !config.allowOneToOneZoom; revision++ },
        )),
        SettingsGroup({ getString(R.string.extended_details) }, listOf(
            SettingSpec({ getString(R.string.show_extended_details) }, checked = { config.showExtendedDetails }) { config.showExtendedDetails = !config.showExtendedDetails; revision++ },
            SettingSpec({ getString(R.string.hide_extended_details) }, checked = { config.hideExtendedDetails }, visible = { config.showExtendedDetails }) { config.hideExtendedDetails = !config.hideExtendedDetails; revision++ },
            SettingSpec({ getString(R.string.manage_extended_details) }, visible = { config.showExtendedDetails }) {
                ManageExtendedDetailsDialog(this) { if (config.extendedDetails == 0) { config.showExtendedDetails = false; revision++ } }
            },
        )),
        SettingsGroup({ getString(org.fossify.commons.R.string.security) }, listOf(
            SettingSpec({ getString(org.fossify.commons.R.string.password_protect_whole_app) }, checked = { config.isAppPasswordProtectionOn }) {
                securityToggle(config.isAppPasswordProtectionOn, config.appPasswordHash, config.appProtectionType) { on, hash, type ->
                    config.isAppPasswordProtectionOn = on; config.appPasswordHash = hash; config.appProtectionType = type
                }
            },
            SettingSpec({ getString(org.fossify.commons.R.string.password_protect_hidden_items) }, checked = { config.isHiddenPasswordProtectionOn }, visible = { !(isRPlus() && !isExternalStorageManager()) }) {
                securityToggle(config.isHiddenPasswordProtectionOn, config.hiddenPasswordHash, config.hiddenProtectionType) { on, hash, type ->
                    config.isHiddenPasswordProtectionOn = on; config.hiddenPasswordHash = hash; config.hiddenProtectionType = type
                }
            },
            SettingSpec({ getString(R.string.password_protect_excluded) }, checked = { config.isExcludedPasswordProtectionOn }, visible = { isRPlus() && !isExternalStorageManager() }) {
                securityToggle(config.isExcludedPasswordProtectionOn, config.excludedPasswordHash, config.excludedProtectionType) { on, hash, type ->
                    config.isExcludedPasswordProtectionOn = on; config.excludedPasswordHash = hash; config.excludedProtectionType = type
                }
            },
            SettingSpec({ getString(org.fossify.commons.R.string.password_protect_file_deletion) }, checked = { config.isDeletePasswordProtectionOn }) {
                securityToggle(config.isDeletePasswordProtectionOn, config.deletePasswordHash, config.deleteProtectionType) { on, hash, type ->
                    config.isDeletePasswordProtectionOn = on; config.deletePasswordHash = hash; config.deleteProtectionType = type
                }
            },
        )),
        SettingsGroup({ getString(org.fossify.commons.R.string.file_operations) }, listOf(
            SettingSpec({ getString(R.string.delete_empty_folders) }, checked = { config.deleteEmptyFolders }) { config.deleteEmptyFolders = !config.deleteEmptyFolders; revision++ },
            SettingSpec({ getString(org.fossify.commons.R.string.keep_last_modified) }, checked = { config.keepLastModified }) {
                handleMediaManagementPrompt { config.keepLastModified = !config.keepLastModified; revision++ }
            },
            SettingSpec({ getString(org.fossify.commons.R.string.skip_delete_confirmation) }, checked = { config.skipDeleteConfirmation }) { config.skipDeleteConfirmation = !config.skipDeleteConfirmation; revision++ },
        )),
        SettingsGroup({ getString(R.string.bottom_actions) }, listOf(
            SettingSpec({ getString(R.string.bottom_actions) }, checked = { config.bottomActions }) { config.bottomActions = !config.bottomActions; revision++ },
            SettingSpec({ getString(R.string.manage_bottom_actions) }, visible = { config.bottomActions }) {
                ManageBottomActionsDialog(this) {
                    if (config.visibleBottomActions == 0) {
                        config.bottomActions = false
                        config.visibleBottomActions = DEFAULT_BOTTOM_ACTIONS
                        revision++
                    }
                }
            },
        )),
        SettingsGroup({ getString(org.fossify.commons.R.string.recycle_bin) }, listOf(
            SettingSpec({ getString(org.fossify.commons.R.string.move_items_into_recycle_bin) }, checked = { config.useRecycleBin }) { config.useRecycleBin = !config.useRecycleBin; revision++ },
            SettingSpec({ getString(R.string.show_recycle_bin) }, checked = { config.showRecycleBinAtFolders }, visible = { config.useRecycleBin }) { config.showRecycleBinAtFolders = !config.showRecycleBinAtFolders; revision++ },
            SettingSpec({ getString(R.string.show_recycle_bin_last) }, checked = { config.showRecycleBinLast }, visible = { config.useRecycleBin && config.showRecycleBinAtFolders }) {
                config.showRecycleBinLast = !config.showRecycleBinLast
                if (config.showRecycleBinLast) config.removePinnedFolders(setOf(RECYCLE_BIN))
                revision++
            },
            SettingSpec({ getString(org.fossify.commons.R.string.empty_recycle_bin) }, value = { recycleBinSize }, visible = { config.useRecycleBin }) {
                if (mRecycleBinContentSize == 0L) {
                    toast(org.fossify.commons.R.string.recycle_bin_empty)
                } else {
                    showRecycleBinEmptyingDialog {
                        emptyTheRecycleBin()
                        mRecycleBinContentSize = 0L
                        recycleBinSize = 0L.formatSize()
                        revision++
                    }
                }
            },
        )),
        SettingsGroup({ getString(org.fossify.commons.R.string.migrating) }, listOf(
            SettingSpec({ getString(org.fossify.commons.R.string.clear_cache) }, value = { cacheSize }) {
                ensureBackgroundThread {
                    cacheDir.deleteRecursively()
                    cacheSize = cacheDir.getProperSize(true).formatSize()
                    runOnUiThread { revision++ }
                }
            },
            SettingSpec({ getString(R.string.export_favorite_paths) }) { exportFavorites() },
            SettingSpec({ getString(R.string.import_favorite_paths) }) { importFavoritesFlow() },
            SettingSpec({ getString(org.fossify.commons.R.string.export_settings) }) { exportSettings(exportSettingsData()) },
            SettingSpec({ getString(org.fossify.commons.R.string.import_settings) }) { importSettingsFlow() },
        )),
    )

    private fun securityToggle(enabled: Boolean, hash: String, type: Int, apply: (Boolean, String, Int) -> Unit) {
        val tabToShow = if (enabled) type else SHOW_ALL_TABS
        SecurityDialog(this, hash, tabToShow) { newHash, newType, success ->
            if (success) {
                apply(!enabled, if (enabled) "" else newHash, newType)
                revision++
                if (!enabled) {
                    val confirmationTextId = if (newType == PROTECTION_FINGERPRINT) {
                        org.fossify.commons.R.string.fingerprint_setup_successfully
                    } else {
                        org.fossify.commons.R.string.protection_setup_successfully
                    }
                    ConfirmationDialog(this, "", confirmationTextId, org.fossify.commons.R.string.ok, 0) { }
                }
            }
        }
    }

    private fun getFileLoadingPriorityText() = getString(
        when (config.fileLoadingPriority) {
            PRIORITY_SPEED -> R.string.speed
            PRIORITY_COMPROMISE -> R.string.compromise
            else -> R.string.avoid_showing_invalid_files
        }
    )

    private fun getVideoPlayerTypeText() = getString(
        when (config.videoPlayerType) {
            VIDEO_PLAYER_APP -> R.string.open_in_app_player
            else -> R.string.open_system_default_player
        }
    )

    private fun getFolderStyleText() = getString(
        when (config.folderStyle) {
            FOLDER_STYLE_SQUARE -> R.string.square
            else -> R.string.rounded_corners
        }
    )

    private fun getScreenRotationText() = getString(
        when (config.screenRotation) {
            ROTATE_BY_SYSTEM_SETTING -> R.string.screen_rotation_system_setting
            ROTATE_BY_DEVICE_ROTATION -> R.string.screen_rotation_device_rotation
            else -> R.string.screen_rotation_aspect_ratio
        }
    )

    private fun exportFavorites() {
        if (isQPlus()) {
            ExportFavoritesDialog(this, getExportFavoritesFilename(), true) { path, filename ->
                Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TITLE, filename)
                    addCategory(Intent.CATEGORY_OPENABLE)
                    try {
                        startActivityForResult(this, SELECT_EXPORT_FAVORITES_FILE_INTENT)
                    } catch (e: ActivityNotFoundException) {
                        toast(org.fossify.commons.R.string.system_service_disabled, Toast.LENGTH_LONG)
                    } catch (e: Exception) {
                        showErrorToast(e)
                    }
                }
            }
        } else {
            handlePermission(PERMISSION_WRITE_STORAGE) {
                if (it) {
                    ExportFavoritesDialog(this, getExportFavoritesFilename(), false) { path, filename ->
                        val file = File(path)
                        getFileOutputStream(file.toFileDirItem(this), true) { exportFavoritesTo(it) }
                    }
                }
            }
        }
    }

    private fun importFavoritesFlow() {
        if (isQPlus()) {
            Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "text/plain"
                startActivityForResult(this, SELECT_IMPORT_FAVORITES_FILE_INTENT)
            }
        } else {
            handlePermission(PERMISSION_READ_STORAGE) {
                if (it) {
                    FilePickerDialog(this) {
                        ensureBackgroundThread { importFavorites(File(it).inputStream()) }
                    }
                }
            }
        }
    }

    private fun importSettingsFlow() {
        if (isQPlus()) {
            Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "text/plain"
                startActivityForResult(this, PICK_IMPORT_SOURCE_INTENT)
            }
        } else {
            handlePermission(PERMISSION_READ_STORAGE) {
                if (it) {
                    FilePickerDialog(this) {
                        ensureBackgroundThread { parseFile(File(it).inputStream()) }
                    }
                }
            }
        }
    }

    private fun exportSettingsData(): LinkedHashMap<String, Any> {

        return LinkedHashMap<String, Any>().apply {
                put(TEXT_COLOR, config.textColor)
                put(BACKGROUND_COLOR, config.backgroundColor)
                put(PRIMARY_COLOR, config.primaryColor)
                put(ACCENT_COLOR, config.accentColor)
                put(APP_ICON_COLOR, config.appIconColor)
                put(USE_ENGLISH, config.useEnglish)
                put(WAS_USE_ENGLISH_TOGGLED, config.wasUseEnglishToggled)
                put(WIDGET_BG_COLOR, config.widgetBgColor)
                put(WIDGET_TEXT_COLOR, config.widgetTextColor)
                put(DATE_FORMAT, config.dateFormat)
                put(USE_24_HOUR_FORMAT, config.use24HourFormat)
                put(INCLUDED_FOLDERS, TextUtils.join(",", config.includedFolders))
                put(EXCLUDED_FOLDERS, TextUtils.join(",", config.excludedFolders))
                put(SHOW_HIDDEN_MEDIA, config.showHiddenMedia)
                put(FILE_LOADING_PRIORITY, config.fileLoadingPriority)
                put(AUTOPLAY_VIDEOS, config.autoplayVideos)
                put(REMEMBER_LAST_VIDEO_POSITION, config.rememberLastVideoPosition)
                put(LOOP_VIDEOS, config.loopVideos)
                put(GESTURE_VIDEO_PLAYER, config.gestureVideoPlayer)
                put(VIDEO_PLAYER_TYPE, config.videoPlayerType)
                put(ALLOW_VIDEO_GESTURES, config.allowVideoGestures)
                put(ANIMATE_GIFS, config.animateGifs)
                put(CROP_THUMBNAILS, config.cropThumbnails)
                put(SHOW_THUMBNAIL_VIDEO_DURATION, config.showThumbnailVideoDuration)
                put(SHOW_THUMBNAIL_FILE_TYPES, config.showThumbnailFileTypes)
                put(MARK_FAVORITE_ITEMS, config.markFavoriteItems)
                put(SCROLL_HORIZONTALLY, config.scrollHorizontally)
                put(ENABLE_PULL_TO_REFRESH, config.enablePullToRefresh)
                put(MAX_BRIGHTNESS, config.maxBrightness)
                put(ULTRA_HDR_RENDERING, config.ultraHdrRendering)
                put(BLACK_BACKGROUND, config.blackBackground)
                put(HIDE_SYSTEM_UI, config.hideSystemUI)
                put(ALLOW_INSTANT_CHANGE, config.allowInstantChange)
                put(KEEP_SCREEN_ON, config.keepScreenOn)
                put(ALLOW_PHOTO_GESTURES, config.allowPhotoGestures)
                put(ALLOW_DOWN_GESTURE, config.allowDownGesture)
                put(ALLOW_ROTATING_WITH_GESTURES, config.allowRotatingWithGestures)
                put(SHOW_NOTCH, config.showNotch)
                put(SCREEN_ROTATION, config.screenRotation)
                put(ALLOW_ZOOMING_IMAGES, config.allowZoomingImages)
                put(SHOW_HIGHEST_QUALITY, config.showHighestQuality)
                put(ALLOW_ONE_TO_ONE_ZOOM, config.allowOneToOneZoom)
                put(SHOW_EXTENDED_DETAILS, config.showExtendedDetails)
                put(HIDE_EXTENDED_DETAILS, config.hideExtendedDetails)
                put(EXTENDED_DETAILS, config.extendedDetails)
                put(DELETE_EMPTY_FOLDERS, config.deleteEmptyFolders)
                put(KEEP_LAST_MODIFIED, config.keepLastModified)
                put(SKIP_DELETE_CONFIRMATION, config.skipDeleteConfirmation)
                put(BOTTOM_ACTIONS, config.bottomActions)
                put(VISIBLE_BOTTOM_ACTIONS, config.visibleBottomActions)
                put(USE_RECYCLE_BIN, config.useRecycleBin)
                put(SHOW_RECYCLE_BIN_AT_FOLDERS, config.showRecycleBinAtFolders)
                put(SHOW_RECYCLE_BIN_LAST, config.showRecycleBinLast)
                put(SORT_ORDER, config.sorting)
                put(DIRECTORY_SORT_ORDER, config.directorySorting)
                put(GROUP_BY, config.groupBy)
                put(GROUP_DIRECT_SUBFOLDERS, config.groupDirectSubfolders)
                put(PINNED_FOLDERS, TextUtils.join(",", config.pinnedFolders))
                put(DISPLAY_FILE_NAMES, config.displayFileNames)
                put(FILTER_MEDIA, config.filterMedia)
                put(ALL_MEDIA_FOLDER_FILTER_ENABLED, config.allMediaFolderFilterEnabled)
                put(ALL_MEDIA_INCLUDED_FOLDERS, Gson().toJson(config.allMediaIncludedFolders.toList()))
                put(DIR_COLUMN_CNT, config.dirColumnCnt)
                put(MEDIA_COLUMN_CNT, config.mediaColumnCnt)
                put(SHOW_ALL, config.showAll)
                put(SHOW_WIDGET_FOLDER_NAME, config.showWidgetFolderName)
                put(VIEW_TYPE_FILES, config.viewTypeFiles)
                put(VIEW_TYPE_FOLDERS, config.viewTypeFolders)
                put(SLIDESHOW_INTERVAL, config.slideshowInterval)
                put(SLIDESHOW_INCLUDE_VIDEOS, config.slideshowIncludeVideos)
                put(SLIDESHOW_INCLUDE_GIFS, config.slideshowIncludeGIFs)
                put(SLIDESHOW_RANDOM_ORDER, config.slideshowRandomOrder)
                put(SLIDESHOW_MOVE_BACKWARDS, config.slideshowMoveBackwards)
                put(SLIDESHOW_LOOP, config.loopSlideshow)
                put(LAST_EDITOR_CROP_ASPECT_RATIO, config.lastEditorCropAspectRatio)
                put(LAST_EDITOR_CROP_OTHER_ASPECT_RATIO_X, config.lastEditorCropOtherAspectRatioX)
                put(LAST_EDITOR_CROP_OTHER_ASPECT_RATIO_Y, config.lastEditorCropOtherAspectRatioY)
                put(LAST_CONFLICT_RESOLUTION, config.lastConflictResolution)
                put(LAST_CONFLICT_APPLY_TO_ALL, config.lastConflictApplyToAll)
                put(EDITOR_BRUSH_COLOR, config.editorBrushColor)
                put(EDITOR_BRUSH_HARDNESS, config.editorBrushHardness)
                put(EDITOR_BRUSH_SIZE, config.editorBrushSize)
                put(ALBUM_COVERS, config.albumCovers)
                put(FOLDER_THUMBNAIL_STYLE, config.folderStyle)
                put(FOLDER_MEDIA_COUNT, config.showFolderMediaCount)
                put(LIMIT_FOLDER_TITLE, config.limitFolderTitle)
                put(THUMBNAIL_SPACING, config.thumbnailSpacing)
                put(FILE_ROUNDED_CORNERS, config.fileRoundedCorners)
                put(SEARCH_ALL_FILES_BY_DEFAULT, config.searchAllFilesByDefault)
            }


    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, resultData: Intent?) {
        super.onActivityResult(requestCode, resultCode, resultData)
        if (requestCode == PICK_IMPORT_SOURCE_INTENT && resultCode == Activity.RESULT_OK && resultData != null && resultData.data != null) {
            val inputStream = contentResolver.openInputStream(resultData.data!!)
            parseFile(inputStream)
        } else if (requestCode == SELECT_EXPORT_FAVORITES_FILE_INTENT && resultCode == Activity.RESULT_OK && resultData != null && resultData.data != null) {
            val outputStream = contentResolver.openOutputStream(resultData.data!!)
            exportFavoritesTo(outputStream)
        } else if (requestCode == SELECT_IMPORT_FAVORITES_FILE_INTENT && resultCode == Activity.RESULT_OK && resultData != null && resultData.data != null) {
            val inputStream = contentResolver.openInputStream(resultData.data!!)
            importFavorites(inputStream)
        }
    }

    private fun exportFavoritesTo(outputStream: OutputStream?) {
        if (outputStream == null) {
            toast(org.fossify.commons.R.string.unknown_error_occurred)
            return
        }

        ensureBackgroundThread {
            val favoritePaths = favoritesDB.getValidFavoritePaths()
            if (favoritePaths.isNotEmpty()) {
                outputStream.bufferedWriter().use { out ->
                    favoritePaths.forEach { path ->
                        out.writeLn(path)
                    }
                }

                toast(org.fossify.commons.R.string.exporting_successful)
            } else {
                toast(org.fossify.commons.R.string.no_items_found)
            }
        }
    }

    private fun getExportFavoritesFilename(): String {
        val appName = baseConfig.appId.removeSuffix(".debug").removePrefix("org.fossify.")
        return "$appName-favorites_${getCurrentFormattedDateTime()}"
    }

    private fun importFavorites(inputStream: InputStream?) {
        if (inputStream == null) {
            toast(org.fossify.commons.R.string.unknown_error_occurred)
            return
        }

        ensureBackgroundThread {
            var importedItems = 0
            inputStream.bufferedReader().use {
                while (true) {
                    try {
                        val line = it.readLine() ?: break
                        if (getDoesFilePathExist(line)) {
                            val favorite = getFavoriteFromPath(line)
                            favoritesDB.insert(favorite)
                            importedItems++
                        }
                    } catch (e: Exception) {
                        showErrorToast(e)
                    }
                }
            }

            toast(if (importedItems > 0) org.fossify.commons.R.string.importing_successful else org.fossify.commons.R.string.no_entries_for_importing)
        }
    }

    private fun parseFile(inputStream: InputStream?) {
        if (inputStream == null) {
            toast(org.fossify.commons.R.string.unknown_error_occurred)
            return
        }

        var importedItems = 0
        val configValues = LinkedHashMap<String, Any>()
        inputStream.bufferedReader().use {
            while (true) {
                try {
                    val line = it.readLine() ?: break
                    val split = line.split("=".toRegex(), 2)
                    if (split.size == 2) {
                        configValues[split[0]] = split[1]
                    }
                    importedItems++
                } catch (e: Exception) {
                    showErrorToast(e)
                }
            }
        }

        for ((key, value) in configValues) {
            when (key) {
                TEXT_COLOR -> config.textColor = value.toInt()
                BACKGROUND_COLOR -> config.backgroundColor = value.toInt()
                PRIMARY_COLOR -> config.primaryColor = value.toInt()
                ACCENT_COLOR -> config.accentColor = value.toInt()
                APP_ICON_COLOR -> {
                    if (getAppIconColors().contains(value.toInt())) {
                        config.appIconColor = value.toInt()
                        checkAppIconColor()
                    }
                }

                USE_ENGLISH -> config.useEnglish = value.toBoolean()
                WAS_USE_ENGLISH_TOGGLED -> config.wasUseEnglishToggled = value.toBoolean()
                WIDGET_BG_COLOR -> config.widgetBgColor = value.toInt()
                WIDGET_TEXT_COLOR -> config.widgetTextColor = value.toInt()
                DATE_FORMAT -> config.dateFormat = value.toString()
                USE_24_HOUR_FORMAT -> config.use24HourFormat = value.toBoolean()
                INCLUDED_FOLDERS -> config.addIncludedFolders(value.toStringSet())
                EXCLUDED_FOLDERS -> config.addExcludedFolders(value.toStringSet())
                SHOW_HIDDEN_MEDIA -> config.showHiddenMedia = value.toBoolean()
                FILE_LOADING_PRIORITY -> config.fileLoadingPriority = value.toInt()
                AUTOPLAY_VIDEOS -> config.autoplayVideos = value.toBoolean()
                REMEMBER_LAST_VIDEO_POSITION -> config.rememberLastVideoPosition = value.toBoolean()
                LOOP_VIDEOS -> config.loopVideos = value.toBoolean()
                GESTURE_VIDEO_PLAYER -> config.gestureVideoPlayer = value.toBoolean()
                VIDEO_PLAYER_TYPE -> config.videoPlayerType = value.toInt()
                ALLOW_VIDEO_GESTURES -> config.allowVideoGestures = value.toBoolean()
                ANIMATE_GIFS -> config.animateGifs = value.toBoolean()
                CROP_THUMBNAILS -> config.cropThumbnails = value.toBoolean()
                SHOW_THUMBNAIL_VIDEO_DURATION -> config.showThumbnailVideoDuration = value.toBoolean()
                SHOW_THUMBNAIL_FILE_TYPES -> config.showThumbnailFileTypes = value.toBoolean()
                MARK_FAVORITE_ITEMS -> config.markFavoriteItems = value.toBoolean()
                SCROLL_HORIZONTALLY -> config.scrollHorizontally = value.toBoolean()
                ENABLE_PULL_TO_REFRESH -> config.enablePullToRefresh = value.toBoolean()
                MAX_BRIGHTNESS -> config.maxBrightness = value.toBoolean()
                ULTRA_HDR_RENDERING -> config.ultraHdrRendering = value.toBoolean()
                BLACK_BACKGROUND -> config.blackBackground = value.toBoolean()
                HIDE_SYSTEM_UI -> config.hideSystemUI = value.toBoolean()
                ALLOW_INSTANT_CHANGE -> config.allowInstantChange = value.toBoolean()
                KEEP_SCREEN_ON -> config.keepScreenOn = value.toBoolean()
                ALLOW_PHOTO_GESTURES -> config.allowPhotoGestures = value.toBoolean()
                ALLOW_DOWN_GESTURE -> config.allowDownGesture = value.toBoolean()
                ALLOW_ROTATING_WITH_GESTURES -> config.allowRotatingWithGestures = value.toBoolean()
                SHOW_NOTCH -> config.showNotch = value.toBoolean()
                SCREEN_ROTATION -> config.screenRotation = value.toInt()
                ALLOW_ZOOMING_IMAGES -> config.allowZoomingImages = value.toBoolean()
                SHOW_HIGHEST_QUALITY -> config.showHighestQuality = value.toBoolean()
                ALLOW_ONE_TO_ONE_ZOOM -> config.allowOneToOneZoom = value.toBoolean()
                SHOW_EXTENDED_DETAILS -> config.showExtendedDetails = value.toBoolean()
                HIDE_EXTENDED_DETAILS -> config.hideExtendedDetails = value.toBoolean()
                EXTENDED_DETAILS -> config.extendedDetails = value.toInt()
                DELETE_EMPTY_FOLDERS -> config.deleteEmptyFolders = value.toBoolean()
                KEEP_LAST_MODIFIED -> config.keepLastModified = value.toBoolean()
                SKIP_DELETE_CONFIRMATION -> config.skipDeleteConfirmation = value.toBoolean()
                BOTTOM_ACTIONS -> config.bottomActions = value.toBoolean()
                VISIBLE_BOTTOM_ACTIONS -> config.visibleBottomActions = value.toInt()
                USE_RECYCLE_BIN -> config.useRecycleBin = value.toBoolean()
                SHOW_RECYCLE_BIN_AT_FOLDERS -> config.showRecycleBinAtFolders = value.toBoolean()
                SHOW_RECYCLE_BIN_LAST -> config.showRecycleBinLast = value.toBoolean()
                SORT_ORDER -> config.sorting = value.toInt()
                DIRECTORY_SORT_ORDER -> config.directorySorting = value.toInt()
                GROUP_BY -> config.groupBy = value.toInt()
                GROUP_DIRECT_SUBFOLDERS -> config.groupDirectSubfolders = value.toBoolean()
                PINNED_FOLDERS -> config.addPinnedFolders(value.toStringSet())
                DISPLAY_FILE_NAMES -> config.displayFileNames = value.toBoolean()
                FILTER_MEDIA -> config.filterMedia = value.toInt()
                ALL_MEDIA_FOLDER_FILTER_ENABLED -> config.allMediaFolderFilterEnabled = value.toBoolean()
                ALL_MEDIA_INCLUDED_FOLDERS -> {
                    val listType = object : TypeToken<List<String>>() {}.type
                    val folders = try {
                        Gson().fromJson<List<String>>(value.toString(), listType).orEmpty()
                    } catch (ignored: Exception) {
                        value.toStringSet().toList()
                    }
                    config.allMediaIncludedFolders = folders.filter { it.isNotEmpty() }.toHashSet()
                }
                DIR_COLUMN_CNT -> config.dirColumnCnt = value.toInt()
                MEDIA_COLUMN_CNT -> config.mediaColumnCnt = value.toInt()
                SHOW_ALL -> config.showAll = value.toBoolean()
                SHOW_WIDGET_FOLDER_NAME -> config.showWidgetFolderName = value.toBoolean()
                VIEW_TYPE_FILES -> config.viewTypeFiles = value.toInt()
                VIEW_TYPE_FOLDERS -> config.viewTypeFolders = value.toInt()
                SLIDESHOW_INTERVAL -> config.slideshowInterval = value.toInt()
                SLIDESHOW_INCLUDE_VIDEOS -> config.slideshowIncludeVideos = value.toBoolean()
                SLIDESHOW_INCLUDE_GIFS -> config.slideshowIncludeGIFs = value.toBoolean()
                SLIDESHOW_RANDOM_ORDER -> config.slideshowRandomOrder = value.toBoolean()
                SLIDESHOW_MOVE_BACKWARDS -> config.slideshowMoveBackwards = value.toBoolean()
                SLIDESHOW_LOOP -> config.loopSlideshow = value.toBoolean()
                LAST_EDITOR_CROP_ASPECT_RATIO -> config.lastEditorCropAspectRatio = value.toInt()
                LAST_EDITOR_CROP_OTHER_ASPECT_RATIO_X -> config.lastEditorCropOtherAspectRatioX = value.toString().toFloat()
                LAST_EDITOR_CROP_OTHER_ASPECT_RATIO_Y -> config.lastEditorCropOtherAspectRatioY = value.toString().toFloat()
                LAST_CONFLICT_RESOLUTION -> config.lastConflictResolution = value.toInt()
                LAST_CONFLICT_APPLY_TO_ALL -> config.lastConflictApplyToAll = value.toBoolean()
                EDITOR_BRUSH_COLOR -> config.editorBrushColor = value.toInt()
                EDITOR_BRUSH_HARDNESS -> config.editorBrushHardness = value.toString().toFloat()
                EDITOR_BRUSH_SIZE -> config.editorBrushSize = value.toString().toFloat()
                FOLDER_THUMBNAIL_STYLE -> config.folderStyle = value.toInt()
                FOLDER_MEDIA_COUNT -> config.showFolderMediaCount = value.toInt()
                LIMIT_FOLDER_TITLE -> config.limitFolderTitle = value.toBoolean()
                THUMBNAIL_SPACING -> config.thumbnailSpacing = value.toInt()
                FILE_ROUNDED_CORNERS -> config.fileRoundedCorners = value.toBoolean()
                SEARCH_ALL_FILES_BY_DEFAULT -> config.searchAllFilesByDefault = value.toBoolean()
                ALBUM_COVERS -> {
                    val existingCovers = config.parseAlbumCovers()
                    val existingCoverPaths = existingCovers.map { it.path }.toMutableList() as ArrayList<String>

                    val listType = object : TypeToken<List<AlbumCover>>() {}.type
                    val covers = Gson().fromJson<ArrayList<AlbumCover>>(value.toString(), listType) ?: ArrayList(1)
                    covers.filter { !existingCoverPaths.contains(it.path) && getDoesFilePathExist(it.tmb) }.forEach {
                        existingCovers.add(it)
                    }

                    config.albumCovers = Gson().toJson(existingCovers)
                }
            }
        }

        toast(if (configValues.size > 0) org.fossify.commons.R.string.settings_imported_successfully else org.fossify.commons.R.string.no_entries_for_importing)
        runOnUiThread {
            revision++
        }
    }

}
