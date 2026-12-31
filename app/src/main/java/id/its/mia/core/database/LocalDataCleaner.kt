package id.its.mia.core.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalDataCleaner @Inject constructor(
    private val database: MiaDatabase,
) {
    suspend fun clearAll() = withContext(Dispatchers.IO) {
        database.clearAllTables()
    }
}
