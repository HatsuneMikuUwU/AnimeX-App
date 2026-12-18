package com.uwu.animex.ui.viewmodel

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.model.ExploreData
import com.uwu.animex.data.model.ExploreItem
import com.uwu.animex.data.user.UserApi

class GenresViewModel : LoadViewModel<List<ExploreItem>>(loader = { force -> Api.exploreGenres(force) })

class YearsViewModel : LoadViewModel<List<ExploreItem>>(loader = { force -> Api.exploreYears(force) })

class StudiosViewModel : LoadViewModel<List<ExploreItem>>(loader = { force -> Api.exploreStudios(force) })

class TypesViewModel :
    LoadViewModel<List<ExploreItem>>(
        loader = { force -> Api.explore(force = force, preview = false).typeOrDefault },
    )

class CharactersViewModel :
    LoadViewModel<List<ExploreItem>>(
        loader = {
            UserApi.exploreCharacters(page = 0).map { ch ->
                ExploreItem(
                    id = ch.id,
                    name = ch.displayName,
                    image = ch.image,
                    type = ch.description.takeIf { it.isNotBlank() },
                )
            }
        },
    )

class ExploreViewModel :
    LoadViewModel<ExploreData>(
        loader = { force ->
            val data = Api.explore(force = force, preview = true)
            if (data.character.isNotEmpty()) {
                data
            } else {
                val chars =
                    runSuspendCatching { UserApi.exploreCharacters(page = 0) }
                        .getOrNull()
                        .orEmpty()
                        .take(3)
                        .map { ch ->
                            ExploreItem(
                                id = ch.id,
                                name = ch.displayName,
                                image = ch.image,
                            )
                        }
                data.copy(character = chars)
            }
        },
        needsRevalidate = { !Api.fetchedThisSession("explore/data") },
    )

object ExploreViewModels {
    fun genresFactory(): ViewModelProvider.Factory =
        viewModelFactory {
            initializer { GenresViewModel() }
        }

    fun yearsFactory(): ViewModelProvider.Factory =
        viewModelFactory {
            initializer { YearsViewModel() }
        }

    fun studiosFactory(): ViewModelProvider.Factory =
        viewModelFactory {
            initializer { StudiosViewModel() }
        }

    fun typesFactory(): ViewModelProvider.Factory =
        viewModelFactory {
            initializer { TypesViewModel() }
        }

    fun charactersFactory(): ViewModelProvider.Factory =
        viewModelFactory {
            initializer { CharactersViewModel() }
        }

    fun exploreFactory(): ViewModelProvider.Factory =
        viewModelFactory {
            initializer { ExploreViewModel() }
        }
}
