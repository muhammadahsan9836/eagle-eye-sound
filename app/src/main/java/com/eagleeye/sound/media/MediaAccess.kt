package com.eagleeye.sound.media

import android.service.notification.NotificationListenerService

/**
 * Android only tells an app what other players are playing if it has notification access.
 * The app reads no notifications; this class exists so the driver can grant that access.
 */
class MediaAccess : NotificationListenerService()
