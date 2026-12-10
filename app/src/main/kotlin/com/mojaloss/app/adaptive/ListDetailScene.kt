package com.mojaloss.app.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.mojaloss.core.ui.MojaLossColors

/**
 * Which two back-stack entries (list, detail) share the screen. Pure so it is unit-tested:
 * only when the window supports a supporting pane, the top entry is a detail and the
 * entry directly below it is the catalog list.
 */
fun <K> listDetailPair(keys: List<K>, supportsSupportingPane: Boolean, isList: (K) -> Boolean, isDetail: (K) -> Boolean): Pair<Int, Int>? {
    if (!supportsSupportingPane || keys.size < 2) return null
    val detail = keys.lastIndex
    val list = detail - 1
    return if (isDetail(keys[detail]) && isList(keys[list])) list to detail else null
}

/** Entries opt in with metadata: [LIST_PANE] for the catalog shell, [DETAIL_PANE] for title details. */
class ListDetailSceneStrategy<T : Any>(private val supportsSupportingPane: Boolean) : SceneStrategy<T> {
    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        val pair = listDetailPair(entries, supportsSupportingPane,
            { it.metadata[LIST_PANE] == true }, { it.metadata[DETAIL_PANE] == true }) ?: return null
        val list = entries[pair.first]; val detail = entries[pair.second]
        return ListDetailScene(listOf("list-detail", list.contentKey), list, detail, entries.dropLast(1))
    }

    companion object {
        const val LIST_PANE = "MojaLoss.listPane"
        const val DETAIL_PANE = "MojaLoss.detailPane"
    }
}

private class ListDetailScene<T : Any>(
    override val key: Any,
    private val list: NavEntry<T>,
    private val detail: NavEntry<T>,
    override val previousEntries: List<NavEntry<T>>,
) : Scene<T> {
    override val entries: List<NavEntry<T>> = listOf(list, detail)
    override val content: @Composable () -> Unit = {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(0.42f).fillMaxHeight()) { list.Content() }
            // Forest & Porcelain glass seam; no motion, so reduced-motion needs no special case.
            Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 12.dp)) {
                Surface(Modifier.fillMaxSize(), color = MojaLossColors.Sage.copy(alpha = 0.5f)) {}
            }
            Surface(
                Modifier.weight(0.58f).fillMaxHeight().padding(8.dp).clip(RoundedCornerShape(20.dp)),
                color = MojaLossColors.Porcelain.copy(alpha = 0.92f),
            ) { detail.Content() }
        }
    }
}
