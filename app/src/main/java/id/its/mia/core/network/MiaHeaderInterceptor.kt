package id.its.mia.core.network

import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MiaHeaderInterceptor @Inject constructor() : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val builder = original.newBuilder()
        if (original.header("Accept") == null) {
            builder.header("Accept", "application/json")
        }
        if (original.header("Referer") == null) {
            builder.header("Referer", "https://mia.its.ac.id/")
        }
        return chain.proceed(builder.build())
    }
}
