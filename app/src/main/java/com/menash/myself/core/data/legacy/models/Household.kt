package com.menash.myself.core.data.legacy.models

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.Timestamp

/** The households/{hid} document as Firestore stores it. */
data class Household(
    @DocumentId val id: String = "",
    val name: String = "הבית שלנו",
    val ownerUid: String = "",
    val ownerEmail: String = "",
    val partnerEmail: String = "",
    val partnerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)
