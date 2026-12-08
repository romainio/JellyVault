package tv.jellyvault.app.services.hilt

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import tv.jellyvault.app.catalog.external.ExternalLists
import tv.jellyvault.app.catalog.external.ExternalSources
import tv.jellyvault.app.catalog.external.MdbListKeyStore
import tv.jellyvault.app.catalog.external.TraktKeyStore
import tv.jellyvault.app.catalog.mdblist.ExternalRatings
import tv.jellyvault.app.catalog.mdblist.MdbListClient
import tv.jellyvault.app.catalog.mdblist.MdbListRatings
import java.io.File
import javax.inject.Singleton

/**
 * The optional recommendation sources (Trakt, MDBList): off until the user enters a key in Settings › Catalog
 */
@Module
@InstallIn(SingletonComponent::class)
object ExternalSourcesModule {
    @Provides
    @Singleton
    fun traktKeyStore(
        @ApplicationContext context: Context,
    ): TraktKeyStore = TraktKeyStore(File(context.noBackupFilesDir, TRAKT_KEY_FILE))

    @Provides
    @Singleton
    fun mdbListKeyStore(
        @ApplicationContext context: Context,
    ): MdbListKeyStore = MdbListKeyStore(File(context.noBackupFilesDir, MDBLIST_KEY_FILE))

    @Provides
    @Singleton
    fun mdbListRatings(
        @ApplicationContext context: Context,
        client: MdbListClient,
    ): MdbListRatings = MdbListRatings(client, File(File(context.filesDir, EXTERNAL_DIR), RATINGS_FILE))

    @Provides
    fun externalRatings(ratings: MdbListRatings): ExternalRatings = ratings

    /** Key files in no-backup storage, like the TMDB key: they never leave the device */
    const val TRAKT_KEY_FILE = "trakt_key"
    const val MDBLIST_KEY_FILE = "mdblist_key"
    const val EXTERNAL_DIR = "external"
    const val RATINGS_FILE = "mdblist_ratings.json"
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ExternalSourcesBindingsModule {
    @Binds
    abstract fun externalSources(impl: ExternalLists): ExternalSources
}
