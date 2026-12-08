package tv.jellyvault.app.services

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Opens once the home page is worth showing: its first rows loaded and their posters in the image cache.
 * The launch intro stays on screen until then, so the app appears filled instead of popping in row by row
 */
@Singleton
class StartupGate
    @Inject
    constructor() {
        private val _open = MutableStateFlow(false)
        val open: StateFlow<Boolean> = _open

        private val _fromSnapshot = MutableStateFlow(false)

        /** The home opened on the last launch's snapshot: filled already, the intro does not have to play out */
        val fromSnapshot: StateFlow<Boolean> = _fromSnapshot

        fun open(fromSnapshot: Boolean = false) {
            if (fromSnapshot && !_open.value) _fromSnapshot.value = true
            _open.value = true
        }
    }
