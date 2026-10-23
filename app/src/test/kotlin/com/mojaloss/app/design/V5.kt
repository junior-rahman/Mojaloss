package com.mojaloss.app.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mojaloss.core.ui.MojaLossColors

/* v5 visual pass. Test-only, SAMPLE DATA. */

private val heroHue = Color(0xFF557A4E)

@Composable private fun AmbientGlow(hue: Color, h: Dp) = Box(Modifier.fillMaxWidth().height(h).background(Brush.radialGradient(listOf(hue.copy(alpha = .55f), hue.copy(alpha = .18f), Color.Transparent), center = Offset(300f, 500f), radius = 1600f)))

@Composable private fun ImmersiveHero(h: Dp, wide: Boolean = false) = Box(Modifier.fillMaxWidth().height(h)) {
    Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color(0xFF6E9A63), .55f to Color(0xFF34523A), .85f to Color(0xFF34523A).copy(alpha = .35f), 1f to Color.Transparent)))
    Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = .30f), .18f to Color.Transparent, 1f to Color.Transparent)))
    Column(Modifier.align(Alignment.BottomStart).padding(horizontal = if (wide) 32.dp else 22.dp).padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NewEp("S4 E2")
        Text("Ted Lasso", style = T3.display.copy(fontSize = if (wide) 52.sp else 44.sp, lineHeight = if (wide) 54.sp else 46.sp, letterSpacing = (-1.4).sp, fontWeight = FontWeight.ExtraBold), color = MojaLossColors.Ink)
        Text("Comedy  ·  2020  ·  4 seasons", style = T3.meta.copy(fontWeight = FontWeight.Normal, fontSize = 12.sp), color = MojaLossColors.Ink.copy(alpha = .72f))
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Primary("Play", Icons.Outlined.PlayArrow, Modifier.width(140.dp)); RoundIcon(Icons.Outlined.Add, "My List"); RoundIcon(Icons.Outlined.Info, "Details")
        }
        Row(Modifier.padding(top = 6.dp)) { repeat(5) { i -> Box(Modifier.padding(end = 5.dp).height(3.dp).width(if (i == 0) 20.dp else 6.dp).clip(CircleShape).background(MojaLossColors.Ink.copy(alpha = if (i == 0) .9f else .3f))) } }
    }
}
@Composable private fun TopOverlay() = Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 34.dp), verticalAlignment = Alignment.CenterVertically) {
    Text("MojaLoss", Modifier.weight(1f), style = T3.title.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp), color = Color.White)
    RoundIcon(Icons.Outlined.BookmarkBorder, "My List", true); Spacer(Modifier.width(8.dp)); RoundIcon(Icons.Outlined.FileDownload, "Downloads", true)
}

@Composable fun HomeV5(wide: Boolean) = Box(Modifier.fillMaxSize()) {
    val pw = if (wide) 132.dp else 116.dp; val cw = if (wide) 230.dp else 190.dp
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 110.dp)) {
        Box { AmbientGlow(heroHue, if (wide) 620.dp else 720.dp); ImmersiveHero(if (wide) 470.dp else 560.dp, wide) }
        Column(Modifier.offset(y = if (wide) (-150).dp else (-160).dp).padding(horizontal = if (wide) 32.dp else 20.dp), verticalArrangement = Arrangement.spacedBy(30.dp)) {
            Column { HeaderAll("Continue watching", null); Strip(12.dp) { sampleContinue.forEachIndexed { i, t -> Artwork(t, cw, 16f / 9f, progress = listOf(.62f, .85f, .2f)[i]) } } }
            LogosV5()
            Column { HeaderAll("New today"); Strip(12.dp) { sampleToday.forEach { Artwork(it.copy(sub = ""), pw, 2f / 3f) } } }
            Column { HeaderAll("Trending"); Strip(14.dp) { (sample4k.take(2) + sampleToday.drop(2)).forEachIndexed { i, t -> Artwork(t, if (wide) 320.dp else 270.dp, 16f / 10f, rank = i + 1) } } }
            Column { HeaderAll("Recently upgraded to 4K"); Strip(12.dp) { sample4k.forEach { Artwork(it, pw, 2f / 3f) } } }
            Column { HeaderAll("Collections"); Strip(14.dp) { sampleCollections.forEachIndexed { i, (n, c) -> Collection(n, c, collHues[i]) } } }
        }
    }
    TopOverlay()
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(130.dp).background(Brush.verticalGradient(listOf(Color.Transparent, MojaLossColors.Porcelain.copy(alpha = .9f)))))
    SearchPill(Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp))
}
@Composable private fun LogosV5() = Strip(14.dp) { listOf("netflix", "prime", "hbo", "hulu", "apple", "paramount", "crunchyroll").forEach { LogoTile(it, 56.dp) } }

/* Player v5: minimal centered controls, thin scrubber, chapter thumbnails */
@Composable fun PlayerV5(buffering: Boolean = false) = Box(Modifier.fillMaxSize().background(Color.Black)) {
    Box(Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(16f / 9f).background(Brush.linearGradient(listOf(Color(0xFF3D5A3A), Color(0xFF101814)))))
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = .55f), .25f to Color.Transparent, .6f to Color.Transparent, 1f to Color.Black.copy(alpha = .8f))))
    Row(Modifier.padding(horizontal = 20.dp).padding(top = 34.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = Color.White)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) { Text("Ted Lasso", style = T3.card, color = Color.White); Text("S4 E2", style = T3.meta.copy(fontWeight = FontWeight.Normal), color = Color.White.copy(alpha = .65f)) }
        Icon(Icons.Outlined.Subtitles, "Subtitles", tint = Color.White); Spacer(Modifier.width(22.dp)); Icon(Icons.Outlined.PictureInPictureAlt, "Picture in picture", tint = Color.White)
    }
    Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(52.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Replay10, "Back 10 s", Modifier.size(34.dp), tint = Color.White.copy(alpha = .9f))
        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            if (buffering) androidx.compose.material3.CircularProgressIndicator(Modifier.size(44.dp), color = Mint3, strokeWidth = 2.dp)
            else Icon(Icons.Outlined.Pause, "Pause", Modifier.size(56.dp), tint = Color.White) }
        Icon(Icons.Outlined.Forward10, "Forward 10 s", Modifier.size(34.dp), tint = Color.White.copy(alpha = .9f))
    }
    Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp).padding(bottom = 34.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (buffering) Text("No signal · playing from buffer · 2:40 left", style = T3.meta.copy(fontWeight = FontWeight.Normal), color = Mint3)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Cold open", "Kickoff", "Halftime", "Credits").forEachIndexed { i, c ->
            Column(Modifier.weight(1f)) { Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(Color(0xFF3D5A3A + i * 0x060402L), Color(0xFF101814)))).then(if (i == 1) Modifier.background(Color.White.copy(alpha = .12f)) else Modifier))
                Text(c, Modifier.padding(top = 4.dp), style = T3.meta.copy(fontSize = 10.sp, fontWeight = FontWeight.Normal), color = Color.White.copy(alpha = if (i == 1) 1f else .6f), maxLines = 1) } } }
        Box(Modifier.fillMaxWidth().height(12.dp), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.fillMaxWidth().height(2.dp).clip(CircleShape).background(Color.White.copy(alpha = .22f)))
            Box(Modifier.fillMaxWidth(.58f).height(2.dp).background(Color.White.copy(alpha = .4f)))
            Box(Modifier.fillMaxWidth(.41f).height(2.dp).background(Mint3))
            Box(Modifier.padding(start = 140.dp).size(12.dp).clip(CircleShape).background(Color.White))
        }
        Row { Text("17:12", style = T3.meta.copy(fontWeight = FontWeight.Normal), color = Color.White.copy(alpha = .8f)); Spacer(Modifier.weight(1f)); Text("−24:31", style = T3.meta.copy(fontWeight = FontWeight.Normal), color = Color.White.copy(alpha = .8f)) }
    }
}
@Composable fun PlayerV5Buffering() = Box(Modifier.fillMaxSize()) {
    PlayerV5(true)
    Glass(Modifier.align(Alignment.TopCenter).padding(top = 110.dp).padding(horizontal = 20.dp).fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("Slow connection", style = T3.card, color = MojaLossColors.Ink); Text("Download this episode for the subway?", style = T3.meta.copy(fontWeight = FontWeight.Normal), color = MojaLossColors.SecondaryInk) }
            Primary("Download") } } }
@Composable fun PlayerV5Subtitles() = Box(Modifier.fillMaxSize()) {
    PlayerV5()
    Glass(Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Subtitles", style = T3.title.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp), color = MojaLossColors.Ink)
            listOf("Off" to false, "English" to true, "English (SDH)" to false, "Spanish" to false, "Bengali" to false).forEach { (l, s) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(20.dp)).background(if (s) MojaLossColors.Sage.copy(alpha = .55f) else Color.Transparent).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(l, Modifier.weight(1f), style = T3.card.copy(fontWeight = if (s) FontWeight.SemiBold else FontWeight.Normal), color = MojaLossColors.Ink); if (s) Icon(Icons.Outlined.Check, "Selected", tint = MojaLossColors.Ink) } }
            Text("Request subtitles…  ·  needs site sign-in, later", Modifier.padding(top = 6.dp, start = 14.dp), style = T3.meta.copy(fontWeight = FontWeight.Normal), color = MojaLossColors.SecondaryInk)
        } } }

/* Downloads v5 with storage ring */
@Composable fun DownloadsV5() = Screen("Downloads", trailing = { RoundIcon(Icons.Outlined.Tune, "Download settings") }) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val ring = MojaLossColors.Forest; val track = MojaLossColors.Ink.copy(alpha = .08f)
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) { val st = Stroke(10.dp.toPx(), cap = StrokeCap.Round); drawArc(track, -90f, 360f, false, style = st); drawArc(ring, -90f, 360f * .066f + 8f, false, style = st) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("2.9", style = T3.display.copy(fontSize = 26.sp, letterSpacing = (-0.8).sp), color = MojaLossColors.Ink); Text("GB used", style = T3.meta.copy(fontWeight = FontWeight.Normal), color = MojaLossColors.SecondaryInk) }
        }
        Column(Modifier.padding(start = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("41.2 GB free", style = T3.title, color = MojaLossColors.Ink)
            Text("Wi-Fi only · 6 items ready offline", style = T3.meta.copy(fontWeight = FontWeight.Normal), color = MojaLossColors.SecondaryInk)
            Text("Auto-download on for 2 shows", style = T3.meta.copy(fontWeight = FontWeight.Normal), color = MojaLossColors.SecondaryInk)
        }
    }
    Glass(Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Artwork(SampleTitle("No Strings", 0xFF4A2F3F), 96.dp, 16f / 9f, label = false)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text("No Strings · S1 E2", style = T3.card, color = MojaLossColors.Ink)
            Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(MojaLossColors.Ink.copy(alpha = .1f))) { Box(Modifier.fillMaxWidth(.4f).fillMaxHeight().background(MojaLossColors.Forest)) }
            Text("40% · 312 of 780 MB", style = T3.meta.copy(fontWeight = FontWeight.Normal), color = MojaLossColors.SecondaryInk) }
        Icon(Icons.Outlined.Pause, "Pause", tint = MojaLossColors.Ink) } }
    listOf(Triple(SampleTitle("Ted Lasso", 0xFF3D5A3A), "Ted Lasso", "2 episodes · 1.4 GB · auto"), Triple(SampleTitle("Sample Series A", 0xFF2E4A62), "Sample Series A", "3 episodes · 1.0 GB"), Triple(SampleTitle("Matchbox: The Movie", 0xFF6A4B1F), "Matchbox: The Movie", "Movie · 1.4 GB")).forEach { (t, a, b) ->
        Glass(Modifier.fillMaxWidth()) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(t, 60.dp, 2f / 3f, label = false)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) { Text(a, style = T3.card, color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(b, style = T3.meta.copy(fontWeight = FontWeight.Normal), color = MojaLossColors.SecondaryInk) }
            Icon(Icons.Outlined.ChevronRight, null, tint = MojaLossColors.SecondaryInk) } } }
}
