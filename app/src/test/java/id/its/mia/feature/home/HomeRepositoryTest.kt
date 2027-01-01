package id.its.mia.feature.home

import id.its.mia.core.database.dao.AttendanceDao
import id.its.mia.core.database.dao.ProfileDao
import id.its.mia.core.database.dao.SemesterDao
import id.its.mia.core.database.dao.SyncMetadataDao
import id.its.mia.core.database.entity.ActiveClassEntity
import id.its.mia.core.database.entity.BiodataEntity
import id.its.mia.core.database.entity.ClassMeetingEntity
import id.its.mia.core.database.entity.SemesterRefEntity
import id.its.mia.core.database.entity.StudentProfileEntity
import id.its.mia.core.database.entity.SyncMetadataEntity
import id.its.mia.core.network.ApiEnvelope
import id.its.mia.core.network.MiaApiService
import id.its.mia.core.network.dto.ActiveClassDto
import id.its.mia.core.network.dto.AuthUserDto
import id.its.mia.core.network.dto.BiodataDto
import id.its.mia.core.network.dto.ClassDetailDto
import id.its.mia.core.network.dto.ClassMeetingDto
import id.its.mia.core.network.dto.CutiHistoryItemDto
import id.its.mia.core.network.dto.JadwalKuliahDto
import id.its.mia.core.network.dto.KeaktifanDto
import id.its.mia.core.network.dto.KeaktifanMahasiswaDto
import id.its.mia.core.network.dto.KeaktifanSemesterDto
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class HomeFakeProfileDao : ProfileDao {
    val profile = MutableStateFlow<StudentProfileEntity?>(null)
    val biodata = MutableStateFlow<BiodataEntity?>(null)
    override fun observeProfile(): Flow<StudentProfileEntity?> = profile
    override suspend fun getProfileOnce(): StudentProfileEntity? = profile.value
    override suspend fun upsertProfile(profile: StudentProfileEntity) { this.profile.value = profile }
    override fun observeBiodata(): Flow<BiodataEntity?> = biodata
    override suspend fun upsertBiodata(biodata: BiodataEntity) { this.biodata.value = biodata }
}

private class HomeFakeSemesterDao : SemesterDao {
    val items = MutableStateFlow<List<SemesterRefEntity>>(emptyList())
    override fun observeAll(): Flow<List<SemesterRefEntity>> = items
    override suspend fun getAllOnce(): List<SemesterRefEntity> = items.value
    override suspend fun upsertAll(semesters: List<SemesterRefEntity>) { items.value = semesters }
}

private class HomeFakeAttendanceDao : AttendanceDao {
    val classes = MutableStateFlow<List<ActiveClassEntity>>(emptyList())
    val meetings = MutableStateFlow<List<ClassMeetingEntity>>(emptyList())
    override fun observeClasses(): Flow<List<ActiveClassEntity>> = classes
    override fun observeClass(idKelas: String): Flow<ActiveClassEntity?> = classes.map { l -> l.firstOrNull { it.idKelas == idKelas } }
    override suspend fun getClassOnce(idKelas: String): ActiveClassEntity? = classes.value.firstOrNull { it.idKelas == idKelas }
    override suspend fun upsertClasses(classes: List<ActiveClassEntity>) { this.classes.value = classes }
    override suspend fun upsertClass(activeClass: ActiveClassEntity) {
        val current = classes.value.toMutableList()
        current.removeAll { it.idKelas == activeClass.idKelas }
        current.add(activeClass)
        classes.value = current
    }
    override suspend fun deleteAllClasses() { classes.value = emptyList() }
    override fun observeMeetings(idKelas: String): Flow<List<ClassMeetingEntity>> = meetings.map { l -> l.filter { it.idKelas == idKelas } }
    override suspend fun upsertMeetings(meetings: List<ClassMeetingEntity>) { this.meetings.value = meetings }
    override suspend fun deleteMeetingsForClass(idKelas: String) { meetings.value = meetings.value.filterNot { it.idKelas == idKelas } }
}

private class HomeFakeSyncMetadataDao : SyncMetadataDao {
    val map = MutableStateFlow<Map<String, SyncMetadataEntity>>(emptyMap())
    override fun observe(featureKey: String): Flow<SyncMetadataEntity?> = map.map { it[featureKey] }
    override suspend fun get(featureKey: String): SyncMetadataEntity? = map.value[featureKey]
    override suspend fun upsert(metadata: SyncMetadataEntity) {
        map.value = map.value + (metadata.featureKey to metadata)
    }
}

private class HomeFakeApiService : MiaApiService {
    override suspend fun getAuthUser(): ApiEnvelope<AuthUserDto> = error("unused")
    override suspend fun getSemesters(): ApiEnvelope<List<SemesterDto>> = ApiEnvelope(
        data = listOf(SemesterDto(id = "20261", nama = "Gasal 2026/2027", isAktif = true)),
    )
    override suspend fun getLatestStudyInfo(): ApiEnvelope<StudyInfoDto> = ApiEnvelope(
        data = StudyInfoDto(status = "Aktif", sksTempuh = 120, sksLulus = 120, ipk = 3.82, namaDosenWali = "Dr. Andi"),
    )
    override suspend fun getBiodataKementerian(): ApiEnvelope<BiodataDto> = error("unused")
    override suspend fun getDaftarNilai(): ApiEnvelope<TranscriptResponseDto> = error("unused")
    override suspend fun getTranscriptMatkul(): ApiEnvelope<TranscriptResponseDto> = error("unused")
    override suspend fun getPresensiDashboard(): ApiEnvelope<PresensiDashboardDto> = ApiEnvelope(
        data = PresensiDashboardDto(
            mingguKe = 6,
            kuliah = listOf(
                ActiveClassDto(
                    idKelas = "k-1",
                    kodeMk = "EF234101",
                    namaMk = "Rekayasa Perangkat Lunak",
                    namaKelas = "A",
                    jadwalKuliah = listOf(JadwalKuliahDto(hari = "Senin", jamMulai = "08:00", jamSelesai = "09:50", ruangan = "IF-101")),
                ),
            ),
        ),
    )
    override suspend fun getClassDetail(idKelas: String): ApiEnvelope<ClassDetailDto> = error("unused")
    override suspend fun getClassMeetings(idKelas: String): ApiEnvelope<List<ClassMeetingDto>> = error("unused")
    override suspend fun getKeaktifanMahasiswa(): ApiEnvelope<KeaktifanDto> = ApiEnvelope(
        data = KeaktifanDto(
            semester = KeaktifanSemesterDto(idSmt = "20261", nama = "Gasal 2026/2027"),
            mahasiswa = KeaktifanMahasiswaDto(
                nrp = "5025211001",
                nama = "Budi Santoso",
                jurusan = kotlinx.serialization.json.JsonPrimitive("Informatika"),
                fakultas = kotlinx.serialization.json.JsonPrimitive("FTEIC"),
                dosenWali = kotlinx.serialization.json.JsonPrimitive("Dr. Andi"),
            ),
            smtTempuh = 7,
            sksTempuh = 120,
            sksLulus = 120,
            ipk = 3.82,
            statusAktif = kotlinx.serialization.json.JsonPrimitive("Aktif"),
        ),
    )
    override suspend fun getCutiHistory(url: String): ApiEnvelope<List<CutiHistoryItemDto>> = error("unused")
}

class HomeRepositoryTest {

    @Test
    fun syncHome_fetches4EndpointsInParallel_andPersistsToRoom() = runTest {
        val profileDao = HomeFakeProfileDao()
        val semesterDao = HomeFakeSemesterDao()
        val attendanceDao = HomeFakeAttendanceDao()
        val syncDao = HomeFakeSyncMetadataDao()

        val repo = HomeRepository(
            apiService = HomeFakeApiService(),
            profileDao = profileDao,
            semesterDao = semesterDao,
            attendanceDao = attendanceDao,
            syncMetadataDao = syncDao,
        )

        val result = repo.syncHome()
        assertTrue(result.isSuccess)

        val profile = profileDao.observeProfile().first()
        assertNotNull(profile)
        assertEquals(3.82, profile!!.ipk!!, 0.0001)
        assertEquals(6, profile.mingguKe)
        assertEquals(1, semesterDao.getAllOnce().size)
        assertEquals(1, attendanceDao.observeClasses().first().size)
        assertNotNull(syncDao.get("home"))
    }
}
