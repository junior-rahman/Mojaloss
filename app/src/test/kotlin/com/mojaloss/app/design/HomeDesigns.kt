package com.mojaloss.app.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mojaloss.core.model.Destination
import com.mojaloss.core.ui.GlassSurface
import com.mojaloss.core.ui.MojaLossColors
import com.mojaloss.core.ui.SageNavigation

/* Design-only composables for Home redesign previews. Test source set: never shipped. SAMPLE DATA. */

data class SampleTitle(val name: String, val hue: Long, val episode: String? = null, val fourK: Boolean = false, val sub: String = "", val newEp: Boolean = false)

val sampleToday = listOf(
    SampleTitle("Outlander: Blood of My Blood", 0xFF5B3A29, "S2 E6", sub = "Series", newEp = true),
    SampleTitle("Elsbeth", 0xFF2E4A62, "S3 E4", sub = "Series", newEp = true),
    SampleTitle("Ted Lasso", 0xFF3D5A3A, "S4 E2", fourK = true, sub = "Series", newEp = true),
    SampleTitle("Reacher", 0xFF4A2F3F, "S3 E8", sub = "Series", newEp = true),
    SampleTitle("Doc", 0xFF27474A, "S2 E3", sub = "Series"),
)
val sample4k = listOf(
    SampleTitle("Zombieland", 0xFF6A4B1F, fourK = true, sub = "2009"), SampleTitle("Kill Bill: The Whole Bloody Affair", 0xFF6B1E1E, fourK = true, sub = "2011"),
    SampleTitle("Rocky II", 0xFF3B3B5C, fourK = true, sub = "1979"), SampleTitle("X-Men 2", 0xFF1F3B5A, fourK = true, sub = "2003"),
    SampleTitle("Zoolander", 0xFF5A4A2A, fourK = true, sub = "2001"),
)
val sampleContinue = listOf(SampleTitle("Fargo", 0xFF33405A, "S2 E7", sub = "31 min left"), SampleTitle("The Diplomat", 0xFF3E3350, "S3 E2", sub = "12 min left"), SampleTitle("Mobland", 0xFF4A3A2A, "S1 E9", sub = "Downloaded"))
val sampleCollections = listOf("IMDb Top 250" to "142 in library", "Marvel Cinematic Universe" to "28 in library", "IMDb Top 250 TV" to "97 in library", "Top 100 Horror" to "51 in library")
val sampleComing = listOf(Triple("Oct 24", "Spider-Man: Brand New Day", "Digital"), Triple("Oct 26", "Lanterns", "S1 E1"), Triple("Oct 28", "Wuthering Heights", "Digital"), Triple("Oct 31", "Bad Apples", "Digital"), Triple("Nov 2", "Scrubs", "S1 E5"))
val sampleLogos = listOf("N" to 0xFFE50914, "P" to 0xFF00A8E1, "H" to 0xFF1CE783, "HB" to 0xFF000000, "A" to 0xFF000000, "D+" to 0xFF113CCF)

@Composable fun Badge4K(modifier: Modifier = Modifier) = Text("4K", modifier.background(Color(0xE6101814), RoundedCornerShape(5.dp)).border(1.dp, Color(0xFFD8E6D3), RoundedCornerShape(5.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
    color = Color(0xFFD8E6D3), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
@Composable fun EpisodeBadge(text: String, new: Boolean, modifier: Modifier = Modifier) = Text(if (new) "NEW · $text" else text,
    modifier.background(if (new) MojaLossColors.Forest else Color(0xCC101814), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
    color = if (new) MojaLossColors.OnForest else Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)

@Composable fun Art(t: SampleTitle, w: Dp, h: Dp, badges: Boolean = true) = Box(Modifier.size(w, h).clip(RoundedCornerShape(12.dp))
    .background(Brush.linearGradient(listOf(Color(t.hue), Color(t.hue).copy(alpha = .55f), Color(0xFF0E1512))))
    .border(1.dp, MojaLossColors.GlassRim, RoundedCornerShape(12.dp))) {
    if (w > 70.dp) Text(t.name, Modifier.align(Alignment.BottomStart).padding(8.dp), color = Color.White.copy(alpha = .92f), style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (badges) Column(Modifier.align(Alignment.TopStart).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        t.episode?.let { EpisodeBadge(it, t.newEp) }; if (t.fourK) Badge4K()
    }
}

@Composable fun Shelf(title: String, action: String? = "See all", content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MojaLossColors.Ink, fontWeight = FontWeight.SemiBold)
        action?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MojaLossColors.Forest) }
    }
    content()
}

@Composable fun LogoRow() = Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    sampleLogos.forEach { (m, c) -> Box(Modifier.size(44.dp).background(Color(c), RoundedCornerShape(12.dp)).border(1.dp, Color.White.copy(alpha = .18f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        Text(m, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleSmall) } }
}

@Composable fun Hero(height: Dp) = Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(22.dp))
    .background(Brush.linearGradient(listOf(Color(0xFF3D5A3A), Color(0xFF1C2B22), Color(0xFF0E1512)))).border(1.dp, MojaLossColors.GlassRim, RoundedCornerShape(22.dp))) {
    Column(Modifier.align(Alignment.BottomStart).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { EpisodeBadge("S4 E2", true); Badge4K() }
        Text("Ted Lasso", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("New episode today · Comedy · 2020", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({}, colors = ButtonDefaults.buttonColors(MojaLossColors.Forest, MojaLossColors.OnForest), shape = RoundedCornerShape(12.dp)) { Icon(Icons.Outlined.PlayArrow, null); Text("Play") }
            OutlinedButton({}, shape = RoundedCornerShape(12.dp)) { Icon(Icons.Outlined.Download, null, tint = Color.White); Text(" Download", color = Color.White) }
        }
    }
}

@Composable fun CollectionTile(name: String, count: String, i: Int) = GlassSurface(Modifier.size(168.dp, 92.dp), cornerRadius = 16.dp) {
    Row(Modifier.fillMaxSize().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(44.dp).height(64.dp)) {
            listOf(0xFF6A4B1F, 0xFF1F3B5A, 0xFF6B1E1E).forEachIndexed { k, c -> Box(Modifier.offset(x = (k * 7).dp, y = (k * 3).dp).size(30.dp, 52.dp).clip(RoundedCornerShape(6.dp)).background(Color(c + i * 0x050505L)).border(1.dp, MojaLossColors.GlassRim, RoundedCornerShape(6.dp))) }
        }
        Column(Modifier.padding(start = 10.dp)) {
            Text(name, color = MojaLossColors.Ink, style = MaterialTheme.typography.labelLarge, maxLines = 2, fontWeight = FontWeight.SemiBold)
            Text(count, color = MojaLossColors.SecondaryInk, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable fun ComingChip(d: Triple<String, String, String>) = GlassSurface(Modifier.width(150.dp), cornerRadius = 14.dp) {
    Column(Modifier.padding(10.dp)) {
        Text(d.first.uppercase(), color = MojaLossColors.Forest, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text(d.second, color = MojaLossColors.Ink, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(d.third, color = MojaLossColors.SecondaryInk, style = MaterialTheme.typography.labelSmall)
    }
}

/* ---------- Design 1: feed-style Home ---------- */
@Composable fun Home1(wide: Boolean) = Column(Modifier.fillMaxSize()) {
    Column(Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("MojaLoss", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = MojaLossColors.Ink, fontWeight = FontWeight.Bold)
            Icon(Icons.Outlined.CloudDone, "Online", tint = MojaLossColors.Forest)
        }
        if (wide) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.weight(1.1f)) { Hero(250.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Shelf("Continue watching") { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) { sampleContinue.forEach { Column { Art(it, 150.dp, 84.dp); Text(it.sub, color = MojaLossColors.SecondaryInk, style = MaterialTheme.typography.labelSmall) } } } }
                LogoRow()
            }
        } else {
            Hero(210.dp)
            Shelf("Continue watching") { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) { sampleContinue.forEach { Column { Art(it, 150.dp, 84.dp); Text(it.sub, color = MojaLossColors.SecondaryInk, style = MaterialTheme.typography.labelSmall) } } } }
            LogoRow()
        }
        Shelf("New today") { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) { sampleToday.forEach { Art(it, 104.dp, 150.dp) } } }
        Shelf("Recently upgraded to 4K") { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) { sample4k.forEach { Art(it, 104.dp, 150.dp) } } }
        Shelf("Collections") { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) { sampleCollections.forEachIndexed { i, (n, c) -> CollectionTile(n, c, i) } } }
        Shelf("Coming soon", "Calendar") { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) { sampleComing.forEach { ComingChip(it) } } }
    }
    SageNavigation(Destination.HOME, {})
}

/* ---------- Design 2: segmented Today | Discover | Calendar ---------- */
@Composable fun Segments(sel: Int) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MojaLossColors.ControlGlass).border(1.dp, MojaLossColors.GlassRim, RoundedCornerShape(14.dp)).padding(4.dp)) {
    listOf("Today", "Discover", "Calendar").forEachIndexed { i, s -> Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp)).background(if (i == sel) MojaLossColors.Sage else Color.Transparent), contentAlignment = Alignment.Center) {
        Text(s, color = if (i == sel) MojaLossColors.SelectedInk else MojaLossColors.Ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold) } }
}
@Composable fun FilterChips() = Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    listOf("All" to true, "Episodes" to false, "Movies" to false, "4K" to false, "English" to false, "Hindi" to false, "Korean" to false).forEach { (l, s) ->
        FilterChip(s, {}, { Text(l) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MojaLossColors.Sage, selectedLabelColor = MojaLossColors.SelectedInk, labelColor = MojaLossColors.Ink)) }
}
@Composable fun CompactRow(t: SampleTitle, follow: Boolean) = GlassSurface(Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Art(t, 58.dp, 84.dp, badges = false)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(t.name, color = MojaLossColors.Ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { t.episode?.let { EpisodeBadge(it, t.newEp) }; if (t.fourK) Badge4K() }
            if (follow) Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Wifi, null, Modifier.size(14.dp), tint = MojaLossColors.Forest)
                Text(" Auto-downloading · Wi-Fi", color = MojaLossColors.Forest, style = MaterialTheme.typography.labelSmall) }
        }
        Icon(Icons.Outlined.Download, "Download", tint = MojaLossColors.Ink)
    }
}
@Composable fun TodayPane(mod: Modifier) = Column(mod, verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Segments(0); FilterChips()
    Text("NEW EPISODES · 4 from shows you follow", color = MojaLossColors.SecondaryInk, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    sampleToday.take(4).forEachIndexed { i, t -> CompactRow(t, follow = i < 2) }
    Text("UPGRADED TO 4K", color = MojaLossColors.SecondaryInk, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { sample4k.forEach { Art(it, 84.dp, 122.dp) } }
}
@Composable fun SeriesDetailPane(mod: Modifier) = Column(mod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Hero(230.dp)
    GlassSurface(Modifier.fillMaxWidth(), cornerRadius = 16.dp, functionalBorder = true) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Wifi, null, tint = MojaLossColors.Forest)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Auto-download new episodes", color = MojaLossColors.Ink, style = MaterialTheme.typography.titleSmall)
                Text("Wi-Fi only · keeps next 2 · 1.4 GB", color = MojaLossColors.SecondaryInk, style = MaterialTheme.typography.labelSmall)
            }
            Switch(true, {}, colors = SwitchDefaults.colors(checkedTrackColor = MojaLossColors.Forest, checkedThumbColor = MojaLossColors.OnForest))
        }
    }
    Text("Season 4", color = MojaLossColors.Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    listOf("E2 · NEW · 4K" to "Downloaded · ready offline", "E1 · 4K" to "Downloaded · watched").forEach { (a, b) -> GlassSurface(Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.DownloadDone, null, tint = MojaLossColors.Forest)
            Column(Modifier.padding(start = 12.dp)) { Text(a, color = MojaLossColors.Ink, style = MaterialTheme.typography.labelLarge); Text(b, color = MojaLossColors.SecondaryInk, style = MaterialTheme.typography.labelSmall) } } } }
    Text("COMING SOON", color = MojaLossColors.SecondaryInk, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { sampleComing.take(4).forEach { ComingChip(it) } }
}
@Composable fun Home2(wide: Boolean) = Column(Modifier.fillMaxSize()) {
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Today", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = MojaLossColors.Ink, fontWeight = FontWeight.Bold)
        Text("Fri, Oct 23", color = MojaLossColors.SecondaryInk, style = MaterialTheme.typography.labelLarge)
    }
    if (wide) Row(Modifier.weight(1f).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        TodayPane(Modifier.weight(1f)); SeriesDetailPane(Modifier.weight(1f))
    } else TodayPane(Modifier.weight(1f).padding(16.dp))
    SageNavigation(Destination.HOME, {})
}
