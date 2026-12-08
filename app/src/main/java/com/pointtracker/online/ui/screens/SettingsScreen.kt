package com.pointtracker.online.ui.screens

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.pointtracker.online.BuildConfig
import com.pointtracker.online.ui.AppViewModel
import com.pointtracker.online.ui.UiState
import com.pointtracker.online.ui.components.ConfirmDialog
import com.pointtracker.online.ui.components.KeyValueRow
import com.pointtracker.online.ui.components.SectionCard
import com.pointtracker.online.ui.tr

@Composable
fun SettingsScreen(state: UiState, vm: AppViewModel) {
    var confirmDeleteAll by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionCard(title = tr("Language and appearance", "اللغة والمظهر")) {
            Text(tr("Language", "اللغة"), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !state.arabic,
                    onClick = { vm.setLanguage("en") },
                    label = { Text(tr("English", "الإنجليزية")) },
                    modifier = Modifier.testTag("language-en")
                )
                FilterChip(
                    selected = state.arabic,
                    onClick = { vm.setLanguage("ar") },
                    label = { Text(tr("Arabic", "العربية")) },
                    modifier = Modifier.testTag("language-ar")
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(tr("Theme", "المظهر"), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.theme == "system",
                    onClick = { vm.setTheme("system") },
                    label = { Text(tr("System", "النظام")) }
                )
                FilterChip(
                    selected = state.theme == "light",
                    onClick = { vm.setTheme("light") },
                    label = { Text(tr("Light", "فاتح")) }
                )
                FilterChip(
                    selected = state.theme == "dark",
                    onClick = { vm.setTheme("dark") },
                    label = { Text(tr("Dark", "داكن")) }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Accuracy warnings", "تنبيهات الدقة"), style = MaterialTheme.typography.labelLarge)
                    Text(
                        tr(
                            "Tell me when the GPS accuracy is too wide to trust a short distance.",
                            "نبّهني عندما تكون دقة الـGPS أكبر من أن نثق بمسافة قصيرة."
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.accuracyWarnings,
                    onCheckedChange = { vm.setAccuracyWarnings(it) }
                )
            }
        }

        SectionCard(title = tr("Map", "الخريطة")) {
            KeyValueRow(tr("Tile source", "مصدر الخريطة"), "OpenStreetMap standard")
            KeyValueRow(tr("Account or key needed", "حساب أو مفتاح مطلوب"), tr("No", "لا"))
            KeyValueRow(tr("Cost", "التكلفة"), tr("Free", "مجاني"))
            KeyValueRow(tr("Map data", "بيانات الخريطة"), "\u00a9 OpenStreetMap contributors")
            Spacer(Modifier.height(6.dp))
            Text(
                tr(
                    "Tiles are fetched from the OpenStreetMap tile server as you look at the map, and kept in a local cache so a repeated view is not downloaded twice. The app never downloads areas in advance.",
                    "الخريطة تُجلب من خادم OpenStreetMap أثناء تصفحك وتُخزَّن محليًا حتى لا تُحمَّل مرتين، والتطبيق لا ينزّل أي مناطق مقدمًا."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            val probe = state.probe
            KeyValueRow(
                tr("Map server", "خادم الخريطة"),
                when {
                    probe == null -> tr("not checked yet", "لم يُفحص بعد")
                    probe.ok -> tr("reachable", "متاح") + " \u00b7 " + probe.millis + " ms"
                    else -> tr("not reachable", "غير متاح")
                }
            )
            Spacer(Modifier.height(6.dp))
            Button(onClick = { vm.probeNow() }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Check the map server now", "افحص خادم الخريطة الآن"))
            }
        }

        SectionCard(title = tr("Place search", "بحث الأماكن")) {
            KeyValueRow(tr("Search source", "مصدر البحث"), "OpenStreetMap Nominatim")
            KeyValueRow(tr("Sign-up or key needed", "تسجيل أو مفتاح مطلوب"), tr("No", "لا"))
            KeyValueRow(tr("Requests", "الطلبات"), tr("one a second at most", "طلب واحد في الثانية كحد أقصى"))
            Spacer(Modifier.height(6.dp))
            Text(
                tr(
                    "A search runs only when you tap Search, never while you type, because the place server does not allow search-as-you-type. Results already found are kept on the phone.",
                    "البحث يعمل فقط عند الضغط على بحث وليس أثناء الكتابة، لأن خادم الأماكن لا يسمح بالبحث أثناء الكتابة. النتائج السابقة محفوظة على الهاتف."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            var server by remember { mutableStateOf(vm.searchServerUrl()) }
            OutlinedTextField(
                value = server,
                onValueChange = { server = it },
                label = { Text(tr("Search server address", "عنوان خادم البحث")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("search-server")
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.setSearchServer(server) },
                    modifier = Modifier.weight(1f).testTag("search-server-save")
                ) {
                    Text(tr("Save address", "احفظ العنوان"))
                }
                Button(
                    onClick = {
                        server = "https://nominatim.openstreetmap.org/search"
                        vm.setSearchServer(server)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(tr("Use the official one", "استخدم الرسمي"))
                }
            }
        }

        SectionCard(title = tr("Your data", "بياناتك")) {
            Text(
                tr(
                    "Saved places stay on this phone only. There is no account, no sync and no tracking, and the map requests contain nothing about you.",
                    "الأماكن المحفوظة على هذا الهاتف فقط. لا يوجد حساب ولا مزامنة ولا تتبع، وطلبات الخريطة لا تحتوي أي بيانات عنك."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { confirmDeleteAll = true },
                enabled = state.places.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(tr("Delete all saved places", "احذف كل الأماكن المحفوظة"))
            }
        }

        SectionCard(title = tr("Privacy", "الخصوصية")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("Share my position with the map servers", "شارك موقعي مع خوادم الخريطة"),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        tr(
                            "On: a search sends a box around where you are standing, and a walking route sends your start and destination. Off: a search sends only the words you type, no walking route is asked for, and the map and the straight line keep working.",
                            "مفعّل: البحث يرسل مربعًا حول مكانك، ومسار المشي يرسل نقطة البداية والوجهة. متوقف: البحث يرسل الكلمات التي تكتبها فقط، ولا يُطلب مسار مشي، والخريطة والخط المستقيم يعملان كما هما."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.sharePosition,
                    onCheckedChange = { vm.setSharePosition(it) },
                    modifier = Modifier.testTag("share-position")
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(tr("What leaves the phone", "ما الذي يخرج من الهاتف"), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                tr(
                    "Search: the words you type go to OpenStreetMap's Nominatim server, and while sharing is on, a box around your position so nearby results come first. Walking route: your start and destination coordinates go to the OpenStreetMap routing server. The map loads its tiles from OpenFreeMap's free tile server, which sees the area you are looking at, not your position. Saved places, the distance and the compass never leave the phone.",
                    "البحث: الكلمات التي تكتبها تذهب إلى خادم Nominatim التابع لخرائط الشارع المفتوح، ومع تفعيل مشاركة الموقع يُرسل أيضًا مربع حول موقعك حتى تأتي النتائج القريبة أولًا. مسار المشي: إحداثيات البداية والوجهة تذهب إلى خادم التوجيه التابع لخرائط الشارع المفتوح. الخريطة تُحمّل بلاطاتها من خادم OpenFreeMap المجاني، وهو يرى المنطقة التي تنظر إليها لا موقعك. الأماكن المحفوظة والمسافة والبوصلة لا تخرج من الهاتف."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("privacy-details")
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tr(
                    "The offline app, Point Tracker Egypt, sends nothing at all.",
                    "التطبيق الذي يعمل بدون إنترنت، متتبع النقاط مصر، لا يرسل أي شيء على الإطلاق."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard(title = tr("About", "عن التطبيق")) {
            KeyValueRow(tr("App", "التطبيق"), tr("Point Tracker Online", "متتبع النقاط أونلاين"))
            KeyValueRow(tr("Version", "الإصدار"), BuildConfig.VERSION_NAME)
            KeyValueRow(tr("Works alongside", "يعمل بجانب"), tr("Point Tracker Egypt (offline)", "متتبع النقاط مصر (بدون إنترنت)"))
            Spacer(Modifier.height(6.dp))
            Text(
                tr(
                    "This app uses the internet for the map, for a search and for a walking route. Your position, the distance to Point B and every saved place work with no connection at all.",
                    "هذا التطبيق يستخدم الإنترنت للخريطة والبحث ومسار المشي. موقعك والمسافة إلى النقطة ب وكل الأماكن المحفوظة تعمل بدون أي اتصال."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (confirmDeleteAll) {
        ConfirmDialog(
            title = tr("Delete every saved place?", "حذف كل الأماكن المحفوظة؟"),
            text = tr(
                "All saved places and Point B will be removed. This cannot be undone.",
                "سيتم حذف كل الأماكن المحفوظة والنقطة ب. لا يمكن التراجع."
            ),
            confirmLabel = tr("Delete all", "احذف الكل"),
            onConfirm = {
                vm.deleteAllPlaces()
                confirmDeleteAll = false
            },
            onDismiss = { confirmDeleteAll = false }
        )
    }
}
