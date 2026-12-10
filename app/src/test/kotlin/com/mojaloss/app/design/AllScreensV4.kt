package com.mojaloss.app.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mojaloss.app.feature.ui.platformLogo
import com.mojaloss.core.ui.MojaLossColors

/* All app screens in Home v4 style. Test-only, SAMPLE DATA. */

internal val Ink2 = Color(0xFF14301F)
internal val allTitles = sampleToday + sample4k + sampleContinue

@Composable internal fun Screen(title: String?, back: Boolean = true, search: Boolean = false, trailing: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (V5) 20.dp else 18.dp).padding(top = if (V5) 28.dp else 0.dp, bottom = if (search) 110.dp else 24.dp), verticalArrangement = Arrangement.spacedBy(if (V5) 24.dp else 18.dp)) {
        if (title != null) Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (back) RoundIcon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
            Text(title, Modifier.weight(1f).padding(start = if (back) 12.dp else 0.dp), style = if (V5) T3.display.copy(fontSize = 30.sp, letterSpacing = (-0.8).sp) else T3.title.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold), color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            trailing()
        }
        content()
    }
    if (search) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(120.dp).background(Brush.verticalGradient(listOf(Color.Transparent, MojaLossColors.Porcelain.copy(alpha = .92f)))))
        SearchPill(Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp))
    }
}
@Composable internal fun RoundIcon(i: ImageVector, d: String, onArt: Boolean = false) = Box(Modifier.size(44.dp).clip(CircleShape)
    .background(if (onArt) Color.Black.copy(alpha = if (V5) .28f else .4f) else if (V5) MojaLossColors.Ink.copy(alpha = .07f) else MojaLossColors.ControlGlass.copy(alpha = .6f)).then(if (V5) Modifier else Modifier.border(.75.dp, MojaLossColors.GlassRim.copy(alpha = .5f), CircleShape)), contentAlignment = Alignment.Center) {
    Icon(i, d, Modifier.size(20.dp), tint = if (onArt) Color.White else MojaLossColors.Ink) }
@Composable internal fun Chip(text: String, sel: Boolean = false, icon: ImageVector? = null) = Row(Modifier.heightIn(min = 40.dp).clip(CircleShape)
    .background(if (sel) MojaLossColors.Sage else if (V5) MojaLossColors.Ink.copy(alpha = .06f) else Color.Transparent).then(if (V5) Modifier else Modifier.border(.75.dp, MojaLossColors.GlassRim, CircleShape)).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    icon?.let { Icon(it, null, Modifier.size(16.dp), tint = if (sel) MojaLossColors.SelectedInk else MojaLossColors.Ink); Spacer(Modifier.width(6.dp)) }
    Text(text, style = T3.meta, color = if (sel) MojaLossColors.SelectedInk else MojaLossColors.Ink) }
@Composable internal fun Chips(vararg items: Pair<String, Boolean>) = Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items.forEach { Chip(it.first, it.second) } }
@Composable internal fun PosterGrid(items: List<SampleTitle>, cols: Int = 3) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    items.chunked(cols).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { Artwork(it, 113.dp, 2f / 3f) } } } }
@Composable internal fun Primary(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier) = Row(modifier.heightIn(min = 52.dp).clip(CircleShape).background(Mint3).then(if (V5) Modifier.background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .45f), Color.Transparent, Color.Black.copy(alpha = .06f)))) else Modifier).padding(horizontal = 20.dp, vertical = 14.dp),
    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { icon?.let { Icon(it, null, tint = Ink2) }; Text((if (icon != null) " " else "") + text, style = T3.card, color = Ink2) }
internal val Mint3 = Color(0xFFD5E8D4)
@Composable internal fun ListRow(t: SampleTitle, line1: String, line2: String, trailing: ImageVector? = null) = Row(verticalAlignment = Alignment.CenterVertically) {
    Artwork(t, 64.dp, 2f / 3f, label = false)
    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text(line1, style = T3.card, color = MojaLossColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(line2, style = T3.meta, color = MojaLossColors.SecondaryInk, maxLines = 2) }
    trailing?.let { Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(it, null, tint = MojaLossColors.Ink) } } }
@Composable internal fun Sec(t: String) = Text(t.uppercase(), style = T3.badge, color = MojaLossColors.SecondaryInk)

/* 01 Sign-in / Quick Connect */
@Composable fun V4SignIn() = Screen(null) {
    Spacer(Modifier.height(90.dp))
    Text("MojaLoss", style = T3.display.copy(fontSize = 40.sp), color = MojaLossColors.Ink, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    Text("Connect to www.mojaloss.stream", style = T3.meta, color = MojaLossColors.SecondaryInk, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    Glass(Modifier.fillMaxWidth(), RoundedCornerShape(28.dp)) {
        Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Sec("Quick Connect code")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { "482913".forEach { c -> Box(Modifier.size(44.dp, 56.dp).clip(RoundedCornerShape(12.dp)).background(MojaLossColors.Ink.copy(alpha = .07f)).border(.75.dp, MojaLossColors.GlassRim, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Text("$c", style = T3.display.copy(fontSize = 26.sp), color = MojaLossColors.Ink) } } }
            Text("On a signed-in device open Quick Connect and enter this code. Waiting for approval…", style = T3.meta, color = MojaLossColors.SecondaryInk, textAlign = TextAlign.Center)
            LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape), color = MojaLossColors.Forest, trackColor = MojaLossColors.Ink.copy(alpha = .1f))
            Primary("Open mojaloss.stream to approve", Icons.Outlined.OpenInNew, Modifier.fillMaxWidth())
            Text("New code", style = T3.card, color = MojaLossColors.Ink)
        }
    }
    Text("Server 12.2.0 · Quick Connect enabled", style = T3.meta, color = MojaLossColors.SecondaryInk, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
}

/* Search */
@Composable private fun SearchField(q: String) = Glass(Modifier.fillMaxWidth(), CircleShape) {
    Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Search, null, tint = MojaLossColors.Ink)
        Text(q.ifEmpty { "Movies, shows, actors" }, Modifier.weight(1f).padding(horizontal = 10.dp), style = T3.card.copy(fontWeight = FontWeight.Medium), color = if (q.isEmpty()) MojaLossColors.SecondaryInk else MojaLossColors.Ink)
        if (q.isNotEmpty()) Icon(Icons.Outlined.Close, "Clear", tint = MojaLossColors.Ink) else Icon(Icons.Outlined.Mic, "Voice", tint = MojaLossColors.Ink)
    }
}
@Composable fun V4SearchEmpty() = Screen("Search") {
    SearchField("")
    Sec("Recent"); listOf("batman", "ted lasso", "korean drama").forEach { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.History, null, tint = MojaLossColors.SecondaryInk); Text("  $it", style = T3.card, color = MojaLossColors.Ink) } }
    Sec("Browse by"); Chips("Movies" to false, "Series" to false, "4K" to false, "New today" to false)
    Chips("English" to false, "Hindi" to false, "Korean" to false, "Tamil" to false, "Japanese" to false)
    Column { HeaderAll("Trending searches", null); Strip { sample4k.forEach { Artwork(it, 104.dp, 2f / 3f) } } }
}
@Composable fun V4SearchResults() = Screen("Search") {
    SearchField("batman")
    Chips("All · 24" to true, "Movies · 17" to false, "Series · 7" to false, "4K" to false, "English" to false)
    Text("Top result", style = T3.title, color = MojaLossColors.Ink)
    Row(verticalAlignment = Alignment.CenterVertically) { Artwork(SampleTitle("The Batman", 0xFF3A2A4A, fourK = true), 120.dp, 2f / 3f, label = false)
        Column(Modifier.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text("The Batman", style = T3.title, color = MojaLossColors.Ink); Text("Movie · 2022 · 2h 56m", style = T3.meta, color = MojaLossColors.SecondaryInk); Row { FourK() }; Primary("Play", Icons.Outlined.PlayArrow) } }
    Text("More results", style = T3.title, color = MojaLossColors.Ink)
    PosterGrid(listOf(SampleTitle("Batman Begins", 0xFF2A2A3A, sub = "2005", fourK = true), SampleTitle("Batman: The Animated Series", 0xFF4A2A1A, sub = "Series"), SampleTitle("Batman vs. TMNT", 0xFF1F4A3A, sub = "2019"), SampleTitle("The Dark Knight", 0xFF1A2A3A, sub = "2008", fourK = true), SampleTitle("Batman Returns", 0xFF3A1A2A, sub = "1992"), SampleTitle("The Lego Batman Movie", 0xFF5A4A1A, sub = "2017")))
}

/* Browse */
@Composable fun V4Browse() = Screen("Library", search = true, trailing = { RoundIcon(Icons.Outlined.Tune, "Filters") }) {
    Text("11,786 titles · 9,882 movies · 1,904 series", style = T3.meta, color = MojaLossColors.SecondaryInk)
    Chips("All" to true, "Movies" to false, "Series" to false, "4K" to false)
    Chips("Sort: Latest release" to false, "Genre: Any" to false, "Years: Any" to false, "Language: Any" to false)
    PosterGrid(allTitles.take(9).map { it.copy(sub = "") })
}

/* Platform */
@Composable internal fun LogoTile(slug: String, size: Dp) { val l = platformLogo(slug)!!
    Box(Modifier.size(size).clip(RoundedCornerShape(size / 3.2f)).background(Color(l.brand)), contentAlignment = Alignment.Center) { Image(painterResource(l.drawable), null, Modifier.size(size / 2), colorFilter = ColorFilter.tint(Color.White)) } }
@Composable fun V4Platform() = Screen(null, search = true) {
    Box(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        RoundIcon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
        Column(Modifier.align(Alignment.Center).padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) { LogoTile("netflix", 72.dp); Spacer(Modifier.height(10.dp)); Text("Netflix", style = T3.title.copy(fontSize = 22.sp), color = MojaLossColors.Ink); Text("214 titles in your library", style = T3.meta, color = MojaLossColors.SecondaryInk) }
        Box(Modifier.align(Alignment.TopEnd)) { RoundIcon(Icons.Outlined.Tune, "Filters") }
    }
    Chips("All" to true, "Movies" to false, "Series" to false, "Latest release" to false, "Drama" to false)
    PosterGrid(allTitles.take(9).map { it.copy(sub = "") })
}
@Composable fun V4PlatformFilters() = Box(Modifier.fillMaxSize()) {
    V4Platform()
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .5f)))
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(MojaLossColors.SurfaceHigh).border(.75.dp, MojaLossColors.GlassRim, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).clip(CircleShape).background(MojaLossColors.SecondaryInk.copy(alpha = .5f)))
        Text("Filter Netflix", style = T3.title, color = MojaLossColors.Ink)
        Sec("Sort by"); Chips("Latest release" to true, "Recently added" to false, "Title A–Z" to false, "Rating" to false)
        Sec("Genre"); Chips("Any" to false, "Drama" to true, "Comedy" to false, "Thriller" to false, "Animation" to false)
        Sec("Release years"); Chips("Any" to false, "This year" to false, "Last 3 years" to true, "2010s" to false, "2000s" to false)
        Sec("Language"); Chips("Any" to true, "English" to false, "Korean" to false, "Hindi" to false)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Box(Modifier.weight(1f).heightIn(min = 52.dp).clip(CircleShape).border(.75.dp, MojaLossColors.GlassRim, CircleShape), contentAlignment = Alignment.Center) { Text("Reset", style = T3.card, color = MojaLossColors.Ink) }
            Primary("Show 38 titles", modifier = Modifier.weight(2f)) }
    }
}

/* New today */
@Composable fun V4NewToday() = Screen("New today", search = true) {
    Text("Friday, Oct 23 · 7 new in your library", style = T3.meta, color = MojaLossColors.SecondaryInk)
    Chips("All" to true, "Episodes" to false, "Movies" to false, "4K" to false, "Following" to false)
    Sec("Episodes"); sampleToday.forEachIndexed { i, t -> ListRow(t, t.name, (t.episode ?: "") + if (i < 2) " · Auto-downloaded · Wi-Fi" else " · 52 min", if (i < 2) Icons.Outlined.DownloadDone else Icons.Outlined.Download) }
    Sec("Upgraded to 4K"); sample4k.take(2).forEach { ListRow(it, it.name, "Movie · ${it.sub} · now 2160p", Icons.Outlined.PlayArrow) }
}

/* Collections */
@Composable fun V4Collections() = Screen("Collections", search = true) {
    Text("Curated lists, showing only titles in your library", style = T3.meta, color = MojaLossColors.SecondaryInk)
    (sampleCollections + listOf("Top 100 Action" to "63 in library", "Top 100 Animation" to "44 in library")).forEachIndexed { i, (n, c) ->
        Box(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(collHues[i % 4].map { Color(it) } + Color(0xFF0B110E)))) {
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = .7f), .8f to Color.Transparent)))
            Column(Modifier.align(Alignment.CenterStart).padding(18.dp)) { Text(n, style = T3.title, color = Color.White); Text(c, style = T3.meta, color = Color.White.copy(alpha = .78f)) }
            Icon(Icons.Outlined.ChevronRight, null, Modifier.align(Alignment.CenterEnd).padding(16.dp), tint = Color.White)
        }
    }
}
@Composable fun V4Collection() = Screen("IMDb Top 250", search = true) {
    Text("142 of 250 in your library · ranked", style = T3.meta, color = MojaLossColors.SecondaryInk)
    Chips("Ranked" to true, "Movies" to false, "Series" to false, "4K" to false, "Not watched" to false)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { allTitles.take(9).chunked(3).forEachIndexed { r, row -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEachIndexed { c, t -> Artwork(t.copy(sub = ""), 113.dp, 2f / 3f, rank = r * 3 + c + 1) } } } }
}

/* Coming soon */
@Composable fun V4Coming() = Screen("Coming soon", search = true) {
    Chips("This week" to true, "Next week" to false, "Digital" to false, "Episodes" to false)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("FRI" to "23", "SAT" to "24", "SUN" to "25", "MON" to "26", "TUE" to "27", "WED" to "28").forEachIndexed { i, (d, n) ->
        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (i == 1) MojaLossColors.Sage else Color.Transparent).border(.75.dp, MojaLossColors.GlassRim, RoundedCornerShape(14.dp)).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(d, style = T3.badge, color = if (i == 1) MojaLossColors.SelectedInk else MojaLossColors.SecondaryInk); Text(n, style = T3.title, color = if (i == 1) MojaLossColors.SelectedInk else MojaLossColors.Ink) } } }
    listOf("Saturday, Oct 24" to listOf(SampleTitle("Spider-Man: Brand New Day", 0xFF6B1E1E) to "Digital release · Movie"), "Monday, Oct 26" to listOf(SampleTitle("Lanterns", 0xFF1F4A3A) to "S1 E1 · Series premiere", SampleTitle("Elsbeth", 0xFF2E4A62) to "S3 E5 · You follow this"),
        "Wednesday, Oct 28" to listOf(SampleTitle("Wuthering Heights", 0xFF4A3A2A) to "Digital release · Movie")).forEach { (day, items) ->
        Sec(day); items.forEach { (t, l) -> ListRow(t, t.name, l, Icons.Outlined.NotificationsNone) } }
    Text("Release dates come from mojaloss.stream and may change.", style = T3.meta, color = MojaLossColors.SecondaryInk)
}

/* Movie detail */
@Composable fun V4MovieDetail() = Box(Modifier.fillMaxSize()) { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
    Box(Modifier.fillMaxWidth().height(360.dp).background(Brush.linearGradient(listOf(Color(0xFF6A4B1F), Color(0xFF2A1E10), Color(0xFF0B110E))))) {
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = .35f), .3f to Color.Transparent, 1f to MojaLossColors.Porcelain)))
        Box(Modifier.padding(16.dp)) { RoundIcon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", true) }
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row { FourK() }; Text("Zombieland", style = T3.display, color = MojaLossColors.Ink)
            Text("Comedy · Horror · 2009 · 1h 28m · ★ 7.6 · English", style = T3.meta, color = MojaLossColors.SecondaryInk) } }
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { Primary("Play", Icons.Outlined.PlayArrow, Modifier.weight(1f)); RoundIcon(Icons.Outlined.Download, "Download"); RoundIcon(Icons.Outlined.Add, "My List"); RoundIcon(Icons.Outlined.Movie, "Trailer") }
        Glass(Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Download, null, tint = MojaLossColors.Forest)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text("Download for the subway", style = T3.card, color = MojaLossColors.Ink); Text("Original 4K 18.2 GB · High 1080p 2.1 GB · Data saver 720p 900 MB", style = T3.meta, color = MojaLossColors.SecondaryInk) } } }
        Text("A wary college student and three strangers cross a zombie-overrun America, following a strict set of rules to survive.", style = T3.card.copy(fontWeight = FontWeight.Normal, lineHeight = 19.sp), color = MojaLossColors.Ink)
        Sec("Audio & subtitles"); Text("English 5.1 · Subtitles: English, Spanish, Bengali", style = T3.meta, color = MojaLossColors.Ink)
        Column { HeaderAll("More like this"); Strip { sample4k.drop(1).forEach { Artwork(it, 104.dp, 2f / 3f) } } }
        Text("Report a problem with this title ›", style = T3.card, color = MojaLossColors.Ink)
    } } }

/* Player */
@Composable private fun PlayerFrame(content: @Composable BoxScope.() -> Unit) = Box(Modifier.fillMaxSize().background(Color.Black)) {
    Box(Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(16f / 9f).background(Brush.linearGradient(listOf(Color(0xFF3D5A3A), Color(0xFF101814)))))
    content() }
@Composable private fun Controls(buffering: Boolean) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .45f))) {
        Row(Modifier.padding(16.dp).padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) { RoundIcon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", true)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text("Ted Lasso", style = T3.title, color = Color.White); Text("S4 E2 · The Strategy", style = T3.meta, color = Color.White.copy(alpha = .75f)) }
            RoundIcon(Icons.Outlined.PictureInPicture, "Picture in picture", true); Spacer(Modifier.width(8.dp)); RoundIcon(Icons.Outlined.Subtitles, "Subtitles", true) }
        Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(36.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Replay10, "Back 10 s", Modifier.size(40.dp), tint = Color.White)
            Box(Modifier.size(76.dp).clip(CircleShape).background(Color.White.copy(alpha = .16f)).border(.75.dp, Color.White.copy(alpha = .3f), CircleShape), contentAlignment = Alignment.Center) {
                if (buffering) CircularProgressIndicator(Modifier.size(40.dp), color = Mint3, strokeWidth = 3.dp) else Icon(Icons.Outlined.Pause, "Pause", Modifier.size(40.dp), tint = Color.White) }
            Icon(Icons.Outlined.Forward10, "Forward 10 s", Modifier.size(40.dp), tint = Color.White) }
        Column(Modifier.align(Alignment.BottomCenter).padding(18.dp).padding(bottom = 20.dp)) {
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = .25f))) {
                Box(Modifier.fillMaxWidth(.58f).fillMaxHeight().background(Color.White.copy(alpha = .45f))); Box(Modifier.fillMaxWidth(.41f).fillMaxHeight().background(Mint3)) }
            Row(Modifier.padding(top = 8.dp)) { Text("17:12", style = T3.meta, color = Color.White); Spacer(Modifier.weight(1f)); Text("-24:31", style = T3.meta, color = Color.White) }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("1.0×", "Audio: English", "Next episode ›").forEach { Text(it, Modifier.clip(CircleShape).background(Color.White.copy(alpha = .14f)).padding(horizontal = 12.dp, vertical = 8.dp), style = T3.meta, color = Color.White) } }
        }
    } }
@Composable fun V4PlayerControls() = PlayerFrame { Controls(false) }
@Composable fun V4PlayerBuffering() = PlayerFrame { Controls(true)
    Column(Modifier.align(Alignment.TopCenter).padding(top = 110.dp).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.clip(CircleShape).background(Color.Black.copy(alpha = .6f)).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CloudOff, null, Modifier.size(16.dp), tint = Mint3); Text("  No signal · playing from buffer (2:40 left) · resumes automatically", style = T3.meta, color = Color.White) }
    }
    Glass(Modifier.align(Alignment.BottomCenter).padding(horizontal = 18.dp).padding(bottom = 150.dp).fillMaxWidth(), RoundedCornerShape(20.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.SignalCellularAlt1Bar, null, tint = MojaLossColors.Ink)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text("Slow connection", style = T3.card, color = MojaLossColors.Ink); Text("Download this episode for smooth playback underground?", style = T3.meta, color = MojaLossColors.SecondaryInk) }
            Text("Download", Modifier.clip(CircleShape).background(MojaLossColors.Forest).padding(horizontal = 14.dp, vertical = 10.dp), style = T3.card, color = MojaLossColors.OnForest) } } }
@Composable fun V4PlayerSubtitles() = PlayerFrame { Controls(false)
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(MojaLossColors.SurfaceHigh).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Subtitles", style = T3.title, color = MojaLossColors.Ink)
        listOf("Off" to false, "English" to true, "English (SDH)" to false, "Spanish" to false, "Bengali" to false).forEach { (l, s) -> Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(if (s) MojaLossColors.Sage.copy(alpha = .5f) else Color.Transparent).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(l, Modifier.weight(1f), style = T3.card, color = MojaLossColors.Ink); if (s) Icon(Icons.Outlined.Check, "Selected", tint = MojaLossColors.Ink) } }
        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.AddComment, null, tint = MojaLossColors.Ink); Column(Modifier.padding(start = 12.dp)) { Text("Request subtitles…", style = T3.card, color = MojaLossColors.Ink); Text("Needs mojaloss.stream sign-in · coming later", style = T3.meta, color = MojaLossColors.SecondaryInk) } }
        Sec("Style"); Chips("Small" to false, "Medium" to true, "Large" to false, "Background" to true)
    } }

/* Downloads (design B in v4 style) */
@Composable fun V4Downloads() = Screen("Downloads", search = false, trailing = { RoundIcon(Icons.Outlined.Settings, "Download settings") }) {
    Glass(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row { Text("2.9 GB used", style = T3.card, color = MojaLossColors.Ink); Spacer(Modifier.weight(1f)); Text("41.2 GB free", style = T3.meta, color = MojaLossColors.SecondaryInk) }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MojaLossColors.Ink.copy(alpha = .1f))) { Box(Modifier.fillMaxWidth(.07f).fillMaxHeight().background(MojaLossColors.Forest)) }
        Text("Wi-Fi only · auto-download on for 2 shows", style = T3.meta, color = MojaLossColors.SecondaryInk) } }
    Sec("Downloading"); ListRow(SampleTitle("No Strings", 0xFF4A2F3F), "No Strings · S1 E2", "312 of 780 MB · 40% · Wi-Fi", Icons.Outlined.Pause)
    Sec("Series")
    listOf(Triple(SampleTitle("Sample Series A", 0xFF2E4A62), "Sample Series A", "Season 1 · 3 episodes · 1.0 GB"), Triple(SampleTitle("Ted Lasso", 0xFF3D5A3A, fourK = true), "Ted Lasso · Auto", "Season 4 · 2 episodes · 1.4 GB · next 2 kept")).forEach { (t, a, b) -> ListRow(t, a, b, Icons.Outlined.ChevronRight) }
    Sec("Movies"); ListRow(SampleTitle("Matchbox: The Movie", 0xFF6A4B1F), "Matchbox: The Movie", "2026 · 1.4 GB · ready offline", Icons.Outlined.MoreVert)
    Text("Swipe a row left to delete · Undo for 5 s", style = T3.meta, color = MojaLossColors.SecondaryInk)
}

/* My List */
@Composable fun V4MyList() = Screen("My List", search = true) {
    Chips("All · 12" to true, "Movies" to false, "Series" to false, "Not started" to false, "Downloaded" to false)
    PosterGrid(allTitles.take(9).mapIndexed { i, t -> t.copy(sub = if (i % 3 == 0) "Downloaded" else "") })
}

/* Request / report */
@Composable fun V4Request() = Screen("Request or report") {
    Text("Requests and reports go to mojaloss.stream. You'll finish there; the app never asks for your site password.", style = T3.meta, color = MojaLossColors.SecondaryInk)
    listOf(Triple(Icons.Outlined.AddCircleOutline, "Request a movie or show", "Can't find it? Ask for it to be added"), Triple(Icons.Outlined.ReportProblem, "Report a problem", "Playback, audio sync, wrong title or artwork"),
        Triple(Icons.Outlined.Subtitles, "Request subtitles", "Pick a title and language"), Triple(Icons.Outlined.ListAlt, "My requests", "See status on the site")).forEach { (i, a, b) ->
        Glass(Modifier.fillMaxWidth()) { Row(Modifier.heightIn(min = 72.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Icon(i, null, tint = MojaLossColors.Ink)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) { Text(a, style = T3.card, color = MojaLossColors.Ink); Text(b, style = T3.meta, color = MojaLossColors.SecondaryInk) }
            Icon(Icons.Outlined.OpenInNew, "Opens site", tint = MojaLossColors.Ink) } } }
    Sec("Context sent"); Text("Title: Zombieland (2009) · App 0.1.22 · no account details", style = T3.meta, color = MojaLossColors.Ink)
}

/* Settings */
@Composable fun V4Settings() = Screen("Settings") {
    Glass(Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.SystemUpdate, null, tint = MojaLossColors.Forest)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text("Update available · 0.1.22", style = T3.card, color = MojaLossColors.Ink); Text("4.8 MB · New today, 4K badges", style = T3.meta, color = MojaLossColors.SecondaryInk) }
        Text("Install", Modifier.clip(CircleShape).background(MojaLossColors.Forest).padding(horizontal = 14.dp, vertical = 10.dp), style = T3.card, color = MojaLossColors.OnForest) } }
    @Composable fun group(title: String, rows: List<Triple<ImageVector, String, String>>) { Sec(title); Glass(Modifier.fillMaxWidth()) { Column { rows.forEachIndexed { i, (ic, a, b) ->
        Row(Modifier.heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { Icon(ic, null, tint = MojaLossColors.Ink)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) { Text(a, style = T3.card, color = MojaLossColors.Ink); Text(b, style = T3.meta, color = MojaLossColors.SecondaryInk) }
            Icon(Icons.Outlined.ChevronRight, null, tint = MojaLossColors.SecondaryInk) }
        if (i < rows.lastIndex) Box(Modifier.fillMaxWidth().padding(start = 54.dp).height(.5.dp).background(MojaLossColors.GlassRim)) } } } }
    group("Account", listOf(Triple(Icons.Outlined.Person, "Juel", "Signed in with Quick Connect · ML server"), Triple(Icons.Outlined.Logout, "Sign out", "Downloads stay on this device")))
    group("Playback & downloads", listOf(Triple(Icons.Outlined.HighQuality, "Streaming quality", "Auto · data saver on mobile"), Triple(Icons.Outlined.Wifi, "Download over", "Wi-Fi only"), Triple(Icons.Outlined.Storage, "Download quality", "High 1080p"), Triple(Icons.Outlined.Subtitles, "Subtitles", "English · Medium")))
    group("Appearance", listOf(Triple(Icons.Outlined.DarkMode, "Theme", "System"), Triple(Icons.Outlined.Animation, "Reduce motion", "Follow system")))
    group("About", listOf(Triple(Icons.Outlined.Update, "Check for updates", "Installed 0.1.21 · last checked 9:40 AM"), Triple(Icons.Outlined.Feedback, "Request or report", "Opens mojaloss.stream"), Triple(Icons.Outlined.Info, "Licences", "Simple Icons CC0 and open-source notices")))
}
