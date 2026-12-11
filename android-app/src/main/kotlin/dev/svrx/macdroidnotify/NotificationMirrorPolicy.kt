package dev.svrx.macdroidnotify

object NotificationMirrorPolicy {
    fun shouldForwardNotification(
        serviceEnabled: Boolean,
        packageName: String = "",
        appFilterEnabled: Boolean = false,
        allowedPackages: Set<String> = emptySet(),
    ): Boolean {
        if (!serviceEnabled) return false
        if (!appFilterEnabled) return true
        return allowedPackages.contains(packageName)
    }
}
