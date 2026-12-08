package com.pointtracker.online.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pointtracker.online.data.db.SavedPlace
import com.pointtracker.online.ui.tr
import java.util.Locale

/**
 * Everything about a saved place is editable here: its name, its category, its notes and its exact
 * coordinates. Nothing is saved until Save is tapped, and a coordinate that is not a coordinate is
 * refused with a sentence rather than stored.
 */
@Composable
fun PlaceEditor(
    place: SavedPlace,
    onSave: (SavedPlace) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    var name by remember(place.id) { mutableStateOf(place.name) }
    var category by remember(place.id) { mutableStateOf(place.category) }
    var notes by remember(place.id) { mutableStateOf(place.notes) }
    var latText by remember(place.id) { mutableStateOf(String.format(Locale.US, "%.7f", place.lat)) }
    var lonText by remember(place.id) { mutableStateOf(String.format(Locale.US, "%.7f", place.lon)) }

    val lat = latText.trim().toDoubleOrNull()
    val lon = lonText.trim().toDoubleOrNull()
    val nameOk = name.isNotBlank()
    val latOk = lat != null && lat >= -90.0 && lat <= 90.0
    val lonOk = lon != null && lon >= -180.0 && lon <= 180.0
    val valid = nameOk && latOk && lonOk

    Surface(Modifier.fillMaxSize().testTag("edit-screen"), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text(
                    tr("Edit saved place", "تعديل مكان محفوظ"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onClose, modifier = Modifier.testTag("edit-cancel")) {
                    Text(tr("Close", "إغلاق"))
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(tr("Name", "الاسم")) },
                singleLine = true,
                isError = !nameOk,
                modifier = Modifier.fillMaxWidth().testTag("edit-name")
            )
            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text(tr("Category", "النوع")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit-category")
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(tr("Notes", "ملاحظات")) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("edit-notes")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = latText,
                    onValueChange = { latText = it },
                    label = { Text(tr("Latitude", "خط العرض")) },
                    singleLine = true,
                    isError = !latOk,
                    modifier = Modifier.weight(1f).testTag("edit-lat")
                )
                OutlinedTextField(
                    value = lonText,
                    onValueChange = { lonText = it },
                    label = { Text(tr("Longitude", "خط الطول")) },
                    singleLine = true,
                    isError = !lonOk,
                    modifier = Modifier.weight(1f).testTag("edit-lon")
                )
            }
            if (!latOk || !lonOk) {
                Text(
                    tr(
                        "Latitude must be between -90 and 90, longitude between -180 and 180.",
                        "خط العرض يجب أن يكون بين -90 و90، وخط الطول بين -180 و180."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                tr(
                    "Recorded with accuracy ",
                    "سُجِّل بدقة "
                ) + com.pointtracker.online.core.Geo.formatAccuracy(place.accuracyAtSaveM),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = {
                    onSave(
                        place.copy(
                            name = name.trim(),
                            category = category.trim(),
                            notes = notes.trim(),
                            lat = lat ?: place.lat,
                            lon = lon ?: place.lon
                        )
                    )
                },
                enabled = valid,
                modifier = Modifier.fillMaxWidth().testTag("edit-save")
            ) {
                Text(tr("Save changes", "حفظ التعديلات"))
            }
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier.fillMaxWidth().testTag("edit-delete")
            ) {
                Text(tr("Delete this place", "احذف هذا المكان"), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
