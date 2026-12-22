package com.pitchpulse.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pitchpulse.MainActivity
import com.pitchpulse.data.demo.DemoDataSource
import com.pitchpulse.domain.model.MatchStatus
import com.pitchpulse.domain.model.MatchSummary
import com.pitchpulse.domain.model.TeamRef

/**
 * Manages ongoing live match notifications (grouped under GROUP_KEY with summary) and
 * promoted ongoing Live Update notifications (Android 16 / API 36+, One UI 8/9 Now Bar).
 * Strictly avoids custom RemoteViews and setColorized(true) so promoted notifications qualify
 * for Samsung Now Bar and status-bar live chips.
 */
object LiveMatchNotificationManager {

    const val CHANNEL_ID = "pitchpulse_live_matches"
    const val GROUP_KEY = "pitchpulse_live_matches"
    const val NOTIFICATION_ID_SUMMARY = 4100
    const val NOTIFICATION_ID_LIVE = 4101
    private const val NOTIFICATION_ID_MATCH_BASE = 4200
    const val EXTRA_OPEN_MATCH_ID = "com.pitchpulse.extra.OPEN_MATCH_ID"

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Live Match Updates",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Ongoing live scores and match progress for Samsung Now Bar and status-bar chips."
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasPostNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun canPostPromotedNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 36) return false
        return runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.canPostPromotedNotifications()
        }.getOrDefault(false)
    }

    fun openPromotionSettings(context: Context) {
        val intents = buildList {
            if (Build.VERSION.SDK_INT >= 36) {
                add(
                    Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
            }
            add(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        }
        for (intent in intents) {
            try {
                context.startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: Exception) {
            }
        }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openDeveloperOptions(context: Context) {
        val intents = listOf(
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
        for (intent in intents) {
            try {
                context.startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: Exception) {
            }
        }
    }

    private fun buildMatchNotification(
        context: Context,
        match: MatchSummary,
        requestPromoted: Boolean,
        groupKey: String?,
    ): Notification {
        val minute = parseMatchMinute(match)
        val homeCode = match.homeTeam.shortName.take(3).uppercase()
        val awayCode = match.awayTeam.shortName.take(3).uppercase()
        val homeScore = match.homeScore ?: 0
        val awayScore = match.awayScore ?: 0
        val clockLabel = when (match.status) {
            MatchStatus.HALFTIME -> "HT"
            MatchStatus.FINISHED -> "FT"
            MatchStatus.LIVE -> match.clockDisplay?.takeIf { it.isNotBlank() } ?: "${minute}'"
            else -> "LIVE"
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_MATCH_ID, match.id)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            match.id.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = "$homeCode $homeScore - $awayScore $awayCode"
        val text = "${match.leagueName} • $clockLabel"
        val leadCode = if (awayScore > homeScore) awayCode else homeCode
        val shortChip = "$leadCode $homeScore-$awayScore"

        return if (Build.VERSION.SDK_INT >= 36) {
            val progressStyle = Notification.ProgressStyle()
                .setStyledByProgress(true)
                .setProgress(minute.coerceIn(0, 90))
                .setProgressSegments(
                    listOf(
                        Notification.ProgressStyle.Segment(45),
                        Notification.ProgressStyle.Segment(45),
                    ),
                )

            Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(title)
                .setContentText(text)
                .setSubText(clockLabel)
                .setShortCriticalText(shortChip)
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_EVENT)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setStyle(progressStyle)
                .apply {
                    if (groupKey != null) setGroup(groupKey)
                }
                .build()
                .apply {
                    flags = flags or Notification.FLAG_ONGOING_EVENT
                    if (requestPromoted) {
                        extras.putBoolean("android.requestPromotedOngoing", true)
                    }
                }
        } else {
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(title)
                .setContentText(text)
                .setSubText(clockLabel)
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setProgress(90, minute.coerceIn(0, 90), false)
                .apply {
                    if (groupKey != null) setGroup(groupKey)
                }
                .build()
                .apply {
                    flags = flags or Notification.FLAG_ONGOING_EVENT
                }
        }
    }

    /**
     * Posts a single promoted Live Update notification for the pinned match (Now Bar / status-bar chip).
     */
    fun showLiveMatchNotification(context: Context, match: MatchSummary): Boolean {
        if (!hasPostNotificationPermission(context)) return false
        ensureChannel(context)
        val notification = buildMatchNotification(
            context = context,
            match = match,
            requestPromoted = true,
            groupKey = GROUP_KEY,
        )
        return runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_LIVE, notification)
            true
        }.getOrDefault(false)
    }

    /**
     * Posts grouped ongoing notifications for all active live matches plus a summary notification.
     * The first/top match requests Live Update promotion (Now Bar / status-bar chip).
     */
    fun showAllLiveMatchNotifications(context: Context, matches: List<MatchSummary>): Int {
        if (!hasPostNotificationPermission(context) || matches.isEmpty()) return 0
        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        var postedCount = 0

        matches.forEachIndexed { idx, match ->
            val notificationId = if (idx == 0) {
                NOTIFICATION_ID_LIVE
            } else {
                NOTIFICATION_ID_MATCH_BASE + (match.id.hashCode() and 0x7FFF)
            }
            val notif = buildMatchNotification(
                context = context,
                match = match,
                requestPromoted = idx == 0,
                groupKey = GROUP_KEY,
            )
            if (runCatching { manager.notify(notificationId, notif); true }.getOrDefault(false)) {
                postedCount++
            }
        }

        if (postedCount > 0) {
            val summaryIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID_SUMMARY,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val summaryText = "$postedCount live match${if (postedCount == 1) "" else "es"} in progress"
            val summary = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("PitchPulse Live Scores")
                .setContentText(summaryText)
                .setSubText("$postedCount LIVE")
                .setContentIntent(summaryIntent)
                .setGroup(GROUP_KEY)
                .setGroupSummary(true)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
                .apply {
                    flags = flags or Notification.FLAG_ONGOING_EVENT
                }
            runCatching { manager.notify(NOTIFICATION_ID_SUMMARY, summary) }
        }
        return postedCount
    }

    fun showTestLiveUpdate(context: Context): Boolean {
        val sample = MatchSummary(
            id = "demo_live_now_bar",
            leagueKey = "ucl",
            leagueName = "UEFA Champions League",
            homeTeam = TeamRef(
                id = "rm",
                name = "Real Madrid",
                shortName = "RMA",
                primaryColorHex = 0xFFFFFFFF,
                secondaryColorHex = 0xFFF5C542,
            ),
            awayTeam = TeamRef(
                id = "ars",
                name = "Arsenal",
                shortName = "ARS",
                primaryColorHex = 0xFFEF0107,
                secondaryColorHex = 0xFFFFFFFF,
            ),
            kickoffUtcIso = "2026-12-22T20:00:00Z",
            status = MatchStatus.LIVE,
            homeScore = 2,
            awayScore = 1,
            matchElapsed = 67,
            clockDisplay = "67'",
            round = "Quarter-Final",
        )
        return showLiveMatchNotification(context, sample)
    }

    /**
     * Posts grouped live notifications for Demo Mode's current live matches (used by Settings test button).
     */
    fun showTestLiveNotifications(context: Context): Int {
        val live = DemoDataSource.getLiveMatches()
        return if (live.isNotEmpty()) {
            showAllLiveMatchNotifications(context, live)
        } else {
            if (showTestLiveUpdate(context)) 1 else 0
        }
    }

    fun cancelLiveMatchNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_LIVE)
        }
    }

    fun cancelMatchNotification(context: Context, matchId: String) {
        runCatching {
            val id = NOTIFICATION_ID_MATCH_BASE + (matchId.hashCode() and 0x7FFF)
            NotificationManagerCompat.from(context).cancel(id)
        }
    }

    fun cancelAllLiveNotifications(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancelAll()
        }
    }

    private fun parseMatchMinute(match: MatchSummary): Int {
        if (match.status == MatchStatus.HALFTIME) return 45
        if (match.status == MatchStatus.FINISHED) return 90
        match.matchElapsed?.let { return it.coerceIn(0, 90) }
        val digits = match.clockDisplay
            ?.takeWhile { it.isDigit() }
            ?.toIntOrNull()
        return (digits ?: 1).coerceIn(0, 90)
    }
}
