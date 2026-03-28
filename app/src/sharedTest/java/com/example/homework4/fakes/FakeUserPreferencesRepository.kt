package com.example.homework4.fakes

import com.example.homework4.data.preferences.ListFilterMode
import com.example.homework4.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeUserPreferencesRepository(
    initialMode: ListFilterMode = ListFilterMode.ALL
) : UserPreferencesRepository {

    private val _listFilterMode = MutableStateFlow(initialMode)

    override val listFilterMode: Flow<ListFilterMode> = _listFilterMode.asStateFlow()

    override suspend fun setListFilterMode(mode: ListFilterMode) {
        _listFilterMode.value = mode
    }

    fun setModeSync(mode: ListFilterMode) {
        _listFilterMode.value = mode
    }
}
