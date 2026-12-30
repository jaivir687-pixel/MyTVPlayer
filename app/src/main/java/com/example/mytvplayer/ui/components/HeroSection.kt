package com.example.mytvplayer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.*
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.mytvplayer.model.Movie
import com.example.mytvplayer.ui.theme.*

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HeroSection(
    movie: Movie,
    onPlayClick: () -> Unit,
    isSaved: Boolean = false,
    onToggleSaved: () -> Unit = {},
    modifier: Modifier = Modifier,
    playFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null
) {
    val context = LocalContext.current
    var isPlayFocused by remember { mutableStateOf(false) }

    val imageRequest = remember(movie.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(movie.thumbnailUrl)
            .size(960, 540)
            .crossfade(150)
            .build()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(340.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .background(SurfaceDark)
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = movie.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            BgObsidian.copy(alpha = 0.96f),
                            BgObsidian.copy(alpha = 0.70f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            BgObsidian.copy(alpha = 0.92f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 30.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.Bottom
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 22.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(NetflixRed),
                    contentAlignment = Alignment.Center
                ) {
                    Text("M", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
                Text(
                    text = if (movie.isSeries) "S E R I E S" else "F I L M",
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = movie.title,
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 560.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("FEATURED", color = Color(0xFF46D369), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("•", color = TextMuted)
                Text(movie.category, color = TextSecondary, fontSize = 12.sp)
                if (movie.isSeries && movie.episodes.isNotEmpty()) {
                    Text("•", color = TextMuted)
                    Text("${movie.episodes.size} Episodes", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (movie.description.isNotBlank() && movie.description != "Any description") {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = movie.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.widthIn(max = 520.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onPlayClick,
                modifier = Modifier
                    .height(42.dp)
                    .then(if (playFocusRequester != null) Modifier.focusRequester(playFocusRequester) else Modifier)
                    .then(if (downFocusRequester != null) Modifier.focusProperties { down = downFocusRequester } else Modifier)
                    .onFocusChanged { isPlayFocused = it.isFocused }
                    .then(
                        if (isPlayFocused) Modifier.border(BorderStroke(2.dp, Color.White), RoundedCornerShape(6.dp))
                        else Modifier
                    ),
                colors = ButtonDefaults.colors(
                    containerColor = Color.White,
                    contentColor = Color.Black,
                    focusedContainerColor = NetflixRed,
                    focusedContentColor = Color.White
                ),
                shape = ButtonDefaults.shape(RoundedCornerShape(6.dp))
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (movie.isSeries) "Play Ep 1" else "Play",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }
            Button(
                onClick = onToggleSaved,
                colors = ButtonDefaults.colors(containerColor = SurfaceElevated, contentColor = Color.White,
                    focusedContainerColor = Color.White, focusedContentColor = Color.Black),
                shape = ButtonDefaults.shape(RoundedCornerShape(6.dp))
            ) {
                Icon(if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(if (isSaved) "Saved" else "My List")
            }
            }
        }
    }
}