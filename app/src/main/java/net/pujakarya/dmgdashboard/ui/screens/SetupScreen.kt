package net.pujakarya.dmgdashboard.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.AppViewModel
import net.pujakarya.dmgdashboard.BuildConfig
import net.pujakarya.dmgdashboard.UiState
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.components.LangToggle
import net.pujakarya.dmgdashboard.ui.components.NoteBanner
import net.pujakarya.dmgdashboard.ui.components.SectionCard
import net.pujakarya.dmgdashboard.ui.theme.AnyaPalette
import net.pujakarya.dmgdashboard.ui.theme.DedyPalette
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.tr

@Composable
fun SetupScreen(state: UiState, vm: AppViewModel) {
    val lang = LocalLang.current
    var url by rememberSaveable { mutableStateOf(state.engineUrl) }
    var code by rememberSaveable { mutableStateOf(state.accessCode) }
    val urlBaked = BuildConfig.ENGINE_URL.isNotBlank()
    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("DMG Dashboard", style = MaterialTheme.typography.headlineSmall, color = Neutral.Text)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Paman Dedy", style = MaterialTheme.typography.labelLarge, color = DedyPalette.strong)
                        Text("×", style = MaterialTheme.typography.labelLarge, color = Neutral.TextMuted)
                        Text("Anya MalaikaGallery", style = MaterialTheme.typography.labelLarge, color = AnyaPalette.strong)
                    }
                }
                LangToggle(lang, vm::setLang)
            }
            SectionCard {
                Text(tr("Hubungkan aplikasi", "Connect the app"), style = MaterialTheme.typography.titleMedium)
                Text(
                    tr("Masukkan kode akses dari tim PUJAKARYA. Kode ini cukup dimasukkan sekali.", "Enter the access code from the PUJAKARYA team. You only need to do this once."),
                    style = MaterialTheme.typography.bodyMedium, color = Neutral.TextSecondary,
                )
                if (!urlBaked || url != BuildConfig.ENGINE_URL) {
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text(tr("URL engine (Apps Script)", "Engine URL (Apps Script)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(
                    value = code, onValueChange = { code = it.uppercase() }, label = { Text(tr("Kode akses (mis. DMG-ABC123)", "Access code (e.g. DMG-ABC123)")) },
                    singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), modifier = Modifier.fillMaxWidth(),
                )
                state.connectError?.let { NoteBanner(it, warn = true) }
                Button(onClick = { vm.connect(url, code) }, enabled = url.isNotBlank() && code.isNotBlank() && !state.connecting, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.connecting) tr("Menghubungkan…", "Connecting…") else tr("Hubungkan", "Connect"))
                }
            }
        }
    }
}
