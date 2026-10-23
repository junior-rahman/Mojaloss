package com.mojaloss.app.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mojaloss.app.feature.ui.platformLogo
import com.mojaloss.core.ui.MojaLossColors

/* Home v3: same order as shipped 0.1.21, no navigation bar; floating Search pill. Test-only, SAMPLE DATA. */

private object T3 {
    val display = TextStyle(fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
    val title = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp)
    val card = TextStyle(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
    val meta = TextStyle(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp)
    val badge = TextStyle(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
}
private val R16 = RoundedCornerShape(16.dp)
private val R20 = RoundedCornerShape(20.dp)
private val R28 = RoundedCornerShape(28.dp)
private val Mint = Color(0xFFD5E8D4)

@Composable private fun Pill(text: String, strong: Boolean) = Text(text,
    Modifier.clip(RoundedCornerShape(6.dp)).background(if (strong) Mint else Color.Black.copy(alpha = .55f))
        .then(if (strong) Modifier else Modifier.border(.75.dp, Color.White.copy(alpha = .45f), RoundedCornerShape(6.dp)))
        .padding(horizontal = 6.dp, vertical = 2.dp), style = T3.badge, color = if (strong) Color(0xFF14301F) else Color.White)
@Composable fun NewEp(ep: String) = Pill("NEW · $ep", true)
@Composable fun FourK() = Pill("4K", false)

@Composable private fun Artwork(t: SampleTitle, w: Dp, ratio: Float, label: Boolean = true, rank: Int? = null, progress: Float? = null) =
    Box(Modifier.size(w, w / ratio).clip(R16)
        .background(Brush.linearGradient(listOf(Color(t.hue).copy(alpha = 1f), Color(t.hue).copy(red = .2f).copy(alpha = .9f), Color(0xFF0B110E))))) {
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Transparent, .55f to Color.Transparent, 1f to Color.Black.copy(alpha = .72f))))
        Box(Modifier.matchParentSize().border(.75.dp, Color.White.copy(alpha = .10f), R16))
        Column(Modifier.align(Alignment.TopStart).padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            t.episode?.takeIf { t.newEp }?.let { NewEp(it) }; if (t.fourK) FourK()
        }
        rank?.let { Text("$it", Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 2.dp), style = TextStyle(fontSize = 52.sp, fontWeight = FontWeight.Black), color = Color.White.copy(alpha = .22f)) }
        if (label) Column(Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 10.dp, bottom = if (progress != null) 14.dp else 10.dp)) {
            Text(t.name, style = T3.card, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (t.sub.isNotEmpty()) Text(if (t.episode != null && !t.newEp) "${t.episode} · ${t.sub}" else t.sub, style = T3.meta, color = Color.White.copy(alpha = .72f), maxLines = 1)
        }
        progress?.let { p -> Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 7.dp).fillMaxWidth().height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = .22f))) {
            Box(Modifier.fillMaxWidth(p).fillMaxHeight().background(Mint)) } }
    }

@Composable private fun Header(title: String, action: String? = null) = Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(title, Modifier.weight(1f), style = T3.title, color = MojaLossColors.Ink)
    action?.let { Text(it, style = T3.meta, color = MojaLossColors.SecondaryInk); Icon(Icons.Outlined.ChevronRight, null, Modifier.size(16.dp), tint = MojaLossColors.SecondaryInk) }
}
@Composable private fun Strip(gap: Dp = 10.dp, content: @Composable RowScope.() -> Unit) = Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(gap), content = content)

@Composable private fun Glass(modifier: Modifier = Modifier, shape: RoundedCornerShape = R20, content: @Composable BoxScope.() -> Unit) = Box(modifier.clip(shape)
    .background(Brush.verticalGradient(listOf(MojaLossColors.GlassTop.copy(alpha = .70f), MojaLossColors.GlassBottom.copy(alpha = .55f))))
    .border(.75.dp, MojaLossColors.GlassRim.copy(alpha = .6f), shape), content = content)

@Composable private fun TopBar() = Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
    Text("MojaLoss", Modifier.weight(1f), style = T3.title.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp), color = MojaLossColors.Ink)
    listOf(Icons.Outlined.BookmarkBorder to "My List", Icons.Outlined.Download to "Downloads").forEach { (i, d) ->
        Box(Modifier.padding(start = 8.dp).size(40.dp).clip(CircleShape).background(MojaLossColors.ControlGlass.copy(alpha = .6f)).border(.75.dp, MojaLossColors.GlassRim.copy(alpha = .5f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(i, d, Modifier.size(20.dp), tint = MojaLossColors.Ink) }
    }
}

@Composable private fun Featured(h: Dp) = Column {
    Box(Modifier.fillMaxWidth().height(h).clip(R28).background(Brush.linearGradient(listOf(Color(0xFF557A4E), Color(0xFF243A2B), Color(0xFF0B110E))))) {
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Transparent, .45f to Color.Transparent, 1f to Color.Black.copy(alpha = .78f))))
        Box(Modifier.matchParentSize().border(.75.dp, Color.White.copy(alpha = .12f), R28))
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { NewEp("S4 E2"); FourK() }
            Text("Ted Lasso", style = T3.display, color = Color.White)
            Text("Comedy · 2020 · 4 seasons", style = T3.meta, color = Color.White.copy(alpha = .75f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.clip(CircleShape).background(Mint).padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.PlayArrow, null, Modifier.size(20.dp), tint = Color(0xFF14301F)); Text(" Play", style = T3.card, color = Color(0xFF14301F)) }
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = .14f)).border(.75.dp, Color.White.copy(alpha = .3f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Add, "My List", Modifier.size(20.dp), tint = Color.White) }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
        repeat(5) { i -> Box(Modifier.padding(horizontal = 3.dp).height(5.dp).width(if (i == 0) 18.dp else 5.dp).clip(CircleShape).background(if (i == 0) MojaLossColors.Ink else MojaLossColors.SecondaryInk.copy(alpha = .4f))) }
    }
}

private val logoSlugs = listOf("netflix", "prime", "hbo", "hulu", "apple", "paramount", "crunchyroll")
@Composable private fun Logos() = Strip(12.dp) {
    logoSlugs.forEach { s -> val l = platformLogo(s)!!
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color(l.brand)).border(.75.dp, Color.White.copy(alpha = .16f), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            Image(painterResource(l.drawable), s, Modifier.size(26.dp), colorFilter = ColorFilter.tint(Color.White)) } }
}

@Composable private fun Coming(d: Triple<String, String, String>) = Glass(Modifier.width(168.dp), R16) {
    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(38.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(d.first.substringBefore(' ').uppercase(), style = T3.badge, color = MojaLossColors.SecondaryInk)
            Text(d.first.substringAfter(' '), style = T3.title.copy(fontSize = 20.sp), color = MojaLossColors.Ink)
        }
        Column(Modifier.padding(start = 8.dp)) {
            Text(d.second, style = T3.card, color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(d.third, style = T3.meta, color = MojaLossColors.SecondaryInk)
        }
    }
}
@Composable private fun Collection(name: String, count: String, hues: List<Long>) = Box(Modifier.width(220.dp).height(120.dp).clip(R20)
    .background(Brush.linearGradient(hues.map { Color(it) } + Color(0xFF0B110E)))) {
    Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = .65f), .7f to Color.Transparent)))
    Box(Modifier.matchParentSize().border(.75.dp, Color.White.copy(alpha = .12f), R20))
    Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
        Text("COLLECTION", style = T3.badge, color = Mint)
        Text(name, style = T3.title.copy(fontSize = 16.sp), color = Color.White)
        Text(count, style = T3.meta, color = Color.White.copy(alpha = .72f))
    }
}
@Composable private fun SearchPill(modifier: Modifier) = Row(modifier.clip(CircleShape)
    .background(MojaLossColors.NavigationGlass.copy(alpha = .92f)).border(.75.dp, MojaLossColors.GlassRim, CircleShape).padding(horizontal = 22.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically) {
    Icon(Icons.Outlined.Search, null, Modifier.size(20.dp), tint = MojaLossColors.Ink); Text("  Search movies & shows", style = T3.card.copy(fontWeight = FontWeight.Medium), color = MojaLossColors.Ink)
}

private val collHues = listOf(listOf(0xFF8A6A2A, 0xFF3A2A10), listOf(0xFF7A1E2A, 0xFF2A0E14), listOf(0xFF2A4A6A, 0xFF101C2A), listOf(0xFF3A5A3A, 0xFF102010))

@Composable fun HomeV3(wide: Boolean) = Box(Modifier.fillMaxSize()) {
    val cw = if (wide) 210.dp else 168.dp; val pw = if (wide) 132.dp else 112.dp
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (wide) 28.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(26.dp)) {
        Column {
            TopBar()
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                Box(Modifier.weight(1.15f)) { Featured(300.dp) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                    Column { Header("Continue watching"); Strip { sampleContinue.forEachIndexed { i, t -> Artwork(t, cw, 16f / 9f, progress = listOf(.62f, .85f, .2f)[i]) } } }
                    Logos()
                    Column { Header("New today", "All"); Strip { sampleToday.forEach { Artwork(it.copy(sub = ""), 104.dp, 2f / 3f) } } }
                }
            } else Featured(340.dp)
        }
        if (!wide) {
            Column { Header("Continue watching"); Strip { sampleContinue.forEachIndexed { i, t -> Artwork(t, cw, 16f / 9f, progress = listOf(.62f, .85f, .2f)[i]) } } }
            Logos()
            Column { Header("New today", "All"); Strip { sampleToday.forEach { Artwork(it.copy(sub = ""), pw, 2f / 3f) } } }
        }
        Column { Header("Trending"); Strip(12.dp) { (sample4k.take(2) + sampleToday.drop(2)).forEachIndexed { i, t -> Artwork(t.copy(sub = if (t.sub == "Series") "Series" else "Movie · ${t.sub}"), if (wide) 300.dp else 250.dp, 16f / 10f, rank = i + 1) } } }
        Column { Header("Recently upgraded to 4K", "All"); Strip { sample4k.forEach { Artwork(it, pw, 2f / 3f) } } }
        Column { Header("Collections", "All"); Strip(12.dp) { sampleCollections.forEachIndexed { i, (n, c) -> Collection(n, c, collHues[i]) } } }
        Column { Header("Coming soon", "Calendar"); Strip { sampleComing.forEach { Coming(it) } } }
    }
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(120.dp).background(Brush.verticalGradient(listOf(Color.Transparent, MojaLossColors.Porcelain.copy(alpha = .85f)))))
    SearchPill(Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp))
}

@Composable fun SeriesDetailV3() = Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(400.dp).background(Brush.linearGradient(listOf(Color(0xFF557A4E), Color(0xFF243A2B), Color(0xFF0B110E))))) {
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = .35f), .3f to Color.Transparent, 1f to MojaLossColors.Porcelain)))
            Box(Modifier.padding(16.dp).size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = .35f)), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = Color.White) }
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { NewEp("S4 E2"); FourK() }
                Text("Ted Lasso", style = T3.display, color = MojaLossColors.Ink)
                Text("Comedy · 2020 · 4 seasons · English", style = T3.meta, color = MojaLossColors.SecondaryInk)
            }
        }
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.weight(1f).clip(CircleShape).background(Mint).padding(vertical = 13.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.PlayArrow, null, tint = Color(0xFF14301F)); Text(" Play S4 E2", style = T3.card, color = Color(0xFF14301F)) }
                listOf(Icons.Outlined.Download to "Download", Icons.Outlined.Add to "My List").forEach { (i, d) ->
                    Box(Modifier.size(48.dp).clip(CircleShape).background(MojaLossColors.ControlGlass.copy(alpha = .6f)).border(.75.dp, MojaLossColors.GlassRim, CircleShape), contentAlignment = Alignment.Center) { Icon(i, d, tint = MojaLossColors.Ink) } }
            }
            Glass(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(MojaLossColors.Forest.copy(alpha = .18f)), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Wifi, null, Modifier.size(18.dp), tint = MojaLossColors.Forest) }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("Auto-download new episodes · Wi-Fi", style = T3.card, color = MojaLossColors.Ink)
                        Text("Keeps the next 2 ready offline · 1.4 GB", style = T3.meta, color = MojaLossColors.SecondaryInk)
                    }
                    Switch(true, {}, colors = SwitchDefaults.colors(checkedTrackColor = MojaLossColors.Forest, checkedThumbColor = MojaLossColors.OnForest))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Season 4", "Season 3", "Season 2", "Season 1").forEachIndexed { i, s ->
                Text(s, Modifier.clip(CircleShape).background(if (i == 0) MojaLossColors.Sage else Color.Transparent).border(.75.dp, MojaLossColors.GlassRim, CircleShape).padding(horizontal = 14.dp, vertical = 8.dp),
                    style = T3.meta, color = if (i == 0) MojaLossColors.SelectedInk else MojaLossColors.Ink) } }
            listOf(Triple("2", "The Strategy", "NEW"), Triple("1", "Kickoff", "DONE")).forEach { (n, name, st) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(132.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Color(0xFF3D5A3A), Color(0xFF0B110E))))) {
                        Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) { if (st == "NEW") NewEp("S4 E$n"); FourK() } }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("$n. $name", style = T3.card, color = MojaLossColors.Ink)
                        Text(if (st == "NEW") "Auto-downloaded · ready offline · 38 min" else "Watched · 41 min", style = T3.meta, color = MojaLossColors.SecondaryInk)
                    }
                    Icon(if (st == "NEW") Icons.Outlined.DownloadDone else Icons.Outlined.CheckCircle, null, tint = MojaLossColors.Forest)
                }
            }
        }
    }
}
