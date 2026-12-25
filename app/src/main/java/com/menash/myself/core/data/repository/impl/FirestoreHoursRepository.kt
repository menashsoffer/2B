package com.menash.myself.core.data.repository.impl

import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.menash.myself.core.crash.CrashlyticsNonFatal
import com.menash.myself.core.data.legacy.firestore.FirestoreErrors
import com.menash.myself.feature.hours.data.HoursData
import com.menash.myself.feature.hours.data.HoursDocuments
import com.menash.myself.feature.hours.data.HoursRepository
import com.menash.myself.feature.hours.data.HoursUpdate
import com.menash.myself.feature.hours.data.UndoPlan
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.WorkDay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

/** users/{uid}/private/{kind}/items/{id}. Only the signed-in person can read or write it (firestore.rules). */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreHoursRepository(private val db: () -> FirebaseFirestore) : HoursRepository {

    private val _errorFlow = MutableStateFlow<String?>(null)
    val errorFlow: StateFlow<String?> = _errorFlow.asStateFlow()

    fun clearError() {
        _errorFlow.value = null
    }

    private fun reportError(action: String, error: Throwable) {
        FirestoreErrors.report("FirestoreHoursRepository", action, error, _errorFlow) {}
    }

    private val uids: Flow<String?> = callbackFlow {
        val auth = Firebase.auth
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override fun observe(): Flow<HoursData> = uids.flatMapLatest { uid ->
        if (uid == null) flowOf(HoursData(signedIn = false))
        else combine(
            read(items(uid, HoursDocuments.DAYS), HoursDocuments.DAYS, HoursDocuments::day),
            read(items(uid, HoursDocuments.SETTINGS), HoursDocuments.SETTINGS) { _, data -> HoursDocuments.settings(data) },
            read(
                items(uid, HoursDocuments.UPDATES).orderBy("at", Query.Direction.DESCENDING).limit(50),
                HoursDocuments.UPDATES, HoursDocuments::update,
            ),
        ) { days, settings, updates ->
            HoursData(
                ready = true,
                days = days.associateBy { it.date },
                settings = settings.firstOrNull() ?: HoursSettings(),
                updates = updates,
            )
        }
    }

    override suspend fun write(update: HoursUpdate) = commit("writeHours", update, update.after)

    override suspend fun undo(plan: UndoPlan.Restore) = commit("undoHours", plan.original, plan.restore)

    /** The day and its log line go in one batch, so neither exists without the other. */
    private suspend fun commit(action: String, log: HoursUpdate, day: WorkDay?) {
        attempt(action) { uid ->
            val batch = db().batch()
            val target = items(uid, HoursDocuments.DAYS).document(dayId(log.date))
            if (day == null) batch.delete(target) else batch.set(target, HoursDocuments.encode(day))
            batch.set(items(uid, HoursDocuments.UPDATES).document(log.id), HoursDocuments.encode(log))
            batch.commit()
        }
    }

    override suspend fun saveSettings(settings: HoursSettings) = attempt("saveHoursSettings") { uid ->
        items(uid, HoursDocuments.SETTINGS).document(HoursDocuments.SETTINGS_ID).set(HoursDocuments.encode(settings))
    }

    private suspend fun attempt(action: String, write: (uid: String) -> Task<Void>) {
        try {
            awaitFirestoreWrite(write(requireUid())) { reportError(action, it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CrashlyticsNonFatal.record(e)
            throw e
        }
    }

    private fun dayId(date: LocalDate): String = date.toString()

    private fun requireUid(): String = checkNotNull(Firebase.auth.currentUser?.uid) { "User not authenticated" }

    private fun items(uid: String, kind: String): CollectionReference =
        db().collection("users").document(uid).collection("private").document(kind).collection("items")

    /** One unreadable document is reported and left out; it never hides the others. */
    private fun <T : Any> read(query: Query, kind: String, decode: (String, Map<String, Any?>) -> T): Flow<List<T>> = callbackFlow {
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                reportError("observeHours:$kind", error)
                return@addSnapshotListener
            }
            trySend(snapshot?.documents.orEmpty().mapNotNull { doc ->
                try {
                    decode(doc.id, doc.data.orEmpty())
                } catch (e: IllegalArgumentException) {
                    reportError("decodeHours:$kind", e)
                    null
                }
            })
        }
        awaitClose { listener.remove() }
    }
}
