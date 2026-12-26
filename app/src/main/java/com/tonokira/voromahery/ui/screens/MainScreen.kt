package com.tonokira.voromahery.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tonokira.voromahery.R
import com.tonokira.voromahery.playback.PlayerHolder
import com.tonokira.voromahery.sync.SyncResult
import com.tonokira.voromahery.ui.components.MiniPlayer
import com.tonokira.voromahery.ui.components.SearchBar
import com.tonokira.voromahery.ui.components.SongCard
import com.tonokira.voromahery.ui.viewmodel.MainViewModel
import com.tonokira.voromahery.ui.viewmodel.SongFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onOpenPlayer: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onUnlockAdmin: () -> Unit
) {
    val context = LocalContext.current
    val isSeeding by viewModel.isSeeding.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val playback by PlayerHolder.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Hidden admin access: 5 taps on the TK.TEV emblem within 3 seconds.
    val logoTapTimestamps = remember { mutableStateListOf<Long>() }

    LaunchedEffect(Unit) {
        viewModel.syncEvents.collect { result ->
            when (result) {
                is SyncResult.AlreadyUpToDate -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.sync_up_to_date),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                is SyncResult.Downloaded -> {
                    val msg = if (result.count == 0) {
                        context.getString(R.string.sync_up_to_date)
                    } else {
                        context.getString(R.string.sync_downloaded, result.count)
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
                is SyncResult.NoInternet -> {
                    snackbarHostState.showSnackbar(context.getString(R.string.sync_no_internet))
                }
                is SyncResult.Failed -> {
                    snackbarHostState.showSnackbar(context.getString(R.string.sync_no_internet))
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Subtle top vertical gradient glow matching the TK.TEV dark theme
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                Color.Transparent
                            )
                        )
                    )
            )

            if (isSeeding) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(R.drawable.tk_tev_emblem),
                        contentDescription = stringResource(R.string.cd_emblem),
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.seeding_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.seeding_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                ) {
                    // Header row with hidden 5-tap logo gesture
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(R.drawable.tk_tev_emblem),
                            contentDescription = stringResource(R.string.cd_emblem),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    val now = System.currentTimeMillis()
                                    logoTapTimestamps.removeAll { now - it > 3000L }
                                    logoTapTimestamps.add(now)
                                    if (logoTapTimestamps.size >= 5) {
                                        logoTapTimestamps.clear()
                                        onUnlockAdmin()
                                    }
                                }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.header_title),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.header_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.refreshCatalog() }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_sync),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.cd_settings),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    SearchBar(
                        query = query,
                        onQueryChange = viewModel::onQueryChange,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val items = listOf(
                            SongFilter.ALL to R.string.filter_all,
                            SongFilter.FAVORITES to R.string.filter_favorites,
                            SongFilter.NEW to R.string.filter_new,
                            SongFilter.INSTRUMENTAL to R.string.filter_instrumental
                        )
                        items(items) { (f, labelRes) ->
                            FilterChip(
                                selected = filter == f,
                                onClick = { viewModel.onFilterChange(f) },
                                label = { Text(stringResource(labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.songs_count, songs.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                    )

                    PullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = viewModel::refreshCatalog,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (songs.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.empty_search),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 4.dp,
                                    bottom = if (playback.currentSong != null) 96.dp else 24.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(songs, key = { it.id }) { song ->
                                    SongCard(
                                        song = song,
                                        isCurrentSong = playback.currentSong?.id == song.id,
                                        isPlaying = playback.isPlaying && playback.currentSong?.id == song.id,
                                        onCardClick = {
                                            PlayerHolder.playSong(song, songs)
                                            onOpenPlayer(song.id)
                                        },
                                        onPlayClick = {
                                            PlayerHolder.playSong(song, songs)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                playback.currentSong?.let { current ->
                    val progress = if (playback.durationMs > 0L) {
                        playback.positionMs.toFloat() / playback.durationMs.toFloat()
                    } else 0f
                    MiniPlayer(
                        song = current,
                        isPlaying = playback.isPlaying,
                        progress = progress,
                        onClick = { onOpenPlayer(current.id) },
                        onPlayPause = PlayerHolder::togglePlayPause,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .systemBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}
