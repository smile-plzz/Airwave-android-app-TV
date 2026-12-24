package io.github.smileplzz.airwave

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.smileplzz.airwave.core.ui.AirwaveTheme
import io.github.smileplzz.airwave.domain.repository.CatalogueRepository
import io.github.smileplzz.airwave.domain.repository.CatalogueState
import io.github.smileplzz.airwave.domain.usecase.ObserveLibrary
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What to show first. */
data class Launch(val resumeChannelId: String?)

@HiltViewModel
class MainViewModel @Inject constructor(
    observeLibrary: ObserveLibrary,
    private val catalogue: CatalogueRepository,
) : ViewModel() {
    private val _launch = MutableStateFlow<Launch?>(null)

    /** Null until the cached catalogue has been read, which the splash screen covers. */
    val launch = _launch.asStateFlow()

    init {
        catalogue.refreshIfStale()
        viewModelScope.launch {
            val library = observeLibrary().first { it.catalogueState != CatalogueState.Loading }
            _launch.value = Launch(library.history.firstOrNull()?.id?.takeIf { library.settings.resumeOnLaunch })
        }
    }

    fun onForeground() = catalogue.refreshIfStale()
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { viewModel.launch.value == null }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent { AirwaveTheme { AirwaveRoot(viewModel) } }
    }

    override fun onRestart() {
        super.onRestart()
        viewModel.onForeground()
    }
}
