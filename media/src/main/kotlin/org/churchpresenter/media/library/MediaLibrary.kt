package org.churchpresenter.media.library

import kotlinx.serialization.Serializable

@Serializable
internal data class LibraryItem(
    val path: String,
    val name: String,
    val type: String,
    val category: String? = null,
    val favorite: Boolean = false,
    val seconds: Int? = null,
)

@Serializable
internal data class LibraryDocument(
    val categories: List<String> = emptyList(),
    val items: List<LibraryItem> = emptyList(),
    val tileWidth: Int = DEFAULT_TILE_WIDTH,
)

internal sealed interface LibraryFilter {
    data object All : LibraryFilter
    data object Favorites : LibraryFilter
    data object NoCategory : LibraryFilter
    data class Category(val name: String) : LibraryFilter
}

internal fun LibraryFilter.accepts(item: LibraryItem): Boolean = when (this) {
    LibraryFilter.All -> true
    LibraryFilter.Favorites -> item.favorite
    LibraryFilter.NoCategory -> item.category == null
    is LibraryFilter.Category -> item.category == name
}

internal fun LibraryDocument.matching(filter: LibraryFilter, type: String?, query: String): List<LibraryItem> {
    val wanted = query.trim()
    return items.filter { item ->
        filter.accepts(item) && (type == null || item.type == type) &&
            (wanted.isEmpty() || item.name.contains(wanted, true) || item.category.orEmpty().contains(wanted, true))
    }
}

internal fun LibraryDocument.count(filter: LibraryFilter): Int = items.count(filter::accepts)

internal fun LibraryDocument.item(path: String): LibraryItem? = items.firstOrNull { it.path == path }

internal fun LibraryDocument.withCategory(name: String): LibraryDocument {
    val wanted = name.trim()
    return if (wanted.isEmpty() || categories.any { it.equals(wanted, true) }) {
        this
    } else {
        copy(categories = categories + wanted)
    }
}

internal fun LibraryDocument.renamingCategory(old: String, name: String): LibraryDocument {
    val wanted = name.trim()
    val taken = categories.any { it != old && it.equals(wanted, true) }
    return if (wanted.isEmpty() || taken) {
        this
    } else {
        copy(
            categories = categories.map { if (it == old) wanted else it },
            items = items.map { if (it.category == old) it.copy(category = wanted) else it },
        )
    }
}

internal fun LibraryDocument.withoutCategory(name: String): LibraryDocument = copy(
    categories = categories - name,
    items = items.map { if (it.category == name) it.copy(category = null) else it },
)

internal fun LibraryDocument.changing(paths: Set<String>, change: (LibraryItem) -> LibraryItem): LibraryDocument =
    copy(items = items.map { if (it.path in paths) change(it) else it })

internal fun LibraryDocument.withNew(added: List<LibraryItem>): LibraryDocument {
    val known = items.mapTo(HashSet()) { it.path }
    return copy(items = added.filter { known.add(it.path) } + items)
}

internal const val DEFAULT_TILE_WIDTH = 168
