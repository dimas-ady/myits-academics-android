package id.its.mia.core.network

import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionStatusInterceptor @Inject constructor(
    private val coordinator: SessionCoordinator,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        when {
            response.code == 401 -> coordinator.markExpired()
            response.isRedirect -> {
                val location = response.header("Location").orEmpty().lowercase()
                if (location.contains("my.its.ac.id") || location.contains("/signin") || location.contains("/login")) {
                    coordinator.markExpired()
                }
            }
            // Intentionally do NOT mark session expired on HTTP 403.
            // Restricted student endpoints return JSON 403 ({code:403, data:{error, request_id}}).
        }
        return response
    }
}
