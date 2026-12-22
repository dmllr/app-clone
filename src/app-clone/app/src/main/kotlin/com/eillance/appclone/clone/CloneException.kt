package com.eillance.appclone.clone

import com.eillance.appclone.engine.host.ProfileLauncher

/** Why making, opening or removing a clone did not work. */
sealed class CloneException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class Unsupported(val detail: String, cause: Throwable) : CloneException(detail, cause)
    class Storage(val detail: String, cause: Throwable) : CloneException(detail, cause)
    class Refused(val reason: String) : CloneException(reason)
    class Cancelled : CloneException("Cancelled by the user")
    class Blocked(val obstacle: ProfileLauncher.Obstacle) : CloneException(obstacle.name)
}
