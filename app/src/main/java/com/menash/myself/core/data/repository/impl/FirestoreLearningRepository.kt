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
import com.menash.myself.feature.learning.data.LearningData
import com.menash.myself.feature.learning.data.LearningDocuments
import com.menash.myself.feature.learning.data.LearningRepository
import com.menash.myself.feature.learning.domain.LearningSettings
import com.menash.myself.feature.learning.domain.Lesson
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

/** users/{uid}/private/{kind}/items/{id}. Only the signed-in person can read or write it (firestore.rules). */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreLearningRepository(private val db: () -> FirebaseFirestore) : LearningRepository {

    private val _errorFlow = MutableStateFlow<String?>(null)
    val errorFlow: StateFlow<String?> = _errorFlow.asStateFlow()

    fun clearError() {
        _errorFlow.value = null
    }

    private fun reportError(action: String, error: Throwable) {
        FirestoreErrors.report("FirestoreLearningRepository", action, error, _errorFlow) {}
    }

    private val uids: Flow<String?> = callbackFlow {
        val auth = Firebase.auth
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override fun observe(): Flow<LearningData> = uids.flatMapLatest { uid ->
        if (uid == null) flowOf(LearningData(signedIn = false))
        else combine(
            read(items(uid, LearningDocuments.LESSONS), LearningDocuments.LESSONS, LearningDocuments::lesson),
            read(items(uid, LearningDocuments.SETTINGS), LearningDocuments.SETTINGS) { _, data -> LearningDocuments.settings(data) },
        ) { lessons, settings ->
            LearningData(ready = true, lessons = lessons, settings = settings.firstOrNull() ?: LearningSettings())
        }
    }

    override suspend fun save(lesson: Lesson) = attempt("saveLesson") { uid ->
        items(uid, LearningDocuments.LESSONS).document(lesson.id).set(LearningDocuments.encode(lesson))
    }

    override suspend fun delete(id: String) = attempt("deleteLesson") { uid ->
        items(uid, LearningDocuments.LESSONS).document(id).delete()
    }

    override suspend fun saveSettings(settings: LearningSettings) = attempt("saveLearningSettings") { uid ->
        items(uid, LearningDocuments.SETTINGS).document(LearningDocuments.SETTINGS_ID).set(LearningDocuments.encode(settings))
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

    private fun requireUid(): String = checkNotNull(Firebase.auth.currentUser?.uid) { "User not authenticated" }

    private fun items(uid: String, kind: String): CollectionReference =
        db().collection("users").document(uid).collection("private").document(kind).collection("items")

    /** One unreadable document is reported and left out; it never hides the others. */
    private fun <T : Any> read(query: Query, kind: String, decode: (String, Map<String, Any?>) -> T): Flow<List<T>> = callbackFlow {
        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                reportError("observeLearning:$kind", error)
                return@addSnapshotListener
            }
            trySend(snapshot?.documents.orEmpty().mapNotNull { doc ->
                try {
                    decode(doc.id, doc.data.orEmpty())
                } catch (e: IllegalArgumentException) {
                    reportError("decodeLearning:$kind", e)
                    null
                }
            })
        }
        awaitClose { listener.remove() }
    }
}
