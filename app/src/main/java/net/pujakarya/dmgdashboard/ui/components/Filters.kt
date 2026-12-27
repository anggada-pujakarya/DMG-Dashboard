@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package net.pujakarya.dmgdashboard.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import net.pujakarya.dmgdashboard.ui.theme.DedyPalette
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.tr

private val FilterIcon: ImageVector by lazy {
    ImageVector.Builder("Filter", 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes("M10 18h4v-2h-4v2zM3 6v2h18V6H3zm3 7h12v-2H6v2z"), fill = SolidColor(Color.Black)).build()
}

/** A filter that is switched on: what it shows and how to switch it off. */
data class ActiveFilter(val label: String, val onRemove: () -> Unit)

/** The one button that opens the filter panel. count = how many filters are on. */
@Composable
fun FilterButton(count: Int, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, border = BorderStroke(1.dp, Neutral.Border), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        Icon(FilterIcon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Filter", style = MaterialTheme.typography.labelLarge)
        if (count > 0) {
            Spacer(Modifier.width(6.dp))
            Box(Modifier.background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50)).padding(horizontal = 7.dp, vertical = 1.dp)) {
                Text("$count", style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }
    }
}

/** The filters that are on, each with an x to remove it. */
@Composable
fun ActiveFilters(filters: List<ActiveFilter>, onClear: () -> Unit) {
    if (filters.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        filters.forEach { f ->
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(DedyPalette.container)
                    .clickable(onClickLabel = tr("Hapus filter", "Remove filter"), onClick = f.onRemove)
                    .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(f.label, style = MaterialTheme.typography.labelMedium, color = DedyPalette.onContainer, modifier = Modifier.weight(1f, fill = false))
                Icon(Icons.Default.Close, contentDescription = null, tint = DedyPalette.onContainer, modifier = Modifier.size(16.dp))
            }
        }
        TextLink(tr("Hapus semua", "Clear all"), MaterialTheme.colorScheme.primary, MaterialTheme.typography.labelMedium, Modifier.align(Alignment.CenterVertically), onClear)
    }
}

/** The filter panel. Every change applies right away; the bottom button only closes it. */
@Composable
fun FilterSheet(doneLabel: String, onClear: () -> Unit, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheet.hide() }.invokeOnCompletion { onClose() } }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet, containerColor = Neutral.Surface, dragHandle = null) {
        FilterPanel(doneLabel, onClear, close, content)
    }
}

/** What the filter panel shows, apart from the sheet around it. */
@Composable
fun ColumnScope.FilterPanel(doneLabel: String, onClear: () -> Unit, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Filter", style = MaterialTheme.typography.titleLarge, color = Neutral.Text, modifier = Modifier.weight(1f))
        IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = tr("Tutup", "Close"), tint = Neutral.Text) }
    }
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
    HorizontalDivider(color = Neutral.Border)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onClear) { Text(tr("Hapus semua", "Clear all")) }
        Button(onClick = onClose, modifier = Modifier.weight(1f)) { Text(doneLabel, textAlign = TextAlign.Center) }
    }
}

/** Labelled dropdown used inside the filter panel. */
@Composable
fun <T> ChoiceField(label: String, value: T, options: List<Pair<T, String>>, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Neutral.TextSecondary)
        Box {
            Row(
                Modifier.fillMaxWidth().clip(shape).border(1.dp, Neutral.Border, shape).clickable { open = true }
                    .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(options.firstOrNull { it.first == value }?.second ?: "-", style = MaterialTheme.typography.labelLarge, color = Neutral.Text, modifier = Modifier.weight(1f))
                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Neutral.TextSecondary)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (v, l) -> DropdownMenuItem(text = { Text(l) }, onClick = { open = false; onSelect(v) }) }
            }
        }
    }
}

/** One line search box with a clear button; the keyboard's search key only closes the keyboard, results follow the typing. */
@Composable
fun SearchField(query: String, placeholder: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(50),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) IconButton(onClick = { onChange("") }) {
                Icon(Icons.Default.Clear, contentDescription = tr("Hapus pencarian", "Clear search"))
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
    )
}
