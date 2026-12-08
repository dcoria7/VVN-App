package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.model.Fraccionamiento
import com.clicklocal.vvn.repository.Outcome
import com.clicklocal.vvn.repository.VvnError
import com.clicklocal.vvn.repository.VvnPreferences
import com.clicklocal.vvn.repository.VvnRepository
import com.clicklocal.vvn.rules.VenuePath
import com.clicklocal.vvn.rules.WhatsAppPhone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MoreState(
    val isLoading: Boolean = true,
    val error: VvnError? = null,
    val fraccionamientos: List<Fraccionamiento> = emptyList(),
    val selectedSlug: String? = null,
    val contactEmail: String? = null,
    val whatsappUrl: String? = null,
) {
    val questionsUrl: String get() = VenuePath.DEFAULT_ORIGIN + "/preguntas-frecuentes"
    val contactUrl: String get() = VenuePath.DEFAULT_ORIGIN + "/contacto"
    val privacyUrl: String get() = VenuePath.DEFAULT_ORIGIN + "/privacidad"
    val websiteUrl: String get() = VenuePath.DEFAULT_ORIGIN
    val plansUrl: String get() = VenuePath.DEFAULT_ORIGIN + "/planes"
    val termsUrl: String get() = VenuePath.DEFAULT_ORIGIN + "/terminos"
}

class MoreViewModel(
    private val repository: VvnRepository,
    private val preferences: VvnPreferences,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    private val mutableState = MutableStateFlow(MoreState())
    val state = mutableState.asStateFlow()
    private var hasLoaded = false
    private var loadJob: Job? = null
    private var contactJob: Job? = null

    fun onAppear() {
        mutableState.update { it.copy(selectedSlug = selectedSlug(it.fraccionamientos)) }
        if (!hasLoaded && loadJob?.isActive != true) reload()
        if (contactJob?.isActive != true) {
            contactJob = scope.launch {
                val contact = repository.config().valueOrNull()?.contact ?: return@launch
                mutableState.update {
                    it.copy(
                        contactEmail = contact.email.trim().takeIf(String::isNotEmpty),
                        whatsappUrl = WhatsAppPhone.chatUrl(contact.whatsapp),
                    )
                }
            }
        }
    }

    fun reload() {
        if (loadJob?.isActive == true) return
        mutableState.update { it.copy(isLoading = true, error = null) }
        loadJob = scope.launch {
            when (val outcome = repository.fraccionamientos()) {
                is Outcome.Success -> {
                    hasLoaded = true
                    mutableState.update {
                        it.copy(
                            isLoading = false,
                            fraccionamientos = outcome.value,
                            selectedSlug = selectedSlug(outcome.value),
                        )
                    }
                }
                is Outcome.Failure -> mutableState.update { it.copy(isLoading = false, error = outcome.error) }
            }
        }
    }

    fun selectFraccionamiento(slug: String) {
        if (state.value.fraccionamientos.none { it.slug == slug }) return
        preferences.fraccionamientoSlug = slug
        mutableState.update { it.copy(selectedSlug = slug) }
    }

    private fun selectedSlug(available: List<Fraccionamiento>): String? =
        available.firstOrNull { it.slug == preferences.fraccionamientoSlug }?.slug
            ?: available.firstOrNull()?.slug
}
