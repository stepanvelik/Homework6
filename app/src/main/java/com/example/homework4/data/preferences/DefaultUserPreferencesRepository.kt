package com.example.homework4.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.homework4.data.userPreferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Singleton
class DefaultUserPreferencesRepository @Inject constructor(
    @ApplicationContext context: Context
) : UserPreferencesRepository {

    private val dataStore = context.userPreferencesDataStore

    override val listFilterMode: Flow<ListFilterMode> =
        dataStore.data
            .map { prefs ->
                when (prefs[KEY_LIST_FILTER]) {
                    KEY_FAVOURITES_ONLY -> ListFilterMode.FAVOURITES_ONLY
                    else -> ListFilterMode.ALL
                }
            }
            .distinctUntilChanged()

    override suspend fun setListFilterMode(mode: ListFilterMode) {
        dataStore.edit { prefs ->
            prefs[KEY_LIST_FILTER] = when (mode) {
                ListFilterMode.ALL -> KEY_ALL
                ListFilterMode.FAVOURITES_ONLY -> KEY_FAVOURITES_ONLY
            }
        }
    }

    companion object {
        private val KEY_LIST_FILTER = stringPreferencesKey("list_filter")
        private const val KEY_ALL = "ALL"
        private const val KEY_FAVOURITES_ONLY = "FAVOURITES_ONLY"
    }
}
