package org.fossify.gallery.ui.browse

import android.view.Menu
import androidx.appcompat.widget.PopupMenu
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fossify.gallery.R

private data class SelectionAction(
    val id: Int,
    val title: String,
    val icon: ImageVector?,
)

private fun iconFor(id: Int): ImageVector? = when (id) {
    R.id.cab_confirm_selection -> Icons.Rounded.Check
    R.id.cab_delete -> Icons.Rounded.Delete
    R.id.cab_share -> Icons.Rounded.Share
    R.id.cab_properties -> Icons.Rounded.Info
    R.id.cab_rename -> Icons.Rounded.Edit
    R.id.cab_edit -> Icons.Rounded.Edit
    R.id.cab_hide -> Icons.Rounded.VisibilityOff
    R.id.cab_unhide -> Icons.Rounded.Visibility
    R.id.cab_add_to_favorites -> Icons.Rounded.Star
    R.id.cab_remove_from_favorites -> Icons.Rounded.StarBorder
    R.id.cab_select_all -> Icons.Rounded.SelectAll
    R.id.cab_pin -> Icons.Rounded.PushPin
    R.id.cab_unpin -> Icons.Rounded.PushPin
    R.id.cab_move_to_top -> Icons.Rounded.ArrowUpward
    R.id.cab_move_to_bottom -> Icons.Rounded.ArrowDownward
    R.id.cab_change_order -> Icons.Rounded.DragHandle
    R.id.cab_copy_to -> Icons.Rounded.ContentCopy
    R.id.cab_move_to -> Icons.Rounded.DriveFileMove
    R.id.cab_create_shortcut -> Icons.Rounded.AddLink
    R.id.cab_open_with -> Icons.Rounded.OpenInNew
    R.id.cab_set_as -> Icons.Rounded.Image
    R.id.cab_resize -> Icons.Rounded.PhotoSizeSelectLarge
    R.id.cab_restore_recycle_bin_files -> Icons.Rounded.Restore
    R.id.cab_fix_date_taken -> Icons.Rounded.DateRange
    R.id.cab_exclude -> Icons.Rounded.Block
    R.id.cab_lock -> Icons.Rounded.Lock
    R.id.cab_unlock -> Icons.Rounded.LockOpen
    R.id.cab_empty_recycle_bin -> Icons.Rounded.DeleteSweep
    R.id.cab_empty_disable_recycle_bin -> Icons.Rounded.DeleteSweep
    R.id.cab_change_cover_image -> Icons.Rounded.Image
    R.id.cab_select_photo -> Icons.Rounded.Photo
    R.id.cab_use_default -> Icons.Rounded.RestartAlt
    R.id.cab_rotate_right -> Icons.Rounded.RotateRight
    R.id.cab_rotate_left -> Icons.Rounded.RotateLeft
    R.id.cab_rotate_one_eighty -> Icons.Rounded.RotateRight
    else -> null
}

private fun readActions(menu: Menu): List<SelectionAction> {
    val actions = ArrayList<SelectionAction>()
    for (index in 0 until menu.size()) {
        val item = menu.getItem(index)
        if (!item.isVisible) continue
        val submenu = item.subMenu
        if (submenu != null) {
            for (childIndex in 0 until submenu.size()) {
                val child = submenu.getItem(childIndex)
                if (child.isVisible) {
                    actions.add(SelectionAction(child.itemId, child.title?.toString().orEmpty(), iconFor(child.itemId)))
                }
            }
        } else {
            actions.add(SelectionAction(item.itemId, item.title?.toString().orEmpty(), iconFor(item.itemId)))
        }
    }
    return actions
}

/**
 * Contextual selection bar built from the same action menu/visibility rules as the existing
 * action mode. The overflow always exposes every visible operation, including submenu entries.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseSelectionToolbar(
    selectionCount: Int,
    menuId: Int,
    selectionKey: Any,
    prepareMenu: (Menu) -> Unit,
    onAction: (Int) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val actions = remember(menuId, selectionKey) {
        val popup = PopupMenu(context, android.view.View(context))
        popup.inflate(menuId)
        prepareMenu(popup.menu)
        readActions(popup.menu)
    }
    var overflowExpanded by remember { mutableStateOf(false) }
    val primary = actions.filter { it.icon != null }.take(3)
    val overflow = actions.filterNot { primary.contains(it) }

    HorizontalFloatingToolbar(
        expanded = true,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        leadingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(start = 6.dp),
                ) {
                    Text(
                        text = selectionCount.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                IconButton(onClick = onClear) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(org.fossify.commons.R.string.cancel),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        },
        trailingContent = {
            if (overflow.isNotEmpty()) {
                Box {
                    IconButton(onClick = { overflowExpanded = true }) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = stringResource(org.fossify.commons.R.string.more_options),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    DropdownMenu(expanded = overflowExpanded, onDismissRequest = { overflowExpanded = false }) {
                        overflow.forEach { action ->
                            DropdownMenuItem(
                                text = { Text(action.title) },
                                leadingIcon = action.icon?.let { icon ->
                                    { Icon(icon, contentDescription = null) }
                                },
                                onClick = {
                                    overflowExpanded = false
                                    onAction(action.id)
                                },
                            )
                        }
                    }
                }
            }
        },
    ) {
        primary.forEach { action ->
            IconButton(onClick = { onAction(action.id) }) {
                Icon(
                    action.icon!!,
                    contentDescription = action.title,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** Accessible completion bar for the Compose folder reorder mode. */
@Composable
fun BrowseReorderDoneBar(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.reorder_by_dragging),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = onDone,
                shape = CircleShape,
            ) {
                Text(stringResource(org.fossify.commons.R.string.ok))
            }
        }
    }
}
