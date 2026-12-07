@file:OptIn(ExperimentalLayoutApi::class)

package net.pujakarya.dmgdashboard.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.AppViewModel
import net.pujakarya.dmgdashboard.BuildConfig
import net.pujakarya.dmgdashboard.UiState
import net.pujakarya.dmgdashboard.data.LogEntry
import net.pujakarya.dmgdashboard.ui.Fmt
import net.pujakarya.dmgdashboard.ui.Links
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.components.CollapsibleCard
import net.pujakarya.dmgdashboard.ui.components.LangToggle
import net.pujakarya.dmgdashboard.ui.components.NoteBanner
import net.pujakarya.dmgdashboard.ui.components.Pill
import net.pujakarya.dmgdashboard.ui.components.ScreenHeader
import net.pujakarya.dmgdashboard.ui.components.SectionCard
import net.pujakarya.dmgdashboard.ui.components.SectionTitle
import net.pujakarya.dmgdashboard.ui.components.TwoPane
import net.pujakarya.dmgdashboard.ui.text
import net.pujakarya.dmgdashboard.ui.theme.Neutral
import net.pujakarya.dmgdashboard.ui.theme.StatusColors
import net.pujakarya.dmgdashboard.ui.tr

@Composable
fun SettingsScreen(state: UiState, vm: AppViewModel, expanded: Boolean) {
    val lang = LocalLang.current
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = tr("Pengaturan", "Settings"), subtitle = "DMG Dashboard v${BuildConfig.VERSION_NAME}", lang = lang, onLang = vm::setLang)
        val hPad = if (expanded) 24.dp else 16.dp
        if (expanded) {
            TwoPane(
                modifier = Modifier.fillMaxSize().padding(horizontal = hPad),
                left = {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        LanguageCard(state, vm); AppUpdateCard(state, vm); ConnectionCard(state, vm); SourcesCard(state)
                    }
                },
                right = {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        UpdateLogCard(state, vm)
                    }
                },
            )
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = hPad, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                LanguageCard(state, vm); UpdateLogCard(state, vm); AppUpdateCard(state, vm); ConnectionCard(state, vm); SourcesCard(state)
            }
        }
    }
}

@Composable
private fun LanguageCard(state: UiState, vm: AppViewModel) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Bahasa", "Language"), style = MaterialTheme.typography.titleMedium)
                Text(tr("Semua menu dan hasil analisis AI ikut berganti.", "All menus and AI analysis switch too."), style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
            }
            LangToggle(state.lang, vm::setLang)
        }
    }
}

@Composable
private fun UpdateLogCard(state: UiState, vm: AppViewModel) {
    val entries = state.log?.entries.orEmpty()
    CollapsibleCard(tr("Update Log", "Update Log"), tr("Riwayat pembaruan data (otomatis Jumat 17:00 WIB & manual)", "Data update history (automatic Fri 17:00 WIB & manual)")) {
        TextButton(onClick = vm::loadLog) { Text(tr("Muat ulang log", "Reload log")) }
        if (state.logLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (entries.isEmpty() && !state.logLoading) Text(tr("Belum ada riwayat.", "No history yet."), style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
        entries.take(30).forEachIndexed { i, e ->
            if (i > 0) HorizontalDivider(color = Neutral.Border)
            LogRow(e)
        }
    }
}

@Composable
private fun LogRow(e: LogEntry) {
    val lang = LocalLang.current
    var open by remember { mutableStateOf(false) }
    val (bg, fg) = when (e.status) {
        "SUCCESS" -> StatusColors.PublishedBg to StatusColors.PublishedFg
        "PARTIAL" -> StatusColors.AdaptedBg to StatusColors.AdaptedFg
        else -> StatusColors.RejectedBg to StatusColors.RejectedFg
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(Fmt.dateTime(e.at, lang), style = MaterialTheme.typography.titleSmall, color = Neutral.Text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(Fmt.trigger(e.trigger, lang), Neutral.Track, Neutral.TextSecondary)
            Pill(Fmt.runStatus(e.status, lang), bg, fg)
        }
        Text(e.summary.text(lang) ?: "-", style = MaterialTheme.typography.bodySmall, color = Neutral.Text)
        if (e.errors.isNotEmpty()) {
            TextButton(onClick = { open = !open }) { Text(if (open) tr("Sembunyikan detail", "Hide details") else tr("Lihat detail kendala (${e.errors.size})", "Show issue details (${e.errors.size})")) }
            if (open) e.errors.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = StatusColors.RejectedFg) }
        }
    }
}

@Composable
private fun AppUpdateCard(state: UiState, vm: AppViewModel) {
    val u = state.update
    SectionCard {
        SectionTitle(tr("Pembaruan aplikasi", "App updates"), tr("Versi terpasang: ", "Installed version: ") + "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        val info = u.info
        when {
            u.progress != null -> {
                LinearProgressIndicator(progress = { u.progress }, modifier = Modifier.fillMaxWidth())
                Text(tr("Mengunduh… ", "Downloading… ") + "${(u.progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            }
            info != null -> {
                Text(tr("Versi baru tersedia: ", "New version available: ") + "v${info.version}", style = MaterialTheme.typography.titleSmall, color = StatusColors.OrganicFg)
                if (info.notes.isNotBlank()) Text(info.notes.take(800), style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (u.downloaded != null) Button(onClick = vm::installUpdate) { Text(tr("Instal", "Install")) }
                    else Button(onClick = vm::downloadUpdate) { Text(tr("Unduh & instal", "Download & install") + if (info.size > 0) " (${info.size / 1_000_000} MB)" else "") }
                }
            }
            else -> {
                OutlinedButton(onClick = { vm.checkUpdate(manual = true) }, enabled = !u.checking) {
                    if (u.checking) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Spacer(Modifier.size(8.dp)) }
                    Text(tr("Cek pembaruan", "Check for updates"))
                }
            }
        }
        u.error?.let { NoteBanner(it, warn = true) }
    }
}

@Composable
private fun ConnectionCard(state: UiState, vm: AppViewModel) {
    var url by rememberSaveable { mutableStateOf(state.engineUrl) }
    var code by rememberSaveable { mutableStateOf(state.accessCode) }
    var show by remember { mutableStateOf(false) }
    val idx = state.index
    CollapsibleCard(tr("Koneksi engine", "Engine connection"), tr("Data diambil dari engine Apps Script milik PUJAKARYA", "Data comes from PUJAKARYA's Apps Script engine")) {
        if (idx?.ok == true) {
            Text(
                tr("Terhubung · engine v", "Connected · engine v") + (idx.engineVersion ?: "-") +
                    (if (idx.aiEnabled) " · AI: " + (idx.model ?: tr("aktif", "on")) else tr(" · AI belum aktif", " · AI not configured")),
                style = MaterialTheme.typography.bodySmall, color = StatusColors.PublishedFg,
            )
        }
        OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text(tr("URL engine", "Engine URL")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = code, onValueChange = { code = it.uppercase() }, label = { Text(tr("Kode akses", "Access code")) }, singleLine = true,
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) tr("Sembunyi", "Hide") else tr("Lihat", "Show")) } },
            modifier = Modifier.fillMaxWidth(),
        )
        state.connectError?.let { NoteBanner(it, warn = true) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.connect(url, code) }, enabled = url.isNotBlank() && code.isNotBlank() && !state.connecting) {
                Text(if (state.connecting) tr("Menghubungkan…", "Connecting…") else tr("Simpan & tes", "Save & test"))
            }
            OutlinedButton(onClick = vm::disconnect) { Text(tr("Keluar", "Sign out")) }
        }
    }
}

@Composable
private fun SourcesCard(state: UiState) {
    val ctx = LocalContext.current
    val folders = state.index?.folders
    SectionCard {
        SectionTitle(tr("Sumber data", "Data sources"), tr("Folder Google Drive yang dibaca engine", "Google Drive folders the engine reads"))
        folders?.trackers?.let { u -> OutlinedButton(onClick = { Links.openUrl(ctx, u) }) { Text("Campaign Tracker ↗") } }
        folders?.ideas?.let { u -> OutlinedButton(onClick = { Links.openUrl(ctx, u) }) { Text("Content Ideas ↗") } }
        Text(tr("Ideation Pool sengaja tidak dibaca karena isinya salinan Campaign Tracker.", "The Ideation Pool is intentionally skipped because it duplicates the Campaign Trackers."), style = MaterialTheme.typography.bodySmall, color = Neutral.TextMuted)
        Text("PUJAKARYA · Paman Dedy × Malaika Gallery", style = MaterialTheme.typography.labelSmall, color = Neutral.TextMuted)
    }
}
