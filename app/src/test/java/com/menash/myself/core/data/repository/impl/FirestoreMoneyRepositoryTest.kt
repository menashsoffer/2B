package com.menash.myself.core.data.repository.impl

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.EventListener
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.QuerySnapshot
import com.menash.myself.core.data.session.DefaultHouseholdSession
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.data.MoneyCollection
import com.menash.myself.feature.money.domain.Coverage
import com.menash.myself.feature.money.domain.InsuranceKind
import com.menash.myself.feature.money.domain.InsurancePolicy
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** A bankAccounts listen error must not block the rest of the household money. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FirestoreMoneyRepositoryTest {

    @Test
    fun bankAccountsListenError_yieldsEmptyAccountsAndMoneyStillLoads() = runBlocking {
        val listeners = mutableMapOf<String, EventListener<QuerySnapshot>>()
        val householdDoc: DocumentReference = mock()
        val households: CollectionReference = mock {
            on { document("h-1") } doReturn householdDoc
        }
        val db: FirebaseFirestore = mock {
            on { collection("households") } doReturn households
        }
        MoneyCollection.entries.forEach { collection ->
            val target: CollectionReference = mock()
            whenever(householdDoc.collection(collection.path)).thenReturn(target)
            whenever(target.addSnapshotListener(any<EventListener<QuerySnapshot>>())).thenAnswer { invocation ->
                listeners[collection.path] = invocation.getArgument(0)
                mock<ListenerRegistration>()
            }
        }

        val repo = FirestoreMoneyRepository({ db }, DefaultHouseholdSession("h-1"))
        val pending = async { repo.observeForScreen().first() }
        withTimeout(3_000) {
            while (listeners.size < MoneyCollection.entries.size) yield()
        }

        val card: DocumentSnapshot = mock {
            on { id } doReturn "card-visa"
            on { data } doReturn mapOf("name" to "ויזה כאל", "billingDay" to 10L, "v" to 1L)
        }
        val cards: QuerySnapshot = mock { on { documents } doReturn listOf(card) }
        val empty: QuerySnapshot = mock { on { documents } doReturn emptyList() }
        val denied = FirebaseFirestoreException("denied", FirebaseFirestoreException.Code.PERMISSION_DENIED)

        listeners.forEach { (path, listener) ->
            when (path) {
                MoneyCollection.BANK_ACCOUNTS.path -> listener.onEvent(null, denied)
                MoneyCollection.CARDS.path -> listener.onEvent(cards, null)
                else -> listener.onEvent(empty, null)
            }
        }

        val loaded = withTimeout(3_000) { pending.await() }
        assertTrue(loaded.householdReady)
        assertEquals(listOf("card-visa"), loaded.cards.map { it.id })
        assertEquals(emptyList<Any>(), loaded.bankAccounts)
    }

    @Test
    fun insurancePoliciesListenError_yieldsEmptyPoliciesAndMoneyStillLoads() = runBlocking {
        val listeners = mutableMapOf<String, EventListener<QuerySnapshot>>()
        val householdDoc: DocumentReference = mock()
        val households: CollectionReference = mock {
            on { document("h-1") } doReturn householdDoc
        }
        val db: FirebaseFirestore = mock {
            on { collection("households") } doReturn households
        }
        MoneyCollection.entries.forEach { collection ->
            val target: CollectionReference = mock()
            whenever(householdDoc.collection(collection.path)).thenReturn(target)
            whenever(target.addSnapshotListener(any<EventListener<QuerySnapshot>>())).thenAnswer { invocation ->
                listeners[collection.path] = invocation.getArgument(0)
                mock<ListenerRegistration>()
            }
        }

        val repo = FirestoreMoneyRepository({ db }, DefaultHouseholdSession("h-1"))
        val pending = async { repo.observeForScreen().first() }
        withTimeout(3_000) {
            while (listeners.size < MoneyCollection.entries.size) yield()
        }

        val card: DocumentSnapshot = mock {
            on { id } doReturn "card-visa"
            on { data } doReturn mapOf("name" to "ויזה כאל", "billingDay" to 10L, "v" to 1L)
        }
        val cards: QuerySnapshot = mock { on { documents } doReturn listOf(card) }
        val empty: QuerySnapshot = mock { on { documents } doReturn emptyList() }
        val denied = FirebaseFirestoreException("denied", FirebaseFirestoreException.Code.PERMISSION_DENIED)

        listeners.forEach { (path, listener) ->
            when (path) {
                MoneyCollection.INSURANCE_POLICIES.path -> listener.onEvent(null, denied)
                MoneyCollection.CARDS.path -> listener.onEvent(cards, null)
                else -> listener.onEvent(empty, null)
            }
        }

        val loaded = withTimeout(3_000) { pending.await() }
        assertTrue(loaded.householdReady)
        assertEquals(listOf("card-visa"), loaded.cards.map { it.id })
        assertEquals(emptyList<Any>(), loaded.insurancePolicies)
    }

    @Test
    fun insurancePolicySnapshot_loadsDecodedPolicy() = runBlocking {
        val listeners = mutableMapOf<String, EventListener<QuerySnapshot>>()
        val householdDoc: DocumentReference = mock()
        val households: CollectionReference = mock {
            on { document("h-1") } doReturn householdDoc
        }
        val db: FirebaseFirestore = mock {
            on { collection("households") } doReturn households
        }
        MoneyCollection.entries.forEach { collection ->
            val target: CollectionReference = mock()
            whenever(householdDoc.collection(collection.path)).thenReturn(target)
            whenever(target.addSnapshotListener(any<EventListener<QuerySnapshot>>())).thenAnswer { invocation ->
                listeners[collection.path] = invocation.getArgument(0)
                mock<ListenerRegistration>()
            }
        }

        val repo = FirestoreMoneyRepository({ db }, DefaultHouseholdSession("h-1"))
        val pending = async { repo.observeForScreen().first() }
        withTimeout(3_000) {
            while (listeners.size < MoneyCollection.entries.size) yield()
        }

        val policy: DocumentSnapshot = mock {
            on { id } doReturn "ins-health"
            on { data } doReturn mapOf(
                "kind" to "HEALTH",
                "insurer" to "הראל לדוגמה",
                "name" to "בריאות דנה",
                "note" to "פוליסה מומצאת",
                "insured" to listOf("דנה", "ילד 1"),
                "monthlyPremium" to 18_000L,
                "coverages" to listOf("SURGERY_ISRAEL", "SURGERY_ABROAD", "DRUGS_OUTSIDE_BASKET"),
                "renewsOn" to "2027-03-01",
                "lastUpdated" to "2026-10-20",
                "v" to 1L,
            )
        }
        val policies: QuerySnapshot = mock { on { documents } doReturn listOf(policy) }
        val empty: QuerySnapshot = mock { on { documents } doReturn emptyList() }

        listeners.forEach { (path, listener) ->
            when (path) {
                MoneyCollection.INSURANCE_POLICIES.path -> listener.onEvent(policies, null)
                else -> listener.onEvent(empty, null)
            }
        }

        val loaded = withTimeout(3_000) { pending.await() }
        assertTrue(loaded.householdReady)
        assertEquals(
            listOf(
                InsurancePolicy(
                    "ins-health", InsuranceKind.HEALTH, "הראל לדוגמה", "בריאות דנה",
                    listOf("דנה", "ילד 1"), Money(18_000),
                    setOf(Coverage.SURGERY_ISRAEL, Coverage.SURGERY_ABROAD, Coverage.DRUGS_OUTSIDE_BASKET),
                    LocalDate.of(2027, 3, 1), LocalDate.of(2026, 10, 20),
                    note = "פוליסה מומצאת",
                ),
            ),
            loaded.insurancePolicies,
        )
    }
}
