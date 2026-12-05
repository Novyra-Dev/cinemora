package org.cinemora.core.designsystem
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.cinemora.core.data.SortOrder
import org.cinemora.core.data.WatchFilter

/** Watch-state chips, the number of shown titles and a sort menu. Shared by the Movies and Series screens. */
@Composable
fun LibraryControls(
    filter: WatchFilter, onFilter: (WatchFilter) -> Unit,
    sort: SortOrder, onSort: (SortOrder) -> Unit, count: Int
) {
    var open by remember { mutableStateOf(false) }
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(WatchFilter.entries.toList()) { f ->
            FilterChip(selected = filter == f, onClick = { onFilter(f) }, label = { Text(f.label) })
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("$count shown", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        Box {
            TextButton({ open = true }) { Text("Sort: ${sort.label}") }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                SortOrder.entries.forEach { s ->
                    DropdownMenuItem(text = { Text(s.label) }, onClick = { onSort(s); open = false })
                }
            }
        }
    }
}
