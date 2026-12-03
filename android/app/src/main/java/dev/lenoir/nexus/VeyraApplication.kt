package dev.lenoir.nexus

import android.app.Application
import dev.lenoir.nexus.stream.StreamSession

/**
 * Owns the process-wide live session so streaming survives Activity changes.
 */
class VeyraApplication : Application() {
    val streamSession: StreamSession by lazy { StreamSession(this) }

    override fun onCreate() {
        super.onCreate()
        // Touch the lazy session early so rotation/error observers are ready
        // before the studio (or a restarted service) connects.
        streamSession
    }
}
