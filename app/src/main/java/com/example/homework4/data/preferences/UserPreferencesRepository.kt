package com.example.homework4.data.preferences

import kotlinx.coroutines.flow.Flow

interface UserPreferencesRepository {

    val listFilterMode: Flow<ListFilterMode>
    suspend fun setListFilterMode(mode: ListFilterMode)
}
