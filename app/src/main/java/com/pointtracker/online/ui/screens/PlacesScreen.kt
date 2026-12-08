package com.pointtracker.online.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pointtracker.online.core.Geo
import com.pointtracker.online.data.db.SavedPlace
import com.pointtracker.online.ui.AppViewModel
import com.pointtracker.online.ui.UiState
import com.pointtracker.online.ui.components.ConfirmDialog
import com.pointtracker.online.ui.components.EmptyState
import com.pointtracker.online.ui.components.PlaceEditor
import com.pointtracker.online.ui.components.SectionCard
import com.pointtracker.online.ui.components.TextEntryDialog
import com.pointtracker.online.ui.ltr
import com.pointtracker.online.ui.tr

@Composable
fun PlacesScreen(state: UiState, vm: AppViewModel) {
    var query by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SavedPlace?>(null) }
    var deleting by remember { mutableStateOf<SavedPlace?>(null) }

    val pointA = state.pointA
    val filtered = state.places
        .filter { place ->
            query.isBlank() ||
                place.name.contains(query, ignoreCase = true) ||
                place.category.contains(query, ignoreCase = true) ||
                place.notes.contains(query, ignoreCase = true)
        }
        .sortedWith(
            if (pointA != null) {
                compareBy { Geo.distanceMeters(pointA.lat, pointA.lon, it.lat, it.lon) }
            } else {
                compareByDescending { it.createdAtMs }
            }
        )

    Column(Modifier.fillMaxSize().padding(10.dp)) {
        SectionCard(title = tr("Saved places", "الأماكن المحفوظة")) {
            Text(
                tr(
                    "Every saved place keeps its own identity and its exact coordinates, even when two places are a metre apart.",
                    "كل مكان محفوظ له هويته وإحداثياته الكاملة، حتى لو كان مكانان على بعد متر واحد."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { saving = true },
                enabled = pointA != null,
                modifier = Modifier.fillMaxWidth().testTag("save-current-place")
            ) {
                Text(tr("Save my current position", "احفظ موقعي الحالي"))
            }
            if (pointA == null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    tr("Waiting for a GPS fix before a position can be saved.", "في انتظار إشارة GPS قبل حفظ الموقع."),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(tr("Search name, notes, category", "ابحث بالاسم أو الملاحظات أو النوع")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("place-search")
        )
        Spacer(Modifier.height(8.dp))
        if (filtered.isEmpty()) {
            EmptyState(
                tr("No saved places yet", "لا توجد أماكن محفوظة بعد"),
                tr(
                    "Stand where you want to remember and tap Save my current position.",
                    "قف في المكان الذي تريد تذكره واضغط احفظ موقعي الحالي."
                )
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.id }) { place ->
                    val distance = pointA?.let { Geo.distanceMeters(it.lat, it.lon, place.lat, place.lon) }
                    SectionCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editing = place }
                                .testTag("place-row-" + place.id)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    place.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    ltr(Geo.formatLatLon(place.lat, place.lon)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    tr("recorded with accuracy ", "سُجِّل بدقة ") + Geo.formatAccuracy(place.accuracyAtSaveM) +
                                        if (place.category.isNotBlank()) tr("  \u00b7 ", "  \u00b7 ") + place.category else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (place.notes.isNotBlank()) {
                                    Text(place.notes, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    if (distance != null) ltr(Geo.formatDistance(distance)) else "--",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("place-distance-" + place.id)
                                )
                                Text(
                                    tr("from A", "من أ"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { vm.setPointBFromPlace(place) },
                                modifier = Modifier.weight(1f).testTag("set-b-" + place.id)
                            ) {
                                Text(tr("Set as B", "اجعله ب"), style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = { editing = place },
                                modifier = Modifier.weight(1f).testTag("edit-" + place.id)
                            ) {
                                Text(tr("Edit", "تعديل"), style = MaterialTheme.typography.labelLarge)
                            }
                            TextButton(onClick = { deleting = place }) {
                                Text(
                                    tr("Delete", "حذف"),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (saving) {
        TextEntryDialog(
            title = tr("Save this position", "احفظ هذا الموقع"),
            label = tr("Name this place", "اسم المكان"),
            confirmLabel = tr("Save", "حفظ"),
            onConfirm = { name ->
                if (name.isNotBlank()) vm.saveCurrentAsPlace(name.trim())
                saving = false
            },
            onDismiss = { saving = false }
        )
    }

    editing?.let { place ->
        PlaceEditor(
            place = place,
            onSave = { updated ->
                vm.updatePlace(updated)
                editing = null
            },
            onDelete = {
                vm.deletePlace(place)
                editing = null
            },
            onClose = { editing = null }
        )
    }

    deleting?.let { place ->
        ConfirmDialog(
            title = tr("Delete this place?", "حذف هذا المكان؟"),
            text = tr(
                "This removes the saved place and cannot be undone.",
                "سيتم حذف المكان المحفوظ ولا يمكن التراجع."
            ),
            confirmLabel = tr("Delete", "حذف"),
            onConfirm = {
                vm.deletePlace(place)
                deleting = null
            },
            onDismiss = { deleting = null }
        )
    }
}
