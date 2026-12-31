package id.its.mia.feature.auth

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {

    @Binds
    @Singleton
    abstract fun bindWebViewCookieBridge(
        impl: AndroidWebViewCookieBridge,
    ): WebViewCookieBridge

    @Binds
    @Singleton
    abstract fun bindDatabaseWiper(
        impl: RoomDatabaseWiper,
    ): DatabaseWiper
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TempWorkCancellerModule {
    @Binds
    @Singleton
    abstract fun bindWorkCanceller(
        impl: NoOpWorkCanceller,
    ): WorkCanceller
}
