package com.uwu.animex.ui.navigation

import android.content.Context
import android.content.Intent
import com.uwu.animex.core.notification.AppNotifier
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.discord.DiscordRpcManager
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.update.AppUpdate
import com.uwu.animex.ui.viewmodel.DiscussionScope

/** Parses incoming deep links, OAuth redirects, and notification intents into [NotificationRouter]. */
object IntentRouter {
    fun handle(
        context: Context,
        intent: Intent?,
    ) {
        if (intent == null) return
        handleOAuthRedirect(context, intent)
        handleNotificationIntent(intent)
        handleAnimeLink(intent)
    }

    private fun handleOAuthRedirect(
        context: Context,
        intent: Intent,
    ) {
        val uri = intent.data ?: return
        val isMal = Mal.isRedirect(uri)
        val isAniList = AniList.isRedirect(uri)
        val isDiscord = DiscordRpcManager.isRedirect(uri)
        if (!isMal && !isAniList && !isDiscord) return
        intent.data = null
        if (isMal) Mal.handleRedirect(uri)
        if (isAniList) AniList.handleRedirect(uri)
        if (isDiscord) DiscordRpcManager.handleRedirect(context, uri)
    }

    private fun handleNotificationIntent(intent: Intent) {
        if (intent.getBooleanExtra(AppUpdate.EXTRA_OPEN_UPDATE, false)) {
            intent.removeExtra(AppUpdate.EXTRA_OPEN_UPDATE)
            NotificationRouter.pendingOpenUpdate.value = true
            return
        }
        if (intent.getBooleanExtra(AppNotifier.EXTRA_OPEN_NOTIFICATIONS, false)) {
            intent.removeExtra(AppNotifier.EXTRA_OPEN_NOTIFICATIONS)
            NotificationRouter.pendingOpenCenter.value = true
            return
        }
        if (intent.getBooleanExtra(AppNotifier.EXTRA_OPEN_GLOBAL_CHAT, false)) {
            intent.removeExtra(AppNotifier.EXTRA_OPEN_GLOBAL_CHAT)
            NotificationRouter.pendingOpenGlobalChat.value = true
            return
        }
        val discussionTargetId = intent.getStringExtra(AppNotifier.EXTRA_OPEN_DISCUSSION_TARGET_ID)
        if (!discussionTargetId.isNullOrBlank()) {
            val scopeName = intent.getStringExtra(AppNotifier.EXTRA_OPEN_DISCUSSION_SCOPE)
            val title = intent.getStringExtra(AppNotifier.EXTRA_OPEN_DISCUSSION_TITLE)?.takeIf(String::isNotBlank)
            val commentId = intent.getStringExtra(AppNotifier.EXTRA_OPEN_DISCUSSION_COMMENT_ID).orEmpty()
            val parentId =
                intent
                    .getStringExtra(AppNotifier.EXTRA_OPEN_DISCUSSION_PARENT_ID)
                    ?.takeIf(String::isNotBlank)
            intent.removeExtra(AppNotifier.EXTRA_OPEN_DISCUSSION_SCOPE)
            intent.removeExtra(AppNotifier.EXTRA_OPEN_DISCUSSION_TARGET_ID)
            intent.removeExtra(AppNotifier.EXTRA_OPEN_DISCUSSION_TITLE)
            intent.removeExtra(AppNotifier.EXTRA_OPEN_DISCUSSION_COMMENT_ID)
            intent.removeExtra(AppNotifier.EXTRA_OPEN_DISCUSSION_PARENT_ID)
            val scope =
                runCatching { DiscussionScope.valueOf(scopeName.orEmpty()) }
                    .getOrDefault(DiscussionScope.Movie)
            NotificationRouter.pendingDiscussion.value =
                DiscussionLink(
                    scope = scope,
                    targetId = discussionTargetId,
                    title = title,
                    targetCommentId = commentId,
                    parentCommentId = parentId,
                )
            return
        }
        val id = intent.getStringExtra(AppNotifier.EXTRA_OPEN_DETAIL) ?: return
        intent.removeExtra(AppNotifier.EXTRA_OPEN_DETAIL)
        NotificationRouter.pendingDetail.value = id
    }

    private fun handleAnimeLink(intent: Intent) {
        val uri = intent.data ?: return
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()
        val isGithubDeepLink =
            scheme == "https" &&
                host == "hatsunemikuuwu.github.io" &&
                uri.path?.startsWith("/AnimeX-App") == true
        val rawId = if (isGithubDeepLink) uri.getQueryParameter("id")?.trim() else null
        val explicitEp = uri.getQueryParameter("ep")?.trim()?.takeIf { it.isNotBlank() }
        val compactParts =
            if (isGithubDeepLink && explicitEp == null && rawId != null && rawId.contains('.')) {
                rawId.split(".")
            } else {
                null
            }
        val id =
            when {
                scheme == "animex" && host == "anime" -> uri.lastPathSegment
                compactParts != null -> compactParts.getOrNull(0)
                isGithubDeepLink -> rawId
                else -> null
            }?.trim()?.takeIf { it.isNotBlank() } ?: return
        intent.data = null
        val epId =
            (compactParts?.getOrNull(1) ?: uri.getQueryParameter("ep"))
                ?.trim()
                ?.takeIf { it.isNotBlank() }
        if (epId != null) {
            val idx =
                (compactParts?.getOrNull(2) ?: uri.getQueryParameter("idx"))
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
            val name = uri.getQueryParameter("t")?.trim().orEmpty()
            val startAtMs =
                compactParts
                    ?.getOrNull(3)
                    ?.trim()
                    ?.toLongOrNull()
                    ?.takeIf { it >= 0L }
                    ?.times(1_000L)
                    ?: uri
                        .getQueryParameter("ms")
                        ?.trim()
                        ?.toLongOrNull()
                        ?.takeIf { it >= 0L }
            val title =
                when {
                    idx != null && name.isNotEmpty() -> "$name - Ep $idx"
                    name.isNotEmpty() -> name
                    idx != null -> "Episode $idx"
                    else -> ""
                }
            NotificationRouter.pendingEpisode.value = EpisodeLink(id, epId, idx, title, startAtMs)
            return
        }
        NotificationRouter.pendingDetail.value = id
    }
}
