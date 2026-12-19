package com.uwu.animex.core.notification

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.uwu.animex.MainActivity
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.EpisodeSource
import com.uwu.animex.data.update.AppUpdate
import com.uwu.animex.ui.viewmodel.DiscussionScope

object AppNotifier {
    const val CHANNEL_EPISODES = "episode_alerts_high"
    private const val LEGACY_CHANNEL_EPISODES = "episode_alerts"
    const val CHANNEL_APP_UPDATE = AppUpdate.CHANNEL_ID
    const val CHANNEL_EPISODES_WATCHING = "episode_watching"
    const val CHANNEL_EPISODES_PLAN_TO_WATCH = "episode_plan_to_watch"
    const val CHANNEL_DISCUSSIONS = "discussion_alerts"
    const val CHANNEL_ANNOUNCEMENTS = "dev_announcements"
    private const val LEGACY_CHANNEL_EPISODE_CHECK = "episode_check"

    private const val TAG_EPISODES = "episode_alerts_tag"
    private const val TAG_DISCUSSIONS = "discussion_alerts_tag"
    private const val TAG_ANNOUNCEMENTS = "dev_announcements_tag"
    private const val CHANNEL_GROUP_EPISODES = "group_episodes"
    private const val CHANNEL_GROUP_SOCIAL = "group_social"
    private const val CHANNEL_GROUP_APP = "group_app"
    private const val GROUP_EPISODES = "com.uwu.animex.EPISODES"
    private const val GROUP_DISCUSSIONS = "com.uwu.animex.DISCUSSIONS"
    private const val ID_EPISODES_SUMMARY = 7100
    private const val ID_DISCUSSIONS_SUMMARY = 7200
    private const val REQUEST_OPEN_CENTER = 7103
    const val EXTRA_OPEN_DETAIL = "open_detail_id"
    const val EXTRA_OPEN_NOTIFICATIONS = "open_notification_center"
    const val EXTRA_OPEN_DISCUSSION_SCOPE = "open_discussion_scope"
    const val EXTRA_OPEN_DISCUSSION_TARGET_ID = "open_discussion_target_id"
    const val EXTRA_OPEN_DISCUSSION_TITLE = "open_discussion_title"
    const val EXTRA_OPEN_DISCUSSION_COMMENT_ID = "open_discussion_comment_id"
    const val EXTRA_OPEN_DISCUSSION_PARENT_ID = "open_discussion_parent_id"
    const val EXTRA_OPEN_GLOBAL_CHAT = "open_global_chat"
    private const val REQUEST_APP_UPDATE = 7101
    private const val REQUEST_APP_UPDATE_ACTION = 7102

    fun episodeChannel(source: EpisodeSource): String =
        when (source) {
            EpisodeSource.WATCHING -> CHANNEL_EPISODES_WATCHING
            EpisodeSource.PLAN_TO_WATCH -> CHANNEL_EPISODES_PLAN_TO_WATCH
            EpisodeSource.SUBSCRIBED -> CHANNEL_EPISODES
        }

    fun episodeText(
        episode: Int?,
        episodeTitle: String? = null,
    ): String {
        if (episode == null) return AppStrings.get(R.string.str_a_new_episode_is_out)
        val named = if (!episodeTitle.isNullOrBlank()) " : $episodeTitle" else ""
        return AppStrings.get(R.string.fmt_episode_just_released, episode, named)
    }

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(LEGACY_CHANNEL_EPISODES)
        nm.deleteNotificationChannel(LEGACY_CHANNEL_EPISODE_CHECK)
        nm.createNotificationChannelGroups(
            listOf(
                NotificationChannelGroup(CHANNEL_GROUP_EPISODES, context.getString(R.string.notif_group_episodes)),
                NotificationChannelGroup(CHANNEL_GROUP_SOCIAL, context.getString(R.string.notif_group_social)),
                NotificationChannelGroup(CHANNEL_GROUP_APP, context.getString(R.string.notif_group_app)),
            ),
        )
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(
                    CHANNEL_EPISODES,
                    context.getString(R.string.episode_channel_name),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = context.getString(R.string.episode_channel_description)
                    group = CHANNEL_GROUP_EPISODES
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_EPISODES_WATCHING,
                    context.getString(R.string.str_watching),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = context.getString(R.string.episode_channel_watching_description)
                    group = CHANNEL_GROUP_EPISODES
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_EPISODES_PLAN_TO_WATCH,
                    context.getString(R.string.episode_channel_plan_to_watch_name),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = context.getString(R.string.episode_channel_plan_to_watch_description)
                    group = CHANNEL_GROUP_EPISODES
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_DISCUSSIONS,
                    context.getString(R.string.discussion_channel_name),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = context.getString(R.string.discussion_channel_description)
                    group = CHANNEL_GROUP_SOCIAL
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_APP_UPDATE,
                    context.getString(R.string.update_channel_name),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = context.getString(R.string.update_channel_description)
                    group = CHANNEL_GROUP_APP
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_ANNOUNCEMENTS,
                    context.getString(R.string.announcement_channel_name),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = context.getString(R.string.announcement_channel_description)
                    group = CHANNEL_GROUP_APP
                    enableVibration(true)
                },
            ),
        )
    }

    fun canPost(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun openSystemSettings(context: Context) {
        val intent =
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            val _ = runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    fun showAppUpdate(
        context: Context,
        version: String?,
    ): Boolean {
        val s = NotificationPrefs.state.value
        if (!s.enabled || !s.appUpdates || !canPost(context)) return false
        createChannels(context)

        val text =
            if (version.isNullOrBlank()) {
                AppStrings.get(R.string.str_a_new_version_of_animex_is)
            } else {
                AppStrings.get(R.string.fmt_version_ready_to_install, version.removePrefix("v"))
            }
        val notif =
            NotificationCompat
                .Builder(context, CHANNEL_APP_UPDATE)
                .setSmallIcon(R.drawable.ic_stat_download)
                .setContentTitle(AppStrings.get(R.string.str_animex_update_available))
                .setContentText(text)
                .setStyle(
                    NotificationCompat
                        .BigTextStyle()
                        .bigText(AppStrings.get(R.string.fmt_tap_to_view_changelog_and_download, text)),
                ).setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                .setOnlyAlertOnce(true)
                .setContentIntent(openUpdateIntent(context, REQUEST_APP_UPDATE))
                .addAction(
                    0,
                    AppStrings.get(R.string.str_what_s_new),
                    openUpdateIntent(context, REQUEST_APP_UPDATE_ACTION),
                ).setAutoCancel(true)
                .build()
        NotificationManagerCompat.from(context).notify(AppUpdate.NOTIFICATION_ID, notif)
        return true
    }

    fun showDevAnnouncement(
        context: Context,
        title: String?,
        body: String,
        url: String? = null,
    ): Boolean {
        val cleanBody = body.trim()
        if (cleanBody.isEmpty() || !canPost(context)) return false
        createChannels(context)

        val cleanTitle =
            title
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: AppStrings.get(R.string.str_dev_announcement_default_title)
        val cleanUrl =
            url
                ?.trim()
                ?.takeIf { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
        val notifId = "$cleanTitle:$cleanBody".hashCode()
        val tapIntent =
            if (cleanUrl != null) {
                Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } else {
                Intent(context, MainActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP,
                )
            }
        val pendingIntent =
            PendingIntent.getActivity(
                context,
                notifId,
                tapIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        val builder =
            NotificationCompat
                .Builder(context, CHANNEL_ANNOUNCEMENTS)
                .setSmallIcon(R.drawable.ic_stat_episode)
                .setContentTitle(cleanTitle)
                .setContentText(cleanBody)
                .setStyle(NotificationCompat.BigTextStyle().bigText(cleanBody))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
        if (cleanUrl != null) {
            builder.addAction(0, AppStrings.get(R.string.str_open_link), pendingIntent)
        }
        NotificationManagerCompat.from(context).notify(TAG_ANNOUNCEMENTS, notifId, builder.build())
        return true
    }

    fun showEpisode(
        context: Context,
        movieId: String,
        title: String?,
        episode: Int?,
        episodeTitle: String? = null,
        thumbnail: Bitmap? = null,
        channelId: String = CHANNEL_EPISODES,
    ): Boolean {
        val s = NotificationPrefs.state.value
        if (!s.enabled || !s.episodes || !canPost(context)) return false
        createChannels(context)

        val open =
            PendingIntent.getActivity(
                context,
                movieId.hashCode(),
                Intent(context, MainActivity::class.java)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP,
                    ).putExtra(EXTRA_OPEN_DETAIL, movieId),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        val text = episodeText(episode, episodeTitle)
        val notif =
            NotificationCompat
                .Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_episode)
                .setContentTitle(title ?: AppStrings.get(R.string.str_new_episode_available))
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setLargeIcon(thumbnail)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .setGroup(GROUP_EPISODES)
                .setContentIntent(open)
                .addAction(0, AppStrings.get(R.string.str_open_anime), open)
                .setAutoCancel(true)
                .build()

        val nm = NotificationManagerCompat.from(context)

        nm.notify(TAG_EPISODES, movieId.hashCode(), notif)
        nm.notify(ID_EPISODES_SUMMARY, episodesSummary(context, channelId))
        return true
    }

    private fun episodesSummary(
        context: Context,
        channelId: String,
    ): android.app.Notification =
        NotificationCompat
            .Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_episode)
            .setContentTitle(AppStrings.get(R.string.episode_channel_name))
            .setContentText(AppStrings.get(R.string.str_there_are_new_episodes_from_your))
            .setGroup(GROUP_EPISODES)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    REQUEST_OPEN_CENTER,
                    Intent(context, MainActivity::class.java)
                        .addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP,
                        ).putExtra(EXTRA_OPEN_NOTIFICATIONS, true),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            ).setAutoCancel(true)
            .build()

    fun showDiscussionComment(
        context: Context,
        scope: DiscussionScope,
        targetId: String,
        title: String?,
        commentId: String,
        author: String?,
        message: String,
        newCount: Int = 1,
    ): Boolean {
        val label =
            title?.takeIf(String::isNotBlank)
                ?: if (scope ==
                    DiscussionScope.Episode
                ) {
                    AppStrings.get(R.string.str_episode_comments)
                } else {
                    AppStrings.get(R.string.str_anime_discussions)
                }
        val sender = author?.takeIf(String::isNotBlank) ?: AppStrings.get(R.string.str_someone)
        val header =
            if (newCount > 1) {
                AppStrings.get(R.string.fmt_new_comments_in, newCount, label)
            } else {
                AppStrings.get(R.string.fmt_new_comments_in_2, label)
            }
        val body =
            if (message.isNotBlank()) {
                "$sender: $message"
            } else {
                AppStrings.get(R.string.fmt_also_commented_in_this_discussion, sender)
            }
        return showDiscussion(
            context = context,
            scope = scope,
            targetId = targetId,
            title = title,
            commentId = commentId,
            parentCommentId = null,
            notifTitle = header,
            notifBody = body,
            notifKey = "thread:${scope.name}:$targetId:$commentId",
            actionLabel = AppStrings.get(R.string.str_view_comments),
        )
    }

    fun showCommentReply(
        context: Context,
        episodeId: String,
        title: String?,
        parentCommentId: String,
        replyId: String,
        author: String?,
        message: String,
        newCount: Int = 1,
    ): Boolean {
        val sender = author?.takeIf(String::isNotBlank) ?: AppStrings.get(R.string.str_someone)
        val label = title?.takeIf(String::isNotBlank)
        val header =
            when {
                newCount > 1 && label != null -> AppStrings.get(R.string.fmt_new_replies_in, newCount, label)
                newCount > 1 -> AppStrings.get(R.string.fmt_new_replies_to_your_comment, newCount)
                else -> AppStrings.get(R.string.fmt_replied_to_your_comment, sender)
            }
        val body =
            when {
                message.isNotBlank() && newCount > 1 -> "$sender: $message"
                message.isNotBlank() -> message
                label != null -> AppStrings.get(R.string.fmt_tap_to_view_replies_in, label)
                else -> AppStrings.get(R.string.str_tap_to_view_replies)
            }
        return showDiscussion(
            context = context,
            scope = DiscussionScope.Episode,
            targetId = episodeId,
            title = title,
            commentId = replyId,
            parentCommentId = parentCommentId,
            notifTitle = header,
            notifBody = body,
            notifKey = "reply:$parentCommentId:$replyId",
            actionLabel = AppStrings.get(R.string.str_view_replies),
        )
    }

    fun showGlobalChatReply(
        context: Context,
        messageId: String,
        author: String?,
        message: String,
        newCount: Int = 1,
    ): Boolean {
        val s = NotificationPrefs.state.value
        if (!s.enabled || !s.discussions || !canPost(context)) return false
        createChannels(context)

        val sender = author?.takeIf(String::isNotBlank) ?: AppStrings.get(R.string.str_someone)
        val chatTitle = AppStrings.get(R.string.global_chat_title)
        val notifTitle =
            if (newCount > 1) {
                AppStrings.get(R.string.fmt_new_replies_in, newCount, chatTitle)
            } else {
                AppStrings.get(R.string.fmt_replied_to_your_comment, sender)
            }
        val notifBody =
            when {
                message.isNotBlank() && newCount > 1 -> "$sender: $message"
                message.isNotBlank() -> message
                else -> AppStrings.get(R.string.fmt_tap_to_view_replies_in, chatTitle)
            }
        val notifKey = "global_chat_reply:$messageId"
        val open =
            PendingIntent.getActivity(
                context,
                notifKey.hashCode(),
                Intent(context, MainActivity::class.java)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP,
                    ).putExtra(EXTRA_OPEN_GLOBAL_CHAT, true),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        val notif =
            NotificationCompat
                .Builder(context, CHANNEL_DISCUSSIONS)
                .setSmallIcon(R.drawable.ic_stat_episode)
                .setContentTitle(notifTitle)
                .setContentText(notifBody)
                .setStyle(NotificationCompat.BigTextStyle().bigText(notifBody))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .setGroup(GROUP_DISCUSSIONS)
                .setContentIntent(open)
                .addAction(0, AppStrings.get(R.string.str_view_replies), open)
                .setAutoCancel(true)
                .build()

        val nm = NotificationManagerCompat.from(context)
        nm.notify(TAG_DISCUSSIONS, notifKey.hashCode(), notif)
        nm.notify(ID_DISCUSSIONS_SUMMARY, discussionsSummary(context, open))
        return true
    }

    private fun showDiscussion(
        context: Context,
        scope: DiscussionScope,
        targetId: String,
        title: String?,
        commentId: String,
        parentCommentId: String?,
        notifTitle: String,
        notifBody: String,
        notifKey: String,
        actionLabel: String,
    ): Boolean {
        val s = NotificationPrefs.state.value
        if (!s.enabled || !s.discussions || !canPost(context)) return false
        createChannels(context)

        val open =
            PendingIntent.getActivity(
                context,
                notifKey.hashCode(),
                Intent(context, MainActivity::class.java)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP,
                    ).putExtra(EXTRA_OPEN_DISCUSSION_SCOPE, scope.name)
                    .putExtra(EXTRA_OPEN_DISCUSSION_TARGET_ID, targetId)
                    .putExtra(EXTRA_OPEN_DISCUSSION_TITLE, title.orEmpty())
                    .putExtra(EXTRA_OPEN_DISCUSSION_COMMENT_ID, commentId)
                    .apply {
                        if (!parentCommentId.isNullOrBlank()) {
                            putExtra(EXTRA_OPEN_DISCUSSION_PARENT_ID, parentCommentId)
                        }
                    },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        val notif =
            NotificationCompat
                .Builder(context, CHANNEL_DISCUSSIONS)
                .setSmallIcon(R.drawable.ic_stat_episode)
                .setContentTitle(notifTitle)
                .setContentText(notifBody)
                .setStyle(NotificationCompat.BigTextStyle().bigText(notifBody))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .setGroup(GROUP_DISCUSSIONS)
                .setContentIntent(open)
                .addAction(0, actionLabel, open)
                .setAutoCancel(true)
                .build()

        val nm = NotificationManagerCompat.from(context)
        nm.notify(TAG_DISCUSSIONS, notifKey.hashCode(), notif)
        nm.notify(ID_DISCUSSIONS_SUMMARY, discussionsSummary(context, open))
        return true
    }

    private fun discussionsSummary(
        context: Context,
        contentIntent: PendingIntent,
    ): android.app.Notification =
        NotificationCompat
            .Builder(context, CHANNEL_DISCUSSIONS)
            .setSmallIcon(R.drawable.ic_stat_episode)
            .setContentTitle(AppStrings.get(R.string.str_discussion_activity))
            .setContentText(AppStrings.get(R.string.str_there_are_new_comments_and_replies))
            .setGroup(GROUP_DISCUSSIONS)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

    private fun openUpdateIntent(
        context: Context,
        requestCode: Int,
    ): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP,
                ).putExtra(AppUpdate.EXTRA_OPEN_UPDATE, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
