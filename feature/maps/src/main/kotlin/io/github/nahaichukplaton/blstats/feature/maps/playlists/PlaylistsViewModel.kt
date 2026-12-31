package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.model.FeaturedPlaylist
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** У экрана нет другого состояния, кроме самого списка. */
@HiltViewModel
class PlaylistsViewModel @Inject constructor(catalog: MapCatalogRepository) : ViewModel() {
    val playlists: Flow<PagingData<FeaturedPlaylist>> = catalog.observeFeaturedPlaylists().cachedIn(viewModelScope)
}
