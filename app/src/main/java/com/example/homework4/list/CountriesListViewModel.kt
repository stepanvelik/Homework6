package com.example.homework4.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.homework4.data.model.Country
import com.example.homework4.data.preferences.ListFilterMode
import com.example.homework4.data.preferences.UserPreferencesRepository
import com.example.homework4.data.repository.CountriesRepository
import com.example.homework4.detail.CountryDetailUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class CountriesListViewModel @Inject constructor(
    private val repository: CountriesRepository,
    private val userPreferences: UserPreferencesRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")

    private val refreshSignals = MutableSharedFlow<Unit>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    private val networkState = merge(
        searchQuery
            .debounce { query ->
                if (query.isBlank()) 0L else 400L
            }
            .distinctUntilChanged(),
        refreshSignals.map { }
    ).flatMapLatest {
        val query = searchQuery.value
        flow {
            emit(CountriesUiState.Loading)
            try {
                val list = if (query.isBlank()) {
                    repository.loadAll()
                } else {
                    repository.search(query)
                }
                emit(
                    if (list.isEmpty()) {
                        CountriesUiState.Empty
                    } else {
                        CountriesUiState.Success(list)
                    }
                )
            } catch (e: Exception) {
                val prefix =
                    if (query.isBlank()) "Ошибка загрузки" else "Ошибка поиска"
                emit(
                    CountriesUiState.Error(
                        "$prefix: ${e.message ?: "неизвестная ошибка"}"
                    )
                )
            }
        }
    }.catch { e ->
        emit(
            CountriesUiState.Error(
                "Ошибка: ${e.message ?: "неизвестная ошибка"}"
            )
        )
    }

    val listUiState: StateFlow<CountriesUiState> = combine(
        networkState,
        userPreferences.listFilterMode,
        repository.observeFavouriteCountries()
    ) { network, filterMode, favourites ->
        applyListFilter(network, filterMode, favourites)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CountriesUiState.Loading
    )

    val favourites: StateFlow<List<Country>> =
        repository.observeFavouriteCountries().stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    val userFilterMode: StateFlow<ListFilterMode> =
        userPreferences.listFilterMode.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ListFilterMode.ALL
        )

    private val _detailState =
        MutableStateFlow<CountryDetailUiState>(CountryDetailUiState.Loading)
    val detailState: StateFlow<CountryDetailUiState> = _detailState.asStateFlow()

    /**
     * Второе осмысленное объединение потоков (не только список): признак «в избранном»
     * на экране детали синхронизируется с [repository.observeFavouriteCountries] без ручного reload.
     */
    val isDetailCountryFavourite: StateFlow<Boolean> = combine(
        detailState,
        repository.observeFavouriteCountries()
    ) { detail, favouriteCountries ->
        val codes = favouriteCountries.map { it.code }.toSet()
        when (detail) {
            is CountryDetailUiState.Success -> detail.country.code in codes
            else -> false
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )

    private var detailJob: Job? = null

    fun onSearchQueryChange(query: String) {
        searchQuery.update { query }
    }

    fun refresh() {
        viewModelScope.launch {
            refreshSignals.emit(Unit)
        }
    }

    fun setListFilterMode(mode: ListFilterMode) {
        viewModelScope.launch {
            userPreferences.setListFilterMode(mode)
        }
    }

    fun toggleFavourite(country: Country) {
        viewModelScope.launch {
            val isFavourite = favourites.value.any { it.code == country.code }
            if (isFavourite) {
                repository.removeFavourite(country)
            } else {
                repository.addFavourite(country)
            }
        }
    }

    fun loadCountryByCode(code: String) {
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            _detailState.value = CountryDetailUiState.Loading
            try {
                val country = repository.getCountryByCode(code)
                _detailState.value =
                    if (country == null) {
                        CountryDetailUiState.Empty
                    } else {
                        CountryDetailUiState.Success(country)
                    }
            } catch (e: Exception) {
                _detailState.value =
                    CountryDetailUiState.Error(
                        "Не удалось загрузить страну: ${e.message ?: "неизвестная ошибка"}"
                    )
            }
        }
    }

    private fun applyListFilter(
        network: CountriesUiState,
        mode: ListFilterMode,
        favouriteCountries: List<Country>
    ): CountriesUiState {
        val codes = favouriteCountries.map { it.code }.toSet()
        if (network !is CountriesUiState.Success) return network
        val filtered = when (mode) {
            ListFilterMode.ALL -> network.list
            ListFilterMode.FAVOURITES_ONLY ->
                network.list.filter { it.code in codes }
        }
        return if (filtered.isEmpty()) {
            CountriesUiState.Empty
        } else {
            CountriesUiState.Success(filtered)
        }
    }
}
