package com.clicklocal.vvn.android.nav

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.clicklocal.vvn.presentation.CouponsViewModel
import com.clicklocal.vvn.presentation.ExploreViewModel
import com.clicklocal.vvn.presentation.MoreViewModel
import com.clicklocal.vvn.presentation.PlazaDetailViewModel
import com.clicklocal.vvn.presentation.TodayViewModel
import com.clicklocal.vvn.presentation.VenueDetailViewModel
import com.clicklocal.vvn.repository.VvnPreferences
import com.clicklocal.vvn.repository.VvnRepository

/**
 * AndroidX wrappers for shared view models. The AndroidX `viewModelScope` manages
 * cancellation and the logic stays in `:shared`.
 */
class AndroidExploreViewModel(
    repository: VvnRepository,
    preferences: VvnPreferences,
) : ViewModel() {

    val core = ExploreViewModel(
        repository = repository,
        preferences = preferences,
        scope = viewModelScope,
    )

    val state = core.state

    override fun onCleared() {
        core.onDisappear()
    }

    class Factory(
        private val repository: VvnRepository,
        private val preferences: VvnPreferences,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AndroidExploreViewModel(repository, preferences) as T
    }
}

class AndroidVenueDetailViewModel(
    repository: VvnRepository,
    adminWhatsApp: String?,
) : ViewModel() {

    val core = VenueDetailViewModel(
        repository = repository,
        adminWhatsApp = adminWhatsApp,
        scope = viewModelScope,
    )

    val state = core.state

    override fun onCleared() {
        core.onDisappear()
    }

    class Factory(
        private val repository: VvnRepository,
        private val adminWhatsApp: String?,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AndroidVenueDetailViewModel(repository, adminWhatsApp) as T
    }
}

class AndroidPlazaDetailViewModel(repository: VvnRepository) : ViewModel() {
    val core = PlazaDetailViewModel(repository, scope = viewModelScope)

    class Factory(private val repository: VvnRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AndroidPlazaDetailViewModel(repository) as T
    }
}

class AndroidCouponsViewModel(
    repository: VvnRepository,
    preferences: VvnPreferences,
) : ViewModel() {
    val core = CouponsViewModel(repository, preferences, scope = viewModelScope)

    class Factory(
        private val repository: VvnRepository,
        private val preferences: VvnPreferences,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AndroidCouponsViewModel(repository, preferences) as T
    }
}

class AndroidTodayViewModel(repository: VvnRepository) : ViewModel() {
    val core = TodayViewModel(repository, scope = viewModelScope)

    class Factory(private val repository: VvnRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AndroidTodayViewModel(repository) as T
    }
}

class AndroidMoreViewModel(repository: VvnRepository, preferences: VvnPreferences) : ViewModel() {
    val core = MoreViewModel(repository, preferences, viewModelScope)

    class Factory(
        private val repository: VvnRepository,
        private val preferences: VvnPreferences,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AndroidMoreViewModel(repository, preferences) as T
    }
}
