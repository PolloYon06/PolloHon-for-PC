@file:Suppress("PackageDirectoryMismatch", "unused")

package android.content

import tachiyomi.core.common.preference.JvmPreferenceStore
import tachiyomi.core.common.preference.PreferenceStore
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

open class Context(
    private val dataDir: File = defaultDataDir(),
) {
    private val prefsCache = ConcurrentHashMap<String, SharedPreferences>()

    open fun getApplicationContext(): Context = this

    open fun getFilesDir(): File = File(dataDir, "files").apply { mkdirs() }

    open fun getCacheDir(): File = File(dataDir, "cache").apply { mkdirs() }

    open fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
        return prefsCache.computeIfAbsent(name) {
            val prefsFile = File(File(dataDir, "shared_prefs"), "$name.json")
            PreferenceStoreSharedPreferences(JvmPreferenceStore(prefsFile))
        }
    }

    companion object {
        const val MODE_PRIVATE: Int = 0

        private fun defaultDataDir(): File {
            val xdgData = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
            val root = if (xdgData != null) File(xdgData) else File(System.getProperty("user.home"), ".local/share")
            return File(root, "PolloHon-for-PC/extensions_data")
        }
    }
}

private class PreferenceStoreSharedPreferences(
    private val store: PreferenceStore,
) : SharedPreferences {
    private val listeners = CopyOnWriteArraySet<SharedPreferences.OnSharedPreferenceChangeListener>()

    override fun getAll(): Map<String, *> = store.getAll()

    override fun getString(key: String, defValue: String?): String? {
        val pref = store.getString(key, defValue ?: "")
        return if (pref.isSet()) pref.get() else defValue
    }

    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? {
        val pref = store.getStringSet(key, defValues ?: emptySet())
        return if (pref.isSet()) pref.get() else defValues
    }

    override fun getInt(key: String, defValue: Int): Int = store.getInt(key, defValue).get()

    override fun getLong(key: String, defValue: Long): Long = store.getLong(key, defValue).get()

    override fun getFloat(key: String, defValue: Float): Float = store.getFloat(key, defValue).get()

    override fun getBoolean(key: String, defValue: Boolean): Boolean = store.getBoolean(key, defValue).get()

    override fun contains(key: String): Boolean = store.getAll().containsKey(key)

    override fun edit(): SharedPreferences.Editor = EditorImpl()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) {
        listeners.add(listener)
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) {
        listeners.remove(listener)
    }

    private inner class EditorImpl : SharedPreferences.Editor {
        private val pending = mutableListOf<Pair<String, () -> Unit>>()
        private var clearRequested = false

        override fun putString(key: String, value: String?): SharedPreferences.Editor = apply {
            pending += key to {
                if (value == null) store.getString(key).delete() else store.getString(key).set(value)
            }
        }

        override fun putStringSet(key: String, values: Set<String>?): SharedPreferences.Editor = apply {
            pending += key to {
                if (values == null) store.getStringSet(key).delete() else store.getStringSet(key).set(values)
            }
        }

        override fun putInt(key: String, value: Int): SharedPreferences.Editor = apply {
            pending += key to { store.getInt(key).set(value) }
        }

        override fun putLong(key: String, value: Long): SharedPreferences.Editor = apply {
            pending += key to { store.getLong(key).set(value) }
        }

        override fun putFloat(key: String, value: Float): SharedPreferences.Editor = apply {
            pending += key to { store.getFloat(key).set(value) }
        }

        override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = apply {
            pending += key to { store.getBoolean(key).set(value) }
        }

        override fun remove(key: String): SharedPreferences.Editor = apply {
            pending += key to { store.getString(key).delete() }
        }

        override fun clear(): SharedPreferences.Editor = apply {
            clearRequested = true
        }

        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            if (clearRequested) {
                store.getAll().keys.toList().forEach { k ->
                    store.getString(k).delete()
                }
            }
            val changedKeys = mutableListOf<String>()
            for ((key, op) in pending) {
                op()
                changedKeys += key
            }
            changedKeys.forEach { key ->
                listeners.forEach { it.onSharedPreferenceChanged(this@PreferenceStoreSharedPreferences, key) }
            }
        }
    }
}
