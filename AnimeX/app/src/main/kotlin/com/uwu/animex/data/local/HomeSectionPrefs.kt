package com.uwu.animex.data.local

import android.content.Context
import com.uwu.animex.R
import com.uwu.animex.core.storage.PrefKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

enum class HomeSection(
    val key: String,
    private val titleProvider: () -> String,
) {
    Greeting("greeting", { AppStrings.get(R.string.str_greeting) }),
    Cuplix("cuplix", { "Cuplix" }),
    ContinueWatching("history", { AppStrings.get(R.string.str_continue_watching) }),
    NewEpisodes("update", { AppStrings.get(R.string.str_new_episodes) }),
    Hot("hot", { AppStrings.get(R.string.str_trending) }),
    NewTitles("new", { AppStrings.get(R.string.str_new_titles) }),
    Today("today", { AppStrings.get(R.string.str_today_s_schedule) }),
    Waiting("waiting", { AppStrings.get(R.string.str_most_anticipated) }),
    Popular("popular", { AppStrings.get(R.string.str_popular) }),
    News("news", { AppStrings.get(R.string.str_anime_news) }),
    Manra("manra", { AppStrings.get(R.string.str_manra) }),

    ;

    val title: String
        get() = titleProvider()
}

data class HomeSectionLayout(
    val order: List<HomeSection> = HomeSection.entries,
    val hidden: Set<HomeSection> = emptySet(),
) {
    val isOrderDefault: Boolean get() = order == HomeSection.entries

    fun isVisible(section: HomeSection): Boolean = section !in hidden
}

object HomeSectionPrefs {
    private lateinit var appContext: Context

    private val _layout = MutableStateFlow(HomeSectionLayout())
    val layout: StateFlow<HomeSectionLayout> = _layout.asStateFlow()

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PrefKeys.HomeSection.FILE, Context.MODE_PRIVATE)
        val order = parse(prefs.getString(PrefKeys.HomeSection.ORDER, null))
        val hidden = parse(prefs.getString(PrefKeys.HomeSection.HIDDEN, null)).toSet()
        _layout.value = build(order, hidden)
    }

    fun isVisible(section: HomeSection): Boolean = _layout.value.isVisible(section)

    fun setHidden(hidden: Set<HomeSection>) {
        _layout.update { it.copy(hidden = hidden) }
        persist()
    }

    fun move(
        section: HomeSection,
        delta: Int,
        among: List<HomeSection> = HomeSection.entries,
    ) {
        _layout.update { current ->
            val other = among.indexOf(section).takeIf { it >= 0 }?.let { among.getOrNull(it + delta) }
            if (other == null) {
                current
            } else {
                val list = current.order.toMutableList()
                val first = list.indexOf(section)
                val second = list.indexOf(other)
                list[first] = other
                list[second] = section
                current.copy(order = list)
            }
        }
        persist()
    }

    fun resetOrder() {
        _layout.update { it.copy(order = HomeSection.entries) }
        persist()
    }

    fun exportJson(): JSONObject =
        JSONObject()
            .put("order", JSONArray(_layout.value.order.map { it.key }))
            .put("hidden", JSONArray(_layout.value.hidden.map { it.key }))

    fun restoreJson(o: JSONObject) {
        val order = o.optJSONArray("order")?.let { arr ->
            parse((0 until arr.length()).joinToString(",") { arr.optString(it) })
        }
        val hidden = o
            .optJSONArray("hidden")
            ?.let { arr ->
                parse((0 until arr.length()).joinToString(",") { arr.optString(it) }).toSet()
            }.orEmpty()
        _layout.value = build(order.orEmpty(), hidden)
        persist()
    }

    private fun parse(raw: String?): List<HomeSection> =
        raw
            .orEmpty()
            .split(',')
            .mapNotNull { key -> HomeSection.entries.firstOrNull { it.key == key } }
            .distinct()

    private fun build(
        order: List<HomeSection>,
        hidden: Set<HomeSection>,
    ): HomeSectionLayout {
        val reorderable = order.filterNot { it == HomeSection.Greeting }
        val missing = HomeSection.entries.filterNot { it == HomeSection.Greeting || it in reorderable }
        return HomeSectionLayout(
            order = listOf(HomeSection.Greeting) + reorderable + missing,
            hidden = hidden,
        )
    }

    private fun persist() {
        if (!::appContext.isInitialized) return
        val value = _layout.value
        appContext
            .getSharedPreferences(PrefKeys.HomeSection.FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(PrefKeys.HomeSection.ORDER, value.order.joinToString(",") { it.key })
            .putString(PrefKeys.HomeSection.HIDDEN, value.hidden.joinToString(",") { it.key })
            .apply()
    }
}
