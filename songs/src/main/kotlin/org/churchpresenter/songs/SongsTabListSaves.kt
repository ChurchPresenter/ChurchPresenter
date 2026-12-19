package org.churchpresenter.songs

internal fun SongsTabController.toggleFavorite(songId: String) {
    viewModel.toggleFavorite(songId)
    onSettingsChange { s -> s.copy(songFavorites = viewModel.favorites.value.toList()) }
}

internal fun SongsTabController.clearFavorites() {
    viewModel.clearFavorites()
    onSettingsChange { s -> s.copy(songFavorites = emptyList()) }
}

internal fun SongsTabController.saveHiddenColumns() {
    onSettingsChange { s -> s.copy(songColOrder = columns.order, songHiddenCols = columns.hidden) }
}

internal fun SongsTabController.saveFavPanelHeight() {
    onSettingsChange { s ->
        s.copy(songFavoritesPanelHeightDp = with(density) { favPanelHeightPx.toDp().value.toInt() })
    }
}
