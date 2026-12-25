package com.menash.myself.feature.update

import com.menash.myself.feature.money.ImportInbox
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Update files from Claude waiting for a yes, one at a time. */
class UpdateInbox {
    private val _pending = MutableStateFlow<List<ReadUpdate>>(emptyList())
    val pending: StateFlow<List<ReadUpdate>> = _pending.asStateFlow()

    fun offer(update: ReadUpdate) = _pending.update { it + update }

    /** Drops the file that was shown, saved or not. */
    fun done() = _pending.update { it.drop(1) }
}

/** Shared files that Claude prepared wait for a yes; all the others go to the bank import, as before. */
fun sortSharedFiles(uris: List<String>, read: (String) -> ByteArray, updates: UpdateInbox, imports: ImportInbox) {
    val others = uris.filter { uri ->
        val update = readUpdate(read(uri))
        if (update != null) updates.offer(update)
        update == null
    }
    imports.offer(others)
}
