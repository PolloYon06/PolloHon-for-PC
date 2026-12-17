package tachiyomi.core.common.preference

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class JvmPreferenceStore(
    private val file: File,
) : PreferenceStore {

    @Inject
    constructor() : this(defaultPreferencesFile())

    private val json = Json { prettyPrint = true }
    private val lock = Any()
    private val keyFlow = MutableSharedFlow<String?>(extraBufferCapacity = 64)
    private val values: MutableMap<String, JsonElement> = loadFromDisk()

    private fun loadFromDisk(): MutableMap<String, JsonElement> {
        if (!file.exists()) return mutableMapOf()
        return try {
            val content = file.readText()
            if (content.isBlank()) return mutableMapOf()
            val obj = json.decodeFromString(JsonObject.serializer(), content)
            obj.toMutableMap()
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    private fun saveToDisk() {
        file.parentFile?.mkdirs()
        val serialized = json.encodeToString(JsonObject.serializer(), JsonObject(values.toMap()))
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(serialized)
        try {
            Files.move(
                tmp.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: Exception) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    internal fun contains(key: String): Boolean = synchronized(lock) { values.containsKey(key) }

    internal fun remove(key: String) {
        synchronized(lock) {
            if (values.remove(key) != null) {
                saveToDisk()
            }
        }
        keyFlow.tryEmit(key)
    }

    internal fun <T> read(key: String, defaultValue: T, decode: (JsonElement) -> T?): T {
        return synchronized(lock) {
            val element = values[key] ?: return@synchronized defaultValue
            decode(element) ?: defaultValue
        }
    }

    internal fun write(key: String, element: JsonElement) {
        synchronized(lock) {
            values[key] = element
            saveToDisk()
        }
        keyFlow.tryEmit(key)
    }

    override fun getString(key: String, defaultValue: String): Preference<String> =
        JvmPreference(
            store = this,
            keyFlow = keyFlow,
            key = key,
            defaultValue = defaultValue,
            decode = { (it as? JsonPrimitive)?.content },
            encode = { JsonPrimitive(it) },
        )

    override fun getLong(key: String, defaultValue: Long): Preference<Long> =
        JvmPreference(
            store = this,
            keyFlow = keyFlow,
            key = key,
            defaultValue = defaultValue,
            decode = { (it as? JsonPrimitive)?.longOrNull },
            encode = { JsonPrimitive(it) },
        )

    override fun getInt(key: String, defaultValue: Int): Preference<Int> =
        JvmPreference(
            store = this,
            keyFlow = keyFlow,
            key = key,
            defaultValue = defaultValue,
            decode = { (it as? JsonPrimitive)?.intOrNull },
            encode = { JsonPrimitive(it) },
        )

    override fun getFloat(key: String, defaultValue: Float): Preference<Float> =
        JvmPreference(
            store = this,
            keyFlow = keyFlow,
            key = key,
            defaultValue = defaultValue,
            decode = { (it as? JsonPrimitive)?.floatOrNull },
            encode = { JsonPrimitive(it) },
        )

    override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> =
        JvmPreference(
            store = this,
            keyFlow = keyFlow,
            key = key,
            defaultValue = defaultValue,
            decode = { (it as? JsonPrimitive)?.booleanOrNull },
            encode = { JsonPrimitive(it) },
        )

    override fun getStringSet(key: String, defaultValue: Set<String>): Preference<Set<String>> =
        JvmPreference(
            store = this,
            keyFlow = keyFlow,
            key = key,
            defaultValue = defaultValue,
            decode = { el -> (el as? JsonArray)?.mapNotNull { it.jsonPrimitive.content }?.toSet() },
            encode = { set -> JsonArray(set.map(::JsonPrimitive)) },
        )

    override fun <T> getObjectFromString(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): Preference<T> =
        JvmPreference(
            store = this,
            keyFlow = keyFlow,
            key = key,
            defaultValue = defaultValue,
            decode = { el -> (el as? JsonPrimitive)?.content?.let(deserializer) },
            encode = { value -> JsonPrimitive(serializer(value)) },
        )

    override fun <T> getObjectFromInt(
        key: String,
        defaultValue: T,
        serializer: (T) -> Int,
        deserializer: (Int) -> T,
    ): Preference<T> =
        JvmPreference(
            store = this,
            keyFlow = keyFlow,
            key = key,
            defaultValue = defaultValue,
            decode = { el -> (el as? JsonPrimitive)?.intOrNull?.let(deserializer) },
            encode = { value -> JsonPrimitive(serializer(value)) },
        )

    override fun <T> getObjectSetFromStringSet(
        key: String,
        defaultValue: Set<T>,
        serializer: (T) -> String,
        deserializer: (String) -> T?,
    ): Preference<Set<T>> =
        JvmPreference(
            store = this,
            keyFlow = keyFlow,
            key = key,
            defaultValue = defaultValue,
            decode = { el ->
                (el as? JsonArray)?.mapNotNull { item -> deserializer(item.jsonPrimitive.content) }?.toSet()
            },
            encode = { set -> JsonArray(set.map { JsonPrimitive(serializer(it)) }) },
        )

    override fun getAll(): Map<String, *> = synchronized(lock) {
        values.mapValues { (_, el) ->
            when (el) {
                is JsonArray -> el.map { it.jsonPrimitive.content }.toSet()
                is JsonPrimitive -> el.booleanOrNull ?: el.longOrNull ?: el.floatOrNull ?: el.content
                else -> el.toString()
            }
        }
    }

    companion object {
        fun defaultPreferencesFile(
            env: Map<String, String> = System.getenv(),
            userHome: String = System.getProperty("user.home"),
        ): File {
            val xdgConfig = env["XDG_CONFIG_HOME"]?.takeIf { it.isNotBlank() }
            val configRoot = if (xdgConfig != null) File(xdgConfig) else File(userHome, ".config")
            return File(File(configRoot, "PolloHon-for-PC"), "preferences.json")
        }
    }
}

private class JvmPreference<T>(
    private val store: JvmPreferenceStore,
    private val keyFlow: Flow<String?>,
    private val key: String,
    private val defaultValue: T,
    private val decode: (JsonElement) -> T?,
    private val encode: (T) -> JsonElement,
) : Preference<T> {

    override fun key(): String = key

    override fun get(): T = store.read(key, defaultValue, decode)

    override fun set(value: T) = store.write(key, encode(value))

    override fun isSet(): Boolean = store.contains(key)

    override fun delete() = store.remove(key)

    override fun defaultValue(): T = defaultValue

    override fun changes(): Flow<T> = keyFlow
        .filter { it == key || it == null }
        .onStart { emit("ignition") }
        .map { get() }
        .conflate()

    override fun stateIn(scope: CoroutineScope): StateFlow<T> =
        changes().stateIn(scope, SharingStarted.Eagerly, get())
}
