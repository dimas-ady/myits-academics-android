package id.its.mia.feature.profile

import id.its.mia.core.database.dao.CutiDao
import id.its.mia.core.database.dao.ProfileDao
import id.its.mia.core.database.dao.SyncMetadataDao
import id.its.mia.core.database.entity.BiodataEntity
import id.its.mia.core.database.entity.CutiHistoryEntity
import id.its.mia.core.database.entity.StudentProfileEntity
import id.its.mia.core.database.entity.SyncMetadataEntity
import id.its.mia.core.network.ApiEnvelope
import id.its.mia.core.network.MiaApiService
import id.its.mia.core.network.PaginationLinks
import id.its.mia.core.network.PaginationMeta
import id.its.mia.core.network.dto.AuthUserDto
import id.its.mia.core.network.dto.BiodataDto
import id.its.mia.core.network.dto.ClassDetailDto
import id.its.mia.core.network.dto.ClassMeetingDto
import id.its.mia.core.network.dto.CutiHistoryItemDto
import id.its.mia.core.network.dto.KeaktifanDto
import id.its.mia.core.network.dto.PresensiDashboardDto
import id.its.mia.core.network.dto.SemesterDto
import id.its.mia.core.network.dto.StudyInfoDto
import id.its.mia.core.network.dto.TranscriptResponseDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private class ProfileFakeDao : ProfileDao {
    private val profile = MutableStateFlow<StudentProfileEntity?>(null)
    private val biodata = MutableStateFlow<BiodataEntity?>(null)
    override fun observeProfile(): Flow<StudentProfileEntity?> = profile
    override suspend fun getProfileOnce(): StudentProfileEntity? = profile.value
    override suspend fun upsertProfile(profile: StudentProfileEntity) { this.profile.value = profile }
    override fun observeBiodata(): Flow<BiodataEntity?> = biodata
    override suspend fun upsertBiodata(biodata: BiodataEntity) { this.biodata.value = biodata }
}

private class FakeCutiDao : CutiDao {
    private val items = MutableStateFlow<List<CutiHistoryEntity>>(emptyList())
    override fun observeAll(): Flow<List<CutiHistoryEntity>> = items
    override suspend fun upsertAll(items: List<CutiHistoryEntity>) {
        val current = this.items.value.associateBy { it.id }.toMutableMap()
        items.forEach { current[it.id] = it }
        this.items.value = current.values.toList()
    }
    override suspend fun deleteAll() { items.value = emptyList() }
}

private class ProfileFakeSyncDao : SyncMetadataDao {
    private val map = MutableStateFlow<Map<String, SyncMetadataEntity>>(emptyMap())
    override fun observe(featureKey: String): Flow<SyncMetadataEntity?> = map.map { it[featureKey] }
    override suspend fun get(featureKey: String): SyncMetadataEntity? = map.value[featureKey]
    override suspend fun upsert(metadata: SyncMetadataEntity) {
        map.value = map.value + (metadata.featureKey to metadata)
    }
}

private class ProfileFakeApiService : MiaApiService {
    override suspend fun getAuthUser(): ApiEnvelope<AuthUserDto> = error("unused")
    override suspend fun getSemesters(): ApiEnvelope<List<SemesterDto>> = error("unused")
    override suspend fun getLatestStudyInfo(): ApiEnvelope<StudyInfoDto> = error("unused")
    override suspend fun getBiodataKementerian(): ApiEnvelope<BiodataDto> = error("unused")
    override suspend fun getDaftarNilai(): ApiEnvelope<TranscriptResponseDto> = error("unused")
    override suspend fun getTranscriptMatkul(): ApiEnvelope<TranscriptResponseDto> = error("unused")
    override suspend fun getPresensiDashboard(): ApiEnvelope<PresensiDashboardDto> = error("unused")
    override suspend fun getClassDetail(idKelas: String): ApiEnvelope<ClassDetailDto> = error("unused")
    override suspend fun getClassMeetings(idKelas: String): ApiEnvelope<List<ClassMeetingDto>> = error("unused")
    override suspend fun getKeaktifanMahasiswa(): ApiEnvelope<KeaktifanDto> = error("unused")
    override suspend fun getCutiHistory(url: String): ApiEnvelope<List<CutiHistoryItemDto>> =
        if (url.contains("page=2")) {
            ApiEnvelope(
                data = listOf(CutiHistoryItemDto(id = "c2", semester = "20242", status = "Disetujui")),
                links = PaginationLinks(next = ""),
                meta = PaginationMeta(total = 2),
            )
        } else {
            ApiEnvelope(
                data = listOf(CutiHistoryItemDto(id = "c1", semester = "20241", status = "Selesai")),
                links = PaginationLinks(next = "https://mia.its.ac.id/api/cuti/riwayat?page=2"),
                meta = PaginationMeta(total = 2),
            )
        }
}

class ProfileRepositoryTest {

    @Test
    fun syncCutiHistory_followsLinksNextPaginationAndAppendsItems() = runTest {
        val cutiDao = FakeCutiDao()
        val repo = ProfileRepository(
            apiService = ProfileFakeApiService(),
            profileDao = ProfileFakeDao(),
            cutiDao = cutiDao,
            syncMetadataDao = ProfileFakeSyncDao(),
        )

        val next1 = repo.syncCutiHistory(null).getOrThrow()
        assertEquals("https://mia.its.ac.id/api/cuti/riwayat?page=2", next1)
        assertEquals(1, cutiDao.observeAll().first().size)

        val next2 = repo.syncCutiHistory(next1).getOrThrow()
        assertNull(next2)
        assertEquals(2, cutiDao.observeAll().first().size)
    }
}
