package com.fractanomics.crosstraining.ui.timer

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock

/**
 * Abstraction over a partial CPU wake lock so [TimerService] wake-lock lifecycle
 * can be unit-tested deterministically on the JVM without Android framework mocks.
 */
interface TimerWakeLock {
    val isHeld: Boolean
    fun acquire(timeoutMillis: Long)
    fun release()
}

/**
 * Production Android [TimerWakeLock] backed by a non-reference-counted [PowerManager.PARTIAL_WAKE_LOCK].
 * All system calls are bounded by an explicit timeout and guarded against OEM runtime exceptions.
 */
class AndroidTimerWakeLock(
    context: Context,
    tag: String = WAKE_LOCK_TAG
) : TimerWakeLock {

    private val wakeLock: PowerManager.WakeLock? = try {
        val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, tag)?.apply {
            setReferenceCounted(false)
        }
    } catch (_: RuntimeException) {
        null
    }

    override val isHeld: Boolean
        get() = try {
            wakeLock?.isHeld == true
        } catch (_: RuntimeException) {
            false
        }

    override fun acquire(timeoutMillis: Long) {
        try {
            wakeLock?.acquire(timeoutMillis.coerceAtLeast(1L))
        } catch (_: RuntimeException) {
            // Degrade gracefully on OEM power-manager quirks without crashing TimerService.
        }
    }

    override fun release() {
        try {
            val lock = wakeLock ?: return
            if (lock.isHeld) {
                lock.release()
            }
        } catch (_: RuntimeException) {
            // Safe no-op if already released by timeout or OS power policy.
        }
    }

    companion object {
        const val WAKE_LOCK_TAG = "CrossTraining:TimerWakeLock"
    }
}

/**
 * Manages a bounded, renewable [TimerWakeLock] lease tied strictly to active timer execution:
 * acquired only while the foreground service is active and the timer is running (`PREP`, `WORK`,
 * `REST`, or `TRANSITION`), renewed without 1 Hz Binder churn, and released immediately on pause,
 * idle, finish, or service teardown.
 */
class TimerWakeLockController(
    private val wakeLock: TimerWakeLock,
    private val monotonicClockMillis: () -> Long = { SystemClock.elapsedRealtime() },
    private val leaseDurationMillis: Long = DEFAULT_LEASE_DURATION_MILLIS,
    private val renewWindowMillis: Long = DEFAULT_RENEW_WINDOW_MILLIS
) {
    private var leaseExpiresAtMillis: Long = 0L

    val isHeld: Boolean
        get() = wakeLock.isHeld

    fun syncForSnapshot(snapshot: TimerSnapshot, isServiceActive: Boolean) {
        val shouldHold = isServiceActive &&
            snapshot.isRunning &&
            snapshot.phase != TimerPhase.IDLE &&
            snapshot.phase != TimerPhase.FINISHED

        if (!shouldHold) {
            release()
            return
        }

        val boundedLease = leaseDurationMillis.coerceAtLeast(1L)
        val clampedWindow = renewWindowMillis.coerceIn(0L, boundedLease)
        val now = monotonicClockMillis()
        val renewThreshold = leaseExpiresAtMillis - clampedWindow
        if (!wakeLock.isHeld || now >= renewThreshold) {
            wakeLock.acquire(boundedLease)
            leaseExpiresAtMillis = now + boundedLease
        }
    }

    fun release() {
        leaseExpiresAtMillis = 0L
        if (wakeLock.isHeld) {
            wakeLock.release()
        }
    }

    companion object {
        const val DEFAULT_LEASE_DURATION_MILLIS: Long = 30L * 60L * 1_000L
        const val DEFAULT_RENEW_WINDOW_MILLIS: Long = 2L * 60L * 1_000L
    }
}
