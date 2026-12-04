package com.tri.applocker

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import java.io.File
import java.security.MessageDigest

object AppPreferences {
    private const val PREF_NAME = "app_locker_prefs"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val KEY_PIN_LENGTH = "pin_length"
    private const val KEY_LOCKED_PACKAGES = "locked_packages"
    private const val KEY_LOCK_ENABLED = "lock_enabled"

    @Volatile
    private var cachedLockedPackages: Set<String>? = null

    @Volatile
    private var cachedLockEnabled: Boolean? = null

    @Volatile
    private var cachedHasPin: Boolean? = null

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun hasPin(context: Context): Boolean {
        cachedHasPin?.let { return it }
        val exists = !prefs(context).getString(KEY_PIN_HASH, null).isNullOrEmpty()
        cachedHasPin = exists
        return exists
    }

    fun getPinLength(context: Context): Int {
        return prefs(context).getInt(KEY_PIN_LENGTH, 4)
    }

    fun setPin(context: Context, pin: String) {
        val hash = sha256(pin)
        prefs(context).edit()
            .putString(KEY_PIN_HASH, hash)
            .putInt(KEY_PIN_LENGTH, pin.length)
            .apply()
        cachedHasPin = true
    }

    fun verifyPin(context: Context, inputPin: String): Boolean {
        val savedHash = prefs(context).getString(KEY_PIN_HASH, null) ?: return false
        return savedHash == sha256(inputPin)
    }

    fun isLockEnabled(context: Context): Boolean {
        cachedLockEnabled?.let { return it }
        val enabled = prefs(context).getBoolean(KEY_LOCK_ENABLED, true)
        cachedLockEnabled = enabled
        return enabled
    }

    fun setLockEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_LOCK_ENABLED, enabled).apply()
        cachedLockEnabled = enabled
    }

    fun getLockedPackages(context: Context): Set<String> {
        cachedLockedPackages?.let { return it }
        val set = prefs(context).getStringSet(KEY_LOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()
        cachedLockedPackages = set
        return set
    }

    fun isPackageLocked(context: Context, packageName: String): Boolean {
        return getLockedPackages(context).contains(packageName)
    }

    fun setPackageLocked(context: Context, packageName: String, locked: Boolean) {
        val updated = getLockedPackages(context).toMutableSet()
        if (locked) {
            updated.add(packageName)
        } else {
            updated.remove(packageName)
        }
        val immutableCopy = updated.toSet()
        prefs(context).edit().putStringSet(KEY_LOCKED_PACKAGES, immutableCopy).apply()
        cachedLockedPackages = immutableCopy
    }

    /**
     * Wipes 100% of SharedPreferences, internal files, and cache synchronously.
     */
    fun wipeAllData(context: Context) {
        val appCtx = context.applicationContext
        prefs(appCtx).edit().clear().commit()
        cachedLockedPackages = emptySet()
        cachedLockEnabled = false
        cachedHasPin = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            appCtx.deleteSharedPreferences(PREF_NAME)
        }

        deleteContents(appCtx.cacheDir)
        deleteContents(appCtx.filesDir)
        appCtx.dataDir?.let { dataDir ->
            File(dataDir, "shared_prefs").let { deleteContents(it) }
            File(dataDir, "code_cache").let { deleteContents(it) }
        }
    }

    /**
     * Requests Android OS to completely clear application user data (resetting app to freshly installed state).
     */
    fun clearApplicationUserDataViaOs(context: Context): Boolean {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.clearApplicationUserData() ?: false
        } catch (_: Exception) {
            false
        }
    }

    private fun deleteContents(dir: File?) {
        if (dir == null || !dir.exists()) return
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                deleteContents(child)
            }
            try {
                child.delete()
            } catch (_: Exception) {
            }
        }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }
}
