package net.pujakarya.dmgdashboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.ui.Lang
import net.pujakarya.dmgdashboard.ui.theme.Neutral

/** Screen header drawn below the status bar (the app is edge-to-edge). */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String?,
    lang: Lang,
    onLang: (Lang) -> Unit,
    titleColor: Color = Neutral.Text,
    background: Color = Neutral.Canvas,
    onBack: (() -> Unit)? = null,
    creator: String? = null,
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth().background(background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = if (onBack != null) 4.dp else 20.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = titleColor)
                }
            }
            if (creator != null) Avatar(creator, 44.dp)
            Column(Modifier.weight(1f)) {
                FitText(title, style = MaterialTheme.typography.headlineSmall, color = titleColor)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Neutral.TextSecondary)
            }
            LangToggle(lang, onLang)
        }
        if (below != null) {
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, bottom = 10.dp), content = below)
        }
        HorizontalDivider(color = Neutral.Border)
    }
}
