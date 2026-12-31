package com.uwu.animex.ui.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey
import java.util.UUID

private fun newUid(): String = UUID.randomUUID().toString()

/** [uid] keeps two visits to the same page apart (state and ViewModels are stored per uid). */
@Serializable
sealed interface Route : NavKey {
    val uid: String

    @Serializable data class Main(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Onboarding(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Notifications(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class GlobalChat(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Nobar(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class NotificationSetup(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Update(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Mal(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class AniList(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Animein(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class AnimeinFavorites(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class AnimeinHistory(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class AnimeinCuplix(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class AnimeinUser(
        val userId: String,
        val username: String = "",
        val avatar: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class AnimeinUserFavorites(
        val userId: String,
        val username: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Waifu(
        val userId: String = "",
        val username: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ProfileGallery(
        val userId: String = "",
        val username: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ProfileMedals(
        val userId: String = "",
        val username: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ProfileOtherPokemon(
        val userId: String,
        val username: String = "",
        override val uid: String = newUid(),
    ) : Route


    @Serializable data class ProfileLove(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ProfileBag(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ProfileShop(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ProfileBattle(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ProfileBattleArena(
        val roomId: String,
        val mode: String = "RANK",
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ProfileBattleCollection(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ProfileBattleBanned(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ProfileBattleRank(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ProfileBattleHistory(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ExploreChar(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ExploreCharTalk(
        val npcId: String,
        val npcName: String = "",
        val npcImage: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ManraList(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class AnimeNews(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ManraDetail(
        val manraId: String,
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ManraPlay(
        val manraId: String,
        val chapterId: String,
        val manraTitle: String = "",
        val chapterTitle: String = "",
        val chapterIds: List<String> = emptyList(),
        val chapterIndex: Int = 0,
        val startFromBeginning: Boolean = false,
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ManraCast(
        val castId: String,
        val npcId: String = "",
        val castName: String = "",
        val castImage: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class About(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class CrashLogs(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class AdminNotify(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Downloads(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Category(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Studio(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Year(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Type(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Login(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class GoogleLogin(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Clips(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ClipsSaved(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class ClipsHistory(
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Cuplix(
        val clipId: String,
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Listing(
        val key: String,
        override val uid: String = newUid(),
    ) : Route

    @Serializable data class Detail(
        val id: String,
        override val uid: String = newUid(),
    ) : Route

    @Serializable
    data class PosterGallery(
        val id: String,
        val title: String = "",
        val currentImage: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable
    data class CoverGallery(
        val id: String,
        val title: String = "",
        val currentImage: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable
    data class MovieCuplix(
        val id: String,
        val title: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable
    data class MovieContributors(
        val id: String,
        val title: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable
    data class MovieEditInfo(
        val id: String,
        val title: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable
    data class Filter(
        val kind: String,
        val id: String,
        val title: String,
        override val uid: String = newUid(),
    ) : Route

    @Serializable
    data class Discussion(
        val id: String,
        val title: String = "",
        val commentId: String = "",
        override val uid: String = newUid(),
    ) : Route

    @Serializable
    data class EpisodeComment(
        val id: String,
        val title: String = "",
        val commentId: String = "",
        val parentId: String = "",
        override val uid: String = newUid(),
    ) : Route
}
