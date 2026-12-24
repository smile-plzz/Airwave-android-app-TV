package io.github.smileplzz.airwave.feature.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Church
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.smileplzz.airwave.core.ui.AirwaveType
import io.github.smileplzz.airwave.core.ui.Default
import io.github.smileplzz.airwave.core.ui.FocusSurface
import io.github.smileplzz.airwave.core.ui.Label
import io.github.smileplzz.airwave.core.ui.MutedLabel
import io.github.smileplzz.airwave.core.ui.SafeArea
import io.github.smileplzz.airwave.core.ui.rememberFocusMemory
import io.github.smileplzz.airwave.core.ui.remembersFocus
import io.github.smileplzz.airwave.domain.model.Facet
import io.github.smileplzz.airwave.domain.repository.CatalogueRepository
import io.github.smileplzz.airwave.domain.repository.CatalogueState
import io.github.smileplzz.airwave.feature.home.CatalogueUnavailable
import io.github.smileplzz.airwave.feature.home.FacetKind
import java.text.NumberFormat
import javax.inject.Inject

@HiltViewModel
class DiscoverViewModel @Inject constructor(private val catalogue: CatalogueRepository) : ViewModel() {
    val state = catalogue.state
    fun retry() = catalogue.requestRefresh()
}

/** Categories, countries and languages, as three views of the same catalogue. */
@Composable
fun DiscoverScreen(
    kind: FacetKind,
    onKindChange: (FacetKind) -> Unit,
    onOpen: (Facet) -> Unit,
    viewModel: DiscoverViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val catalogue = when (val current = state) {
        CatalogueState.Loading -> return
        is CatalogueState.Unavailable -> return CatalogueUnavailable(current.refreshing, viewModel::retry)
        is CatalogueState.Ready -> current.catalogue
    }
    val facets = when (kind) {
        FacetKind.CATEGORY -> catalogue.categories
        FacetKind.COUNTRY -> catalogue.countries
        FacetKind.LANGUAGE -> catalogue.languages
    }
    val memory = rememberFocusMemory()
    val keys = remember(facets) { facets.mapTo(HashSet()) { it.key } + FacetKind.entries.map { tabKey(it) } }
    memory.Default(facets.firstOrNull()?.key) { it in keys }

    Column(Modifier.fillMaxSize().padding(start = SafeArea.RailWidth + 24.dp)) {
        Row(
            Modifier.padding(top = SafeArea.Vertical, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (tab in FacetKind.entries) {
                FocusSurface(
                    onClick = { onKindChange(tab) },
                    selected = tab == kind,
                    modifier = Modifier.remembersFocus(memory, tabKey(tab)),
                ) {
                    Label(tab.title, Modifier.padding(horizontal = 20.dp, vertical = 10.dp), AirwaveType.Heading)
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(end = SafeArea.Horizontal, top = 12.dp, bottom = SafeArea.Vertical),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(facets, key = { it.key }) { facet ->
                FacetTile(facet, kind, onClick = { onOpen(facet) }, modifier = Modifier.remembersFocus(memory, facet.key))
            }
        }
    }
}

private fun tabKey(kind: FacetKind) = "tab/${kind.name}"

private val FacetKind.title: String
    get() = when (this) {
        FacetKind.CATEGORY -> "Categories"
        FacetKind.COUNTRY -> "Countries"
        FacetKind.LANGUAGE -> "Languages"
    }

@Composable
fun FacetTile(facet: Facet, kind: FacetKind, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FocusSurface(onClick, modifier) {
        Row(
            Modifier.height(64.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                val flag = facet.flag
                when {
                    kind == FacetKind.COUNTRY && flag != null -> Label(flag, style = AirwaveType.Title)
                    kind == FacetKind.CATEGORY -> Icon(categoryIcon(facet.key), null)
                    else -> Icon(Icons.Rounded.Language, null)
                }
            }
            Column(Modifier.weight(1f)) {
                Label(facet.label)
                MutedLabel(channelCount(facet.count))
            }
        }
    }
}

fun channelCount(count: Int): String =
    if (count == 1) "1 channel" else "${NumberFormat.getIntegerInstance().format(count)} channels"

/** Decoration only: a category the source adds later still appears, with the generic icon. */
private fun categoryIcon(name: String): ImageVector = when (name.lowercase()) {
    "news" -> Icons.Rounded.Newspaper
    "sports" -> Icons.Rounded.SportsSoccer
    "movies" -> Icons.Rounded.Movie
    "music" -> Icons.Rounded.MusicNote
    "entertainment" -> Icons.Rounded.Star
    "documentary" -> Icons.Rounded.VideoLibrary
    "kids" -> Icons.Rounded.ChildCare
    "education" -> Icons.Rounded.School
    "science" -> Icons.Rounded.Science
    "travel" -> Icons.Rounded.Explore
    "lifestyle", "relax" -> Icons.Rounded.SelfImprovement
    "religious" -> Icons.Rounded.Church
    "comedy" -> Icons.Rounded.TheaterComedy
    "animation" -> Icons.Rounded.Animation
    "business" -> Icons.Rounded.Business
    "weather" -> Icons.Rounded.Cloud
    "auto" -> Icons.Rounded.DirectionsCar
    "family" -> Icons.Rounded.FamilyRestroom
    "legislative" -> Icons.Rounded.Gavel
    "outdoor" -> Icons.Rounded.Park
    "culture", "public" -> Icons.Rounded.Public
    "cooking" -> Icons.Rounded.Restaurant
    "shop" -> Icons.Rounded.ShoppingBag
    else -> Icons.Rounded.Tv
}
