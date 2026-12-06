package com.mojaloss.core.downloads

/** A failed metadata write must never leave an accepted-looking, memory-only queue row. */
internal fun replaceDownloadRow(
    rows: MutableMap<String, StoredDownload>, id: String, replacement: StoredDownload?, persist: () -> Unit,
) {
    val previous = rows[id]
    if (replacement == null) rows.remove(id) else rows[id] = replacement
    try { persist() }
    catch (failure: Exception) {
        if (previous == null) rows.remove(id) else rows[id] = previous
        throw failure
    }
}
