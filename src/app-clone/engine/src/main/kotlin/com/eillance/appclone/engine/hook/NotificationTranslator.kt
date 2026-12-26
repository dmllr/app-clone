package com.eillance.appclone.engine.hook

import android.app.Notification
import android.app.NotificationChannel
import android.service.notification.StatusBarNotification
import com.eillance.appclone.engine.guest.Guest
import com.eillance.appclone.engine.reflect.call
import com.eillance.appclone.engine.reflect.write

/** Keeps the notifications and channels of the profiles apart: to the system they all belong to the host. */
internal object NotificationTranslator : ServiceTranslator {
    private const val TAG_POSITION = 2

    /** Leads every tag and channel id of a profile. */
    fun prefix(profileId: Int) = "profile$profileId:"

    override fun invoke(guest: Guest, call: ServiceCall): Any? {
        val prefix = prefix(guest.profile.id)
        when (call.name) {
            "enqueueNotificationWithTag" -> {
                call.arguments[TAG_POSITION] = prefix + (call.arguments[TAG_POSITION] ?: "")
                call.first<Notification>()?.let { adopt(guest, it) }
            }
            "cancelNotificationWithTag" -> call.arguments[TAG_POSITION] = prefix + (call.arguments[TAG_POSITION] ?: "")
            "cancelAllNotifications" -> return cancelAll(guest)
            "getAppActiveNotifications" -> return active(guest, call)
            "createNotificationChannels" -> forEachItem<NotificationChannel>(call.arguments[1]) { channel ->
                if (!channel.id.startsWith(prefix)) channel.write("mId", prefix + channel.id)
            }.also { return restoreChannels(guest, call) }
            "getNotificationChannel", "deleteNotificationChannel", "getConversationNotificationChannel" -> prefixChannelId(prefix, call)
            "getNotificationChannels" -> {
                val result = IdentityTranslator.invoke(guest, call)
                retain(result) { (it as NotificationChannel).id.startsWith(prefix) }
                forEachItem<NotificationChannel>(result) { it.write("mId", it.id.removePrefix(prefix)) }
                return result
            }
        }
        val result = IdentityTranslator.invoke(guest, call)
        (result as? NotificationChannel)?.let { it.write("mId", it.id.removePrefix(prefix)) }
        return result
    }

    /** Makes [notification] recognizable as the profile's, and files it under the profile's channel. */
    fun adopt(guest: Guest, notification: Notification) {
        val prefix = prefix(guest.profile.id)
        val channel = notification.channelId
        if (channel != null && !channel.startsWith(prefix)) notification.write("mChannelId", prefix + channel)
        if (notification.extras.getCharSequence(Notification.EXTRA_SUB_TEXT) == null) {
            notification.extras.putCharSequence(Notification.EXTRA_SUB_TEXT, guest.profile.name)
        }
    }

    /** The guest keeps the channel objects it created, so their ids must read as before once the call is made. */
    private fun restoreChannels(guest: Guest, call: ServiceCall): Any? = try {
        IdentityTranslator.invoke(guest, call)
    } finally {
        val prefix = prefix(guest.profile.id)
        forEachItem<NotificationChannel>(call.arguments[1]) { it.write("mId", it.id.removePrefix(prefix)) }
    }

    /** The channel id is the last string, or in the conversation variant the string before the flag. */
    private fun prefixChannelId(prefix: String, call: ServiceCall) {
        val flag = call.indexOf(Boolean::class.javaPrimitiveType!!)
        val index = if (flag > 0) flag - 1 else call.arguments.indexOfLast { it is String }
        call.arguments[index] = prefix + call.arguments[index]
    }

    private fun active(guest: Guest, call: ServiceCall): Any? {
        val prefix = prefix(guest.profile.id)
        val result = IdentityTranslator.invoke(guest, call)
        retain(result) { shown ->
            shown as StatusBarNotification
            // That of a foreground service has no tag; its channel tells whose it is.
            (shown.tag ?: shown.notification.channelId.orEmpty()).startsWith(prefix)
        }
        forEachItem<StatusBarNotification>(result) { it.write("tag", it.tag.orEmpty().removePrefix(prefix).ifEmpty { null }) }
        return result
    }

    private fun cancelAll(guest: Guest): Any? {
        val manager = guest.host.getSystemService(android.app.NotificationManager::class.java)
        manager.activeNotifications.forEach { manager.cancel(it.tag, it.id) }
        return null
    }

    private fun retain(slice: Any?, keep: (Any?) -> Boolean) = items(slice)?.removeAll { !keep(it) }

    private inline fun <reified T> forEachItem(slice: Any?, action: (T) -> Unit) = items(slice)?.forEach { if (it is T) action(it) }

    @Suppress("UNCHECKED_CAST")
    private fun items(slice: Any?): MutableList<Any?>? = slice?.call("getList") as MutableList<Any?>?
}
