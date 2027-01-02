package com.raf.capsuleos

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.raf.capsuleos.domain.model.CapsulePreferences
import com.raf.capsuleos.domain.repository.CapsuleSettingsRepository
import com.raf.capsuleos.presentation.common.CapsuleTheme
import com.raf.capsuleos.presentation.navigation.CAPSULE_EXTRA_START_ROUTE
import com.raf.capsuleos.presentation.navigation.CapsuleNavHost
import com.raf.capsuleos.presentation.navigation.CapsuleRoute
import com.raf.capsuleos.presentation.navigation.resolveStartCapsuleRoute
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

/**
 * Main AppCompat activity hosting [CapsuleNavHost], synced AppCompat per-app locales,
 * deep-link route handling, and reactive M3 Expressive / Dynamic Color theming.
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var settingsRepository: CapsuleSettingsRepository

    private val pendingStartRoute = MutableStateFlow<CapsuleRoute?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleNavigationIntent(intent)
        setContent {
            val preferences by settingsRepository.observePreferences()
                .collectAsStateWithLifecycle(initialValue = CapsulePreferences())
            val pendingRoute by pendingStartRoute.collectAsStateWithLifecycle()

            CapsuleTheme(
                appThemeMode = preferences.appThemeMode,
                useDynamicColor = preferences.useDynamicColor,
            ) {
                CapsuleNavHost(
                    pendingRoute = pendingRoute,
                    onConsumePendingRoute = { pendingStartRoute.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavigationIntent(intent)
    }

    private fun handleNavigationIntent(intent: Intent?) {
        val route = resolveStartCapsuleRoute(intent?.getStringExtra(CAPSULE_EXTRA_START_ROUTE))
        if (route != null) {
            pendingStartRoute.value = route
            intent?.removeExtra(CAPSULE_EXTRA_START_ROUTE)
        }
    }
}
