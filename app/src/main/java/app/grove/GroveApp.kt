package app.grove

import android.app.Application
import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

@HiltAndroidApp class GroveApp : Application()

@Module @InstallIn(SingletonComponent::class)
object DataModule {
    @Provides fun sessions(@ApplicationContext c: Context): SessionDao = Db.get(c).sessions()
}
