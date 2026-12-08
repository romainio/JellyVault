package tv.jellyvault.app.ui.main

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import tv.jellyvault.app.BuildConfig
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.data.model.HomeRowConfig
import tv.jellyvault.app.data.model.HomeRowViewOptions
import tv.jellyvault.app.services.hilt.IoCoroutineScope
import tv.jellyvault.app.ui.util.StringProvider
import tv.jellyvault.app.util.HomeRowLoadingState
import tv.jellyvault.app.util.JvStartup
import tv.jellyvault.app.util.requestSerializersModule
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The home as it was last built, kept on disk so the next launch shows it at once (images come from Coil's disk cache)
 * while the rows are fetched again behind it. One file per server and user.
 */
@Serializable
data class HomeSnapshot(
    val format: Int = FORMAT,
    /** The app build that wrote it: string resource ids in the titles only hold for that build */
    val appBuild: String,
    val serverId: String,
    val userId: String,
    /** TMDB language of the catalog titles and overviews: another interface language starts from a blank home */
    val language: String,
    val savedAt: Long,
    val rows: List<HomeSnapshotRow>,
) {
    companion object {
        /** Raised when the stored shape changes: an older file is then ignored */
        const val FORMAT = 1
    }
}

/**
 * One home row: [key] is the row's config, used to match it with the rows of the next load. [items] is null for a row
 * that had not loaded (shown as a placeholder until it does)
 */
@Serializable
data class HomeSnapshotRow(
    val key: HomeRowConfig,
    val title: StringProvider,
    val items: List<BaseItem>? = null,
    val viewOptions: HomeRowViewOptions = HomeRowViewOptions(),
    val rowType: HomeRowConfig? = null,
    val showViewMore: Boolean = true,
)

/** Cards kept per row: the first screen and a little more. The fresh rows bring the rest a moment later */
internal const val SNAPSHOT_ITEMS_PER_ROW = 24

/** Older than this, the snapshot would show a home too far from today's */
internal val SNAPSHOT_MAX_AGE_MS = TimeUnit.DAYS.toMillis(7)

/**
 * The rows on screen as snapshot rows; loaded rows keep their first [maxItems] cards
 */
internal fun snapshotRows(
    keys: List<HomeRowConfig>,
    rows: List<HomeRowLoadingState>,
    maxItems: Int = SNAPSHOT_ITEMS_PER_ROW,
): List<HomeSnapshotRow> =
    rows.zip(keys) { row, key ->
        when (row) {
            is HomeRowLoadingState.Success -> {
                HomeSnapshotRow(
                    key = key,
                    title = row.title,
                    items = row.items.filterNotNull().take(maxItems),
                    viewOptions = row.viewOptions,
                    rowType = row.rowType,
                    showViewMore = row.showViewMore,
                )
            }

            else -> {
                HomeSnapshotRow(key = key, title = row.title)
            }
        }
    }

/** The snapshot's rows as home rows: loaded rows ready to show, the others as placeholders */
internal fun HomeSnapshot.homeRows(): List<HomeRowLoadingState> =
    rows.map { row ->
        val items = row.items
        if (items == null) {
            HomeRowLoadingState.Pending(row.title)
        } else {
            HomeRowLoadingState.Success(row.title, items, row.viewOptions, row.rowType, row.showViewMore)
        }
    }

/**
 * Reads and writes the snapshot files; no Android here, so the rules are unit tested
 */
class HomeSnapshotFiles(
    private val dir: File,
    private val appBuild: () -> String,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val json =
        Json {
            // As the back stack in MainActivity: Destination has a "type" property of its own
            classDiscriminator = "_type"
            serializersModule = requestSerializersModule
            ignoreUnknownKeys = true
            explicitNulls = false
        }

    private fun file(
        serverId: UUID,
        userId: UUID,
    ) = File(dir, "${serverId}_$userId.json")

    /**
     * The snapshot of this server and user, or null when there is none or it no longer fits: written by another app
     * build or format, for someone else, or older than [maxAgeMs]
     */
    fun read(
        serverId: UUID,
        userId: UUID,
        maxAgeMs: Long = SNAPSHOT_MAX_AGE_MS,
    ): HomeSnapshot? {
        val file = file(serverId, userId)
        if (!file.exists()) return null
        val snapshot =
            try {
                json.decodeFromString(HomeSnapshot.serializer(), file.readText())
            } catch (e: Exception) {
                Timber.w(e, "Unreadable home snapshot")
                file.delete()
                return null
            }
        val age = now() - snapshot.savedAt
        val usable =
            snapshot.format == HomeSnapshot.FORMAT &&
                snapshot.appBuild == appBuild() &&
                snapshot.serverId == serverId.toString() &&
                snapshot.userId == userId.toString() &&
                age in 0..maxAgeMs
        if (!usable) {
            file.delete()
            return null
        }
        return snapshot
    }

    fun write(snapshot: HomeSnapshot) {
        dir.mkdirs()
        val target = file(UUID.fromString(snapshot.serverId), UUID.fromString(snapshot.userId))
        val tmp = File(target.path + ".tmp")
        tmp.writeText(json.encodeToString(HomeSnapshot.serializer(), snapshot))
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
    }

    fun snapshot(
        serverId: UUID,
        userId: UUID,
        language: String,
        rows: List<HomeSnapshotRow>,
    ) = HomeSnapshot(
        appBuild = appBuild(),
        serverId = serverId.toString(),
        userId = userId.toString(),
        language = language,
        savedAt = now(),
        rows = rows,
    )
}

/**
 * The last home of each user, read as soon as the app knows who signs in (in parallel with the session restore) so
 * the home has it the moment it opens
 */
@Singleton
class HomeSnapshotStore
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        @param:IoCoroutineScope private val scope: CoroutineScope,
    ) {
        internal var files =
            HomeSnapshotFiles(File(context.filesDir, "home_snapshot"), appBuild = { appBuild })

        /** Version and install time: a reinstall of the same version renumbers the string resources too */
        private val appBuild: String by lazy {
            val installed =
                try {
                    context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
                } catch (e: Exception) {
                    0L
                }
            "${BuildConfig.VERSION_CODE}-$installed"
        }

        @Volatile
        private var loading: Pair<Pair<UUID, UUID>, Deferred<HomeSnapshot?>>? = null

        /** Start reading the snapshot of this server and user, if not already */
        fun preload(
            serverId: UUID,
            userId: UUID,
        ): Deferred<HomeSnapshot?> {
            val key = serverId to userId
            synchronized(this) {
                loading?.takeIf { it.first == key }?.let { return it.second }
                val read =
                    scope.async {
                        JvStartup.trace("home.snapshotRead") {
                            try {
                                files.read(serverId, userId)
                            } catch (e: Exception) {
                                Timber.w(e, "Could not read the home snapshot")
                                null
                            }
                        }
                    }
                loading = key to read
                return read
            }
        }

        suspend fun load(
            serverId: UUID,
            userId: UUID,
        ): HomeSnapshot? = preload(serverId, userId).await()

        /** Keep this home for the next launch, written in the background */
        fun save(
            serverId: UUID,
            userId: UUID,
            language: String,
            rows: List<HomeSnapshotRow>,
        ) {
            if (rows.none { it.items?.isNotEmpty() == true }) return
            val snapshot = files.snapshot(serverId, userId, language, rows)
            // A home opened again in this process (profile switched back) starts from this one, not the launch's
            synchronized(this) { loading = (serverId to userId) to CompletableDeferred(snapshot) }
            scope.launch {
                try {
                    files.write(snapshot)
                } catch (e: Exception) {
                    Timber.w(e, "Could not save the home snapshot")
                }
            }
        }
    }
