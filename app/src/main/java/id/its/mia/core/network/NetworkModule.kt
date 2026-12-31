package id.its.mia.core.network

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import id.its.mia.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val BASE_URL = "https://mia.its.ac.id/"

    @Provides
    @Singleton
    fun provideJson(): Json = MiaJson

    @Provides
    @Singleton
    fun provideCookieStorage(
        @ApplicationContext context: Context,
    ): CookieStorage = EncryptedCookieStore(context)

    @Provides
    @Singleton
    fun provideOkHttpClient(
        cookieJar: MiaCookieJar,
        headerInterceptor: MiaHeaderInterceptor,
        sessionStatusInterceptor: SessionStatusInterceptor,
    ): OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .followRedirects(false)
        .addInterceptor(headerInterceptor)
        .addInterceptor(sessionStatusInterceptor)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                        redactHeader("Cookie")
                        redactHeader("Set-Cookie")
                        redactHeader("X-CSRF-TOKEN")
                    },
                )
            }
        }
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(
        okHttpClient: OkHttpClient,
        json: Json,
    ): Retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun provideMiaApiService(retrofit: Retrofit): MiaApiService =
        retrofit.create(MiaApiService::class.java)
}
