package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ChromeBlue
import com.example.ui.theme.WarningAmber

@Composable
fun ChromeOverflowMenu(
    expanded: Boolean,
    isOnWebPage: Boolean,
    isLoading: Boolean,
    canGoForward: Boolean,
    isBookmarked: Boolean,
    isDesktopMode: Boolean,
    isForceDarkPages: Boolean,
    isBlockImages: Boolean,
    bookmarkCount: Int,
    onDismiss: () -> Unit,
    onForward: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSharePage: () -> Unit,
    onReloadOrStop: () -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onFindInPage: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleForceDark: (Boolean) -> Unit,
    onToggleBlockImages: (Boolean) -> Unit,
    onOpenSettings: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = DpOffset(x = (-8).dp, y = 4.dp),
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.width(268.dp)
    ) {
        // Chrome Top Icon Action Strip: Forward, Bookmark, Share, Reload/Stop
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            IconButton(
                onClick = {
                    onDismiss()
                    onForward()
                },
                enabled = canGoForward,
                modifier = Modifier.testTag("menu_forward_action")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = stringResource(R.string.cd_forward),
                    tint = if (canGoForward) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                    }
                )
            }

            IconButton(
                onClick = {
                    onToggleBookmark()
                    onDismiss()
                },
                enabled = isOnWebPage,
                modifier = Modifier.testTag("menu_bookmark_action")
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                    contentDescription = stringResource(R.string.bookmark_page),
                    tint = when {
                        !isOnWebPage -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        isBookmarked -> ChromeBlue
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            }

            IconButton(
                onClick = {
                    onDismiss()
                    onSharePage()
                },
                enabled = isOnWebPage,
                modifier = Modifier.testTag("menu_share_action")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = stringResource(R.string.share_link),
                    tint = if (isOnWebPage) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                    }
                )
            }

            IconButton(
                onClick = {
                    onDismiss()
                    onReloadOrStop()
                },
                enabled = isOnWebPage,
                modifier = Modifier.testTag("menu_reload_action")
            ) {
                Icon(
                    imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                    contentDescription = if (isLoading) {
                        stringResource(R.string.cd_stop_loading)
                    } else {
                        stringResource(R.string.cd_reload)
                    },
                    tint = if (isOnWebPage) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                    }
                )
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(vertical = 4.dp)
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            ChromeMenuRow(
                icon = Icons.Outlined.AddBox,
                label = stringResource(R.string.new_tab),
                onClick = onNewTab,
                modifier = Modifier.testTag("menu_new_tab")
            )
            ChromeMenuRow(
                icon = Icons.Outlined.VisibilityOff,
                label = "New Incognito tab",
                onClick = onNewPrivateTab,
                modifier = Modifier.testTag("menu_new_private_tab")
            )

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            ChromeMenuRow(
                icon = Icons.Outlined.History,
                label = stringResource(R.string.history_title),
                onClick = onOpenHistory,
                modifier = Modifier.testTag("menu_history")
            )
            ChromeMenuRow(
                icon = Icons.Outlined.Bookmarks,
                label = stringResource(R.string.bookmarks_title),
                trailingBadge = if (bookmarkCount > 0) bookmarkCount.toString() else null,
                onClick = onOpenBookmarks,
                modifier = Modifier.testTag("menu_bookmarks")
            )

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            ChromeMenuRow(
                icon = Icons.Outlined.FindInPage,
                label = stringResource(R.string.find_in_page),
                enabled = isOnWebPage,
                onClick = onFindInPage,
                modifier = Modifier.testTag("menu_find_action")
            )
            ChromeMenuCheckboxRow(
                icon = Icons.Outlined.DesktopWindows,
                label = stringResource(R.string.desktop_site),
                checked = isDesktopMode,
                onToggle = {
                    onToggleDesktopMode()
                    onDismiss()
                },
                modifier = Modifier.testTag("menu_desktop_action")
            )
            ChromeMenuCheckboxRow(
                icon = Icons.Outlined.DarkMode,
                label = stringResource(R.string.force_dark_pages),
                checked = isForceDarkPages,
                onToggle = { onToggleForceDark(!isForceDarkPages) },
                modifier = Modifier.testTag("menu_dark_pages_toggle")
            )
            ChromeMenuCheckboxRow(
                icon = Icons.Outlined.HideImage,
                label = "Lite data saver",
                checked = isBlockImages,
                onToggle = { onToggleBlockImages(!isBlockImages) },
                modifier = Modifier.testTag("menu_block_images_toggle")
            )

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            ChromeMenuRow(
                icon = Icons.Outlined.Settings,
                label = "Settings",
                onClick = onOpenSettings,
                modifier = Modifier.testTag("menu_settings")
            )
        }
    }
}

@Composable
private fun ChromeMenuRow(
    icon: ImageVector,
    label: String,
    trailingBadge: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else tint,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            modifier = Modifier.weight(1f)
        )
        if (trailingBadge != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun ChromeMenuCheckboxRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() }
        )
    }
}
