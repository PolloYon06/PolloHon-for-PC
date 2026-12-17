package tachiyomi.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.runBlocking
import mihon.data.database.DatabaseRepositoryImpl
import tachiyomi.core.common.storage.FolderProvider
import java.io.File
import java.util.Properties

@ContributesTo(AppScope::class)
@BindingContainer
object DatabaseBindings {

    @Provides
    @SingleIn(AppScope::class)
    fun providesSqlDriver(
        folderProvider: FolderProvider,
        databaseRepository: DatabaseRepositoryImpl,
    ): SqlDriver {
        val dbFile = File(folderProvider.directory().apply { mkdirs() }, "tachiyomi.db")
        val properties = Properties().apply {
            put("foreign_keys", "true")
            put("journal_mode", "WAL")
            put("busy_timeout", "3000")
        }
        val driver = JdbcSqliteDriver(
            url = "jdbc:sqlite:${dbFile.absolutePath}",
            properties = properties,
        )

        runBlocking {
            val currentVersion = driver.executeQuery(
                identifier = null,
                sql = "PRAGMA user_version",
                mapper = { cursor ->
                    QueryResult.Value(if (cursor.next().value) cursor.getLong(0) ?: 0L else 0L)
                },
                parameters = 0,
            ).await()

            val targetVersion = Database.Schema.version
            if (currentVersion == 0L) {
                Database.Schema.create(driver).await()
                driver.execute(null, "PRAGMA user_version = $targetVersion", 0).await()
            } else if (currentVersion < targetVersion) {
                databaseRepository.isMigrating.value = true
                try {
                    Database.Schema.migrate(driver, currentVersion, targetVersion).await()
                    driver.execute(null, "PRAGMA user_version = $targetVersion", 0).await()
                } finally {
                    databaseRepository.isMigrating.value = false
                }
            }
        }

        return driver
    }
}
