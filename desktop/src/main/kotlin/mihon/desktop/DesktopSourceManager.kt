package mihon.desktop

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.source.service.SourceManager

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class DesktopSourceManager : SourceManager {
    private val _sources = MutableStateFlow<List<Source>>(emptyList())
    override val sources: Flow<List<Source>> = _sources.asStateFlow()

    fun setLoadedSources(loaded: List<Source>) {
        _sources.value = loaded.distinctBy { it.id }.sortedBy { it.name.lowercase() }
    }

    override suspend fun get(sourceKey: Long): Source? = _sources.value.firstOrNull { it.id == sourceKey }

    override suspend fun getOrStub(sourceKey: Long): Source = get(sourceKey) ?: StubSource(
        id = sourceKey,
        lang = "",
        name = sourceKey.toString(),
    )

    override suspend fun getAll(): List<Source> = _sources.value

    override suspend fun getOnlineSources(): List<HttpSource> = _sources.value.filterIsInstance<HttpSource>()

    override suspend fun getStubSources(): List<StubSource> = emptyList()
}
