package com.ferratus.player

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor
import java.util.concurrent.Executors

private val Ink = Color(0xFF17110E)
private val Walnut = Color(0xFF382319)
private val Brass = Color(0xFFC49A55)
private val Parchment = Color(0xFFE9D8B8)
private val Muted = Color(0xFFB7A58B)

data class Track(val id: Long, val title: String, val artist: String, val album: String, val uri: android.net.Uri)

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private val executor: Executor = Executors.newSingleThreadExecutor()
    private var permissionGranted by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionGranted = granted
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FerratusApplicationHolder.context = applicationContext
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        permissionGranted = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        if (!permissionGranted) permissionLauncher.launch(permission)

        val token = SessionToken(this, android.content.ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture?.addListener({ mediaController = controllerFuture?.get() }, executor)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Brass, secondary = Parchment, background = Ink, surface = Walnut,
                onPrimary = Ink, onBackground = Parchment, onSurface = Parchment
            )) {
                FerratusApp(
                    hasPermission = permissionGranted,
                    onRequestPermission = { permissionLauncher.launch(permission) },
                    onPlay = { track, queue ->
                        val c = mediaController ?: return@FerratusApp
                        val items = queue.map { t ->
                            MediaItem.Builder().setUri(t.uri).setMediaMetadata(
                                MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist).setAlbumTitle(t.album).build()
                            ).build()
                        }
                        c.setMediaItems(items, queue.indexOf(track), 0L)
                        c.prepare()
                        c.play()
                    },
                    onToggle = { mediaController?.let { if (it.isPlaying) it.pause() else it.play() } },
                    onNext = { mediaController?.seekToNextMediaItem() },
                    onPrevious = { mediaController?.seekToPreviousMediaItem() },
                    isPlaying = { mediaController?.isPlaying == true },
                    currentTitle = { mediaController?.currentMediaItem?.mediaMetadata?.title?.toString() ?: "Place a record" }
                )
            }
        }
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onDestroy()
    }
}

@Composable
private fun FerratusApp(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onPlay: (Track, List<Track>) -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    isPlaying: () -> Boolean,
    currentTitle: () -> String
) {
    var tab by remember { mutableIntStateOf(1) }
    var tracks by remember { mutableStateOf(emptyList<Track>()) }
    var selected by remember { mutableStateOf<Track?>(null) }
    var playing by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("Place a record") }

    LaunchedEffect(hasPermission) {
        if (hasPermission) tracks = scanAudio()
    }
    LaunchedEffect(Unit) {
        while (true) {
            playing = isPlaying()
            title = currentTitle()
            kotlinx.coroutines.delay(500)
        }
    }

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF211710), Ink)))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("FERRATUS", color = Parchment, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, fontFamily = FontFamily.Serif)
                Text("THE ART OF LISTENING", color = Brass, fontSize = 9.sp, letterSpacing = 2.5.sp)
            }
            Text("VOL. I", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> LibraryScreen(tracks, hasPermission, onRequestPermission) { track ->
                    selected = track
                    onPlay(track, tracks)
                }
                1 -> PhonographScreen(title, playing, tracks.size, onToggle, onNext, onPrevious)
                else -> CabinetScreen(tracks) { track ->
                    selected = track
                    onPlay(track, tracks)
                }
            }
        }
        if (title != "Place a record") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    .background(Color(0xFF302219), RoundedCornerShape(12.dp)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, color = Parchment, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                    Text("NOW PLAYING", color = Brass, fontSize = 9.sp, letterSpacing = 1.5.sp)
                }
                IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, null, tint = Parchment) }
                IconButton(onClick = onToggle) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Brass) }
                IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, null, tint = Parchment) }
            }
        }
        NavigationBar(containerColor = Color(0xFF120D0A), contentColor = Parchment) {
            NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.LibraryMusic, null) }, label = { Text("LIBRARY", fontSize = 9.sp) })
            NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.Album, null) }, label = { Text("PHONOGRAPH", fontSize = 9.sp) })
            NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.Folder, null) }, label = { Text("CABINET", fontSize = 9.sp) })
        }
    }
}

private fun scanAudio(): List<Track> {
    val result = mutableListOf<Track>()
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM)
    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
    FerratusApplicationHolder.context?.contentResolver?.query(collection, projection, selection, null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            result += Track(id, cursor.getString(titleCol) ?: "Unknown track", cursor.getString(artistCol) ?: "Unknown artist",
                cursor.getString(albumCol) ?: "Unknown album", ContentUris.withAppendedId(collection, id))
        }
    }
    return result
}

private object FerratusApplicationHolder { var context: android.content.Context? = null }

@Composable
private fun LibraryScreen(tracks: List<Track>, allowed: Boolean, request: () -> Unit, play: (Track) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text("YOUR COLLECTION", color = Brass, fontSize = 10.sp, letterSpacing = 2.sp)
        Text("The Library", color = Parchment, fontSize = 30.sp, fontFamily = FontFamily.Serif)
        Spacer(Modifier.height(16.dp))
        if (!allowed) {
            Text("FERRATUS needs permission to read audio files stored on this device.", color = Muted)
            Button(onClick = request) { Text("Allow music access") }
        } else if (tracks.isEmpty()) {
            Text("No music found yet. Add audio files to your phone and refresh the app.", color = Muted)
        } else {
            Text("${tracks.size} TRACKS", color = Brass, fontSize = 10.sp, letterSpacing = 1.5.sp)
            LazyColumn(contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(tracks) { index, track ->
                    Row(Modifier.fillMaxWidth().clickable { play(track) }.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("%02d".format(index + 1), color = Brass, fontSize = 11.sp, modifier = Modifier.width(34.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = Parchment, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${track.artist}  •  ${track.album}", color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("▶", color = Brass, modifier = Modifier.padding(start = 10.dp))
                    }
                    HorizontalDivider(color = Color(0xFF493629).copy(alpha = .55f))
                }
            }
        }
    }
}

@Composable
private fun PhonographScreen(title: String, playing: Boolean, count: Int, onToggle: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "vinyl")
    val rotation by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(5000), RepeatMode.Restart), label = "rotation"
    )
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("THE SIGNATURE EXPERIENCE", color = Brass, fontSize = 10.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(8.dp))
        Text("The Phonograph", color = Parchment, fontSize = 29.sp, fontFamily = FontFamily.Serif)
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.fillMaxWidth().height(270.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF67452C), Color(0xFF2A1911))), RoundedCornerShape(26.dp))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(224.dp).rotate(if (playing) rotation else 0f).background(Brush.radialGradient(listOf(Color(0xFF4A4A48), Color(0xFF090909), Color(0xFF242321))), CircleShape), contentAlignment = Alignment.Center) {
                repeat(7) { i ->
                    Box(Modifier.size((190 - i * 18).dp).background(Color.Transparent, CircleShape))
                    androidx.compose.foundation.Canvas(Modifier.size((194 - i * 17).dp)) {
                        drawCircle(color = Color.White.copy(alpha = .10f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
                    }
                }
                Box(Modifier.size(76.dp).background(Brush.radialGradient(listOf(Color(0xFFD8B879), Color(0xFF70451E))), CircleShape), contentAlignment = Alignment.Center) {
                    Text("F", color = Color(0xFF24160D), fontSize = 32.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                }
            }
            Box(Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 5.dp).width(8.dp).height(112.dp).rotate(-24f).background(Brass, RoundedCornerShape(8.dp)))
        }
        Spacer(Modifier.height(24.dp))
        Text(title, color = Parchment, fontSize = 18.sp, fontFamily = FontFamily.Serif, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(if (playing) "NOW PLAYING  •  33⅓ RPM" else "$count LOCAL TRACKS  •  READY", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, null, tint = Parchment, modifier = Modifier.size(32.dp)) }
            FilledIconButton(onClick = onToggle, colors = IconButtonDefaults.filledIconButtonColors(containerColor = Brass, contentColor = Ink), modifier = Modifier.size(62.dp)) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, null, tint = Parchment, modifier = Modifier.size(32.dp)) }
        }
        Text("WALNUT • BRASS • VINYL", color = Color(0xFF8F775C), fontSize = 9.sp, letterSpacing = 2.sp)
    }
}

@Composable
private fun CabinetScreen(tracks: List<Track>, play: (Track) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text("THE ARCHIVE", color = Brass, fontSize = 10.sp, letterSpacing = 2.sp)
        Text("Album Cabinet", color = Parchment, fontSize = 30.sp, fontFamily = FontFamily.Serif)
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF65442B), Color(0xFF2A1911))), RoundedCornerShape(18.dp)).padding(16.dp)) {
            Column {
                Text("THE RECORD VAULT", color = Color(0xFFE7C98E), fontSize = 10.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(10.dp))
                if (tracks.isEmpty()) Text("Your albums will appear here once your local music is indexed.", color = Parchment)
                else Text("${tracks.map { it.album }.distinct().size} ALBUMS  •  ${tracks.size} RECORDS", color = Parchment, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    repeat(5) { i ->
                        Box(Modifier.weight(1f).height(104.dp).background(listOf(Color(0xFF70452C), Color(0xFF8A6944), Color(0xFF3B2520), Color(0xFF997B52), Color(0xFF57342A))[i], RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                            Text(listOf("I", "II", "III", "IV", "V")[i], color = Parchment.copy(alpha = .8f), fontFamily = FontFamily.Serif)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("RECENT RECORDS", color = Brass, fontSize = 10.sp, letterSpacing = 1.7.sp)
        LazyColumn {
            itemsIndexed(tracks.distinctBy { it.album }) { _, track ->
                Row(Modifier.fillMaxWidth().clickable { play(track) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).background(Brush.linearGradient(listOf(Color(0xFFB28A51), Color(0xFF50301E))), RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
                        Text("F", color = Ink, fontSize = 22.sp, fontFamily = FontFamily.Serif)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(track.album, color = Parchment, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, color = Muted, fontSize = 11.sp)
                    }
                    Text("OPEN  ›", color = Brass, fontSize = 10.sp)
                }
                HorizontalDivider(color = Color(0xFF493629).copy(alpha = .55f))
            }
        }
    }
}
