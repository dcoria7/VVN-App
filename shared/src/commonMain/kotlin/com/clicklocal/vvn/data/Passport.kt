package com.clicklocal.vvn.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PassportChallenge(
    val id: String,
    @SerialName("venue_id") val venueId: String? = null,
    val title: String,
    val condition: String,
    val reward: String,
    val target: Int,
    @SerialName("ends_on") val endsOn: String,
    @SerialName("reward_venue") val rewardVenue: String,
    val progress: Int,
    val redeemed: Boolean,
    val venues: List<PassportVenue>,
) {
    val progressLabel: String
        get() = "$progress de $target " + if (venueId == null) "negocios" else "compras"
}

@Serializable
data class PassportVenue(val id: String, val name: String, val stamped: Boolean)

@Serializable
data class PassportEntry(val id: String, val title: String, val condition: String, val progress: Int? = null)

@Serializable
data class PassportHistory(val kind: String, val date: String, val entries: List<PassportEntry>)

@Serializable
data class PassportResponse(
    val challenges: List<PassportChallenge> = emptyList(),
    val status: String? = null,
    val entries: List<PassportEntry> = emptyList(),
    val history: List<PassportHistory> = emptyList(),
    @SerialName("can_configure") val canConfigure: Boolean = false,
    val payload: String? = null,
    val image: String? = null,
    @SerialName("expires_in") val expiresIn: Int = 0,
)
