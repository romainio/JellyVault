package tv.jellyvault.app.ui.preferences.external

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.external.ApiKeyStore
import tv.jellyvault.app.catalog.external.KeyCheck
import tv.jellyvault.app.catalog.external.MdbListKeyStore
import tv.jellyvault.app.catalog.external.TraktKeyStore
import tv.jellyvault.app.catalog.mdblist.MdbListClient
import tv.jellyvault.app.catalog.trakt.TraktClient
import tv.jellyvault.app.ui.preferences.arr.maskApiKey
import tv.jellyvault.app.util.JvDispatchers
import javax.inject.Inject

/** The optional sources whose key is entered in Settings › Catalog */
enum class ExternalSource(
    @param:StringRes val title: Int,
    @param:StringRes val explain: Int,
) {
    TRAKT(R.string.trakt_key, R.string.trakt_key_explain),
    MDBLIST(R.string.mdblist_key, R.string.mdblist_key_explain),
}

enum class KeyStatus {
    /** No key: the source is off */
    NONE,
    CHECKING,
    CONNECTED,
    REJECTED,
    UNREACHABLE,

    /** What was typed cannot be a key: not saved */
    MALFORMED,
}

data class ExternalKeyState(
    /** The saved key, masked; null when none */
    val maskedKey: String? = null,
    val status: KeyStatus = KeyStatus.NONE,
)

/**
 * One source's key: saving it checks it at once with a cheap call, so the user sees "Connected" or what is wrong
 */
class ExternalKeyController(
    private val store: ApiKeyStore,
    private val check: suspend (String) -> KeyCheck,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(ExternalKeyState())
    val state: StateFlow<ExternalKeyState> = _state.asStateFlow()

    /** Shows the saved key and checks it again, as the service may have revoked it since */
    fun start() =
        scope.launch(JvDispatchers.IO) {
            val key = store.key()
            if (key.isBlank()) {
                _state.value = ExternalKeyState()
            } else {
                verify(key)
            }
        }

    /** An empty value removes the key; a mistyped one is refused and the saved key kept */
    fun save(value: String) =
        scope.launch(JvDispatchers.IO) {
            val key = value.trim()
            when {
                key.isEmpty() -> {
                    store.save("")
                    _state.value = ExternalKeyState()
                }

                !ApiKeyStore.looksValid(key) -> {
                    _state.update { it.copy(status = KeyStatus.MALFORMED) }
                }

                else -> {
                    store.save(key)
                    verify(key)
                }
            }
        }

    fun remove() = save("")

    private suspend fun verify(key: String) {
        _state.value = ExternalKeyState(maskApiKey(key), KeyStatus.CHECKING)
        val status =
            when (check(key)) {
                KeyCheck.OK -> KeyStatus.CONNECTED
                KeyCheck.REJECTED -> KeyStatus.REJECTED
                KeyCheck.UNREACHABLE -> KeyStatus.UNREACHABLE
            }
        // The key may have been removed while the check ran
        _state.update { if (it.maskedKey == maskApiKey(key)) it.copy(status = status) else it }
    }
}

@HiltViewModel
class ExternalKeysViewModel
    @Inject
    constructor(
        traktKeys: TraktKeyStore,
        mdbListKeys: MdbListKeyStore,
        trakt: TraktClient,
        mdbList: MdbListClient,
    ) : ViewModel() {
        private val controllers =
            mapOf(
                ExternalSource.TRAKT to ExternalKeyController(traktKeys, trakt::check, viewModelScope),
                ExternalSource.MDBLIST to ExternalKeyController(mdbListKeys, mdbList::check, viewModelScope),
            )

        init {
            controllers.values.forEach { it.start() }
        }

        fun state(source: ExternalSource): StateFlow<ExternalKeyState> = controllers.getValue(source).state

        fun save(
            source: ExternalSource,
            value: String,
        ) {
            controllers.getValue(source).save(value)
        }

        fun remove(source: ExternalSource) {
            controllers.getValue(source).remove()
        }
    }
