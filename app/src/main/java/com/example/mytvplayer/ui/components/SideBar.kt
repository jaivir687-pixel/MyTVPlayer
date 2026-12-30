package com.example.mytvplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.*
import com.example.mytvplayer.ui.theme.*

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SideBar(
    selectedItem: String = "Home",
    modifier: Modifier = Modifier,
    contentFocusRequester: FocusRequester? = null,
    onNavItemClick: (String) -> Unit = {}
) {
    Row(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(92.dp)
                .background(SidebarDark)
                .padding(vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(NetflixRed),
                    contentAlignment = Alignment.Center
                ) {
                    Text("M", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "MYTV",
                    color = TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NavItem(Icons.Default.Home, "Home", selectedItem == "Home", contentFocusRequester) {
                    onNavItemClick("Home")
                }
                NavItem(Icons.Default.Movie, "Movies", selectedItem == "Movies", contentFocusRequester) {
                    onNavItemClick("Movies")
                }
                NavItem(Icons.Default.Tv, "Series", selectedItem == "TV Shows", contentFocusRequester) {
                    onNavItemClick("TV Shows")
                }
                NavItem(Icons.Default.Bookmark, "My List", selectedItem == "My List", contentFocusRequester) {
                    onNavItemClick("My List")
                }
                NavItem(Icons.Default.LiveTv, "Live TV", selectedItem == "IPTV", contentFocusRequester) {
                    onNavItemClick("IPTV")
                }
                NavItem(Icons.Default.SystemUpdate, "Update", false, contentFocusRequester) {
                    onNavItemClick("Update")
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(1.dp)
                        .background(BorderSubtle)
                )
                Spacer(modifier = Modifier.height(12.dp))
                NavItem(Icons.Default.Settings, "Settings", selectedItem == "Settings", contentFocusRequester) {
                    onNavItemClick("Settings")
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(BorderSubtle)
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun NavItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    contentFocusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart
    ) {
        if (isSelected) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(NetflixRed)
            )
        }

        Surface(
            onClick = onClick,
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = if (isSelected) NetflixRedSoft else Color.Transparent,
                focusedContainerColor = NetflixRed,
                pressedContainerColor = NetflixRed,
                contentColor = if (isSelected) Color.White else TextSecondary,
                focusedContentColor = Color.White
            ),
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
            modifier = Modifier
                .align(Alignment.Center)
                .size(width = 66.dp, height = 56.dp)
                .then(
                    if (contentFocusRequester != null) {
                        Modifier.focusProperties {
                            right = contentFocusRequester
                        }
                    } else Modifier
                )
                .onFocusChanged { isFocused = it.isFocused }
                .then(
                    if (isSelected && !isFocused) Modifier.border(1.dp, NetflixRed.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    else if (isFocused) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(10.dp))
                    else Modifier
                )
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = LocalContentColor.current,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = label,
                    color = LocalContentColor.current,
                    fontSize = 10.sp,
                    fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}