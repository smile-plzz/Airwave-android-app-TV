package io.github.smileplzz.airwave.feature.settings

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.smileplzz.airwave.BuildConfig
import io.github.smileplzz.airwave.core.preferences.AppPreferences
import io.github.smileplzz.airwave.core.preferences.MaxQuality
import io.github.smileplzz.airwave.core.preferences.Settings
import io.github.smileplzz.airwave.core.ui.AirwaveColors
import io.github.smileplzz.airwave.core.ui.AirwaveType
import io.github.smileplzz.airwave.core.ui.Default
import io.github.smileplzz.airwave.core.ui.FocusSurface
import io.github.smileplzz.airwave.core.ui.Label
import io.github.smileplzz.airwave.core.ui.MutedLabel
import io.github.smileplzz.airwave.core.ui.OptionPanel
import io.github.smileplzz.airwave.core.ui.PanelOption
import io.github.smileplzz.airwave.core.ui.SafeArea
import io.github.smileplzz.airwave.core.ui.SidePanel
import io.github.smileplzz.airwave.core.ui.ActionButton
import io.github.smileplzz.airwave.core.ui.FocusMemory
import io.github.smileplzz.airwave.core.ui.rememberFocusMemory
import io.github.smileplzz.airwave.core.ui.remembersFocus
import io.github.smileplzz.airwave.domain.model.Facet
import io.github.smileplzz.airwave.domain.repository.CatalogueRepository
import io.github.smileplzz.airwave.domain.repository.LibraryRepository
import io.github.smileplzz.airwave.domain.repository.RefreshFailure
import io.github.smileplzz.airwave.domain.repository.RefreshStatus
import io.github.smileplzz.airwave.domain.usecase.ObserveLibrary
import io.github.smileplzz.airwave.feature.actions.QrCode
import io.github.smileplzz.airwave.feature.categories.channelCount
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    observeLibrary: ObserveLibrary,
    private val catalogue: CatalogueRepository,
    private val library: LibraryRepository,
    private val preferences: AppPreferences,
) : ViewModel() {
    val state = observeLibrary().flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val refresh = catalogue.refreshStatus

    fun update(transform: (Settings) -> Settings) {
        viewModelScope.launch { preferences.update(transform) }
    }

    fun refreshNow() = catalogue.requestRefresh()

    fun clearHistory() {
        viewModelScope.launch { library.clearHistory() }
    }
}

private enum class Picker { COUNTRY, LANGUAGE, QUALITY, ABOUT }

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val refresh by viewModel.refresh.collectAsStateWithLifecycle()
    val library = state ?: return
    val settings = library.settings
    val catalogue = library.catalogue
    val memory = rememberFocusMemory()
    memory.Default("refresh") { true }
    var picker by remember { mutableStateOf<Picker?>(null) }

    @Composable
    fun Setting(key: String, title: String, detail: String, value: String, onClick: () -> Unit) {
        FocusSurface(onClick, Modifier.width(720.dp).remembersFocus(memory, key), focusedScale = 1.01f) {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Label(title, style = AirwaveType.Heading)
                    MutedLabel(detail, maxLines = 2)
                }
                Label(value)
            }
        }
    }

    fun LazyListScope.setting(key: String, title: String, detail: String, value: String, onClick: () -> Unit) =
        item(key = key) { Setting(key, title, detail, value, onClick) }

    fun LazyListScope.section(title: String) = item(key = "section/$title") {
        Label(title, Modifier.padding(top = 16.dp, bottom = 4.dp), AirwaveType.Heading, AirwaveColors.TextMuted)
    }

    fun onOff(value: Boolean) = if (value) "On" else "Off"

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SafeArea.RailWidth + 24.dp, end = SafeArea.Horizontal, top = SafeArea.Vertical, bottom = SafeArea.Vertical,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "title") { Label("Settings", style = AirwaveType.Title) }

        section("Channel list")
        setting(
            "refresh", "Update channel list",
            detail = when (val status = refresh) {
                RefreshStatus.Running -> "Downloading"
                is RefreshStatus.Failed -> when (status.reason) {
                    RefreshFailure.NETWORK -> "Could not download the list. Your saved channels still work."
                    RefreshFailure.BAD_DATA -> "The downloaded list looked incomplete, so the saved one was kept."
                }
                RefreshStatus.Idle -> settings.lastRefreshAt
                    ?.let { "Updated ${DateUtils.getRelativeTimeSpanString(it).toString().lowercase()}" } ?: "Never updated"
            },
            value = channelCount(catalogue.channels.size),
            onClick = viewModel::refreshNow,
        )
        setting("auto", "Update automatically", "Once a day, without interrupting playback", onOff(settings.autoRefresh)) {
            viewModel.update { it.copy(autoRefresh = !it.autoRefresh) }
        }

        section("Home screen")
        setting("country", "Home country", "Gets its own row on Home", catalogue.countryName(settings.homeCountry)) {
            picker = Picker.COUNTRY
        }
        setting("language", "Home language", "Gets its own row on Home", catalogue.languageName(settings.homeLanguage)) {
            picker = Picker.LANGUAGE
        }
        setting(
            "unreliable", "Hide channels that keep failing",
            "Leaves them out of Home after three failures in a row. They stay in Live TV and Search.",
            onOff(settings.hideUnreliable),
        ) { viewModel.update { it.copy(hideUnreliable = !it.hideUnreliable) } }

        section("Playback")
        setting("quality", "Maximum quality", "Lower it if streams stutter on this TV", settings.maxQuality.label) {
            picker = Picker.QUALITY
        }
        setting(
            "feeds", "Try other feeds", "If a stream fails, switch to another feed of the same channel",
            onOff(settings.tryOtherFeeds),
        ) { viewModel.update { it.copy(tryOtherFeeds = !it.tryOtherFeeds) } }
        setting("resume", "Start with the last channel", "Opens straight into playback", onOff(settings.resumeOnLaunch)) {
            viewModel.update { it.copy(resumeOnLaunch = !it.resumeOnLaunch) }
        }

        section("Privacy")
        setting(
            "history", "Clear watch history", "History stays on this TV and is never sent anywhere",
            if (library.historyIds.isEmpty()) "Empty" else channelCount(library.historyIds.size),
            viewModel::clearHistory,
        )

        section("About")
        setting("about", "About Airwave", "Sources and copyright requests", BuildConfig.VERSION_NAME) {
            picker = Picker.ABOUT
        }
    }

    fun facetOptions(facets: List<Facet>) = facets.map { PanelOption(it.key, it.label, it.count.toString()) }
    val dismiss = { picker = null }
    when (picker) {
        Picker.COUNTRY -> OptionPanel(
            "Home country", facetOptions(catalogue.countries), settings.homeCountry,
            { code -> viewModel.update { it.copy(homeCountry = code) } }, dismiss,
        )
        Picker.LANGUAGE -> OptionPanel(
            "Home language", facetOptions(catalogue.languages), settings.homeLanguage,
            { code -> viewModel.update { it.copy(homeLanguage = code) } }, dismiss,
        )
        Picker.QUALITY -> OptionPanel(
            "Maximum quality", MaxQuality.entries.map { PanelOption(it.name, it.label) }, settings.maxQuality.name,
            { name -> viewModel.update { it.copy(maxQuality = MaxQuality.valueOf(name)) } }, dismiss,
        )
        Picker.ABOUT -> AboutPanel(dismiss)
        null -> Unit
    }
}

private val MaxQuality.label: String
    get() = when (this) {
        MaxQuality.AUTO -> "Best available"
        MaxQuality.HD -> "Up to 720p"
        MaxQuality.SD -> "Up to 480p"
    }

@Composable
private fun AboutPanel(onDismiss: () -> Unit) {
    SidePanel("Airwave ${BuildConfig.VERSION_NAME}", onDismiss = onDismiss) {
        MutedLabel(
            "Channels come from the public iptv-org playlist, a community list of links to streams run by " +
                "independent broadcasters. Airwave is not affiliated with iptv-org or any broadcaster, hosts no video, " +
                "and has not verified or licensed the streams.",
            maxLines = 10,
        )
        MutedLabel("Copyright holders: scan to request removal at the source.", maxLines = 2)
        QrCode("https://github.com/iptv-org/iptv/issues/new/choose")
        val memory = remember { FocusMemory("done") }
        ActionButton("Done", onDismiss, Modifier.fillMaxWidth().remembersFocus(memory, "done"))
    }
}
