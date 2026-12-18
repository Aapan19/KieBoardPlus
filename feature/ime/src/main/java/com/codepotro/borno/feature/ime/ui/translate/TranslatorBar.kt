package com.codepotro.borno.feature.ime.ui.translate

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codepotro.borno.feature.ime.translate.TranslationException
import com.codepotro.borno.feature.ime.translate.TranslationManager
import com.codepotro.borno.feature.ime.translate.TranslatorLanguage
import com.codepotro.borno.feature.ime.translate.TranslatorSettings
import com.codepotro.borno.theme.KiebordTheme
import kotlinx.coroutines.delay

/** How long the person must stop typing before a translation request is sent. */
internal const val TRANSLATE_PAUSE_MS = 800L
private const val POLL_MS = 250L
private const val MAX_CHARS = 500

/**
 * A strip above the keyboard. It watches the text before the cursor, translates it after a typing pause,
 * and the tick button replaces that text with the translation. It does nothing in password fields.
 */
@Composable
fun TranslatorBar(
    readText: () -> String,
    isPasswordField: () -> Boolean,
    onInsert: (original: String, translated: String) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings = remember { TranslatorSettings.get(context) }
    val colors = KiebordTheme.colorScheme
    val fg = colors.keyForeground

    var source by remember { mutableStateOf(settings.source) }
    var target by remember { mutableStateOf(settings.target) }
    var picking by remember { mutableStateOf<String?>(null) }
    var original by remember { mutableStateOf("") }
    var translated by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var locked by remember { mutableStateOf(false) }
    var needsPackHelp by remember { mutableStateOf(false) }
    // Bumped when the languages change so the same text is translated again.
    var languageVersion by remember { mutableStateOf(0) }
    // Set right after the tick is pressed: the next text change is our own insertion, so do not translate it again.
    var justInserted by remember { mutableStateOf(false) }

    LaunchedEffect(languageVersion) {
        var lastSeen = ""
        var lastChangeAt = 0L
        var lastDone = ""
        while (true) {
            if (isPasswordField()) {
                locked = true; original = ""; translated = ""; message = null
                delay(POLL_MS); continue
            }
            locked = false
            val text = runCatching { readText() }.getOrDefault("").takeLast(MAX_CHARS)
            val now = System.currentTimeMillis()
            if (text != lastSeen) {
                lastSeen = text; lastChangeAt = now
                if (justInserted) { lastDone = text; justInserted = false }
            }
            if (text.isBlank()) {
                original = ""; translated = ""; message = null; lastDone = ""
            } else if (text != lastDone && now - lastChangeAt >= TRANSLATE_PAUSE_MS) {
                busy = true
                needsPackHelp = false
                try {
                    val result = TranslationManager.translate(context, text.trim(), source, target)
                    original = text; translated = result.text; message = null
                } catch (e: TranslationException) {
                    translated = ""
                    needsPackHelp = e.message == "Language pack missing"
                    message = when {
                        needsPackHelp -> "Offline language pack missing. Download it in Settings."
                        e.kind == TranslationException.Kind.BAD_KEY -> "API key did not work. Check Settings."
                        e.kind == TranslationException.Kind.QUOTA -> "Usage limit reached. Try again later."
                        e.kind == TranslationException.Kind.NETWORK -> "Network problem."
                        else -> "Could not translate."
                    }
                } catch (e: Exception) {
                    translated = ""; message = "Could not translate: " + e.javaClass.simpleName + " " + (e.message ?: "")
                }
                busy = false
                lastDone = text
            }
            delay(POLL_MS)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.containerBackground)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.weight(1f)) {}
            LangChip(source.englishName, fg) { picking = if (picking == "source") null else "source" }
            Box(
                modifier = Modifier.size(30.dp).clip(CircleShape).clickable {
                    val s = source; source = target; target = s
                    settings.source = source; settings.target = target
                    languageVersion++
                },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.SwapHoriz, contentDescription = "Swap", tint = fg, modifier = Modifier.size(20.dp)) }
            LangChip(target.englishName, fg) { picking = if (picking == "target") null else "target" }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onOpenSettings() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Outlined.Settings, contentDescription = "Translator settings", tint = fg.copy(alpha = 0.8f), modifier = Modifier.size(20.dp)) }
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Outlined.Close, contentDescription = "Close", tint = fg, modifier = Modifier.size(20.dp)) }
            }
        }

        if (picking != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                TranslatorLanguage.values().forEach { lang ->
                    val selected = (if (picking == "source") source else target) == lang
                    LangChip(lang.englishName, fg, selected) {
                        if (picking == "source") { source = lang; settings.source = lang }
                        else { target = lang; settings.target = lang }
                        picking = null
                        languageVersion++
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(fg.copy(alpha = 0.08f))
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val shown = when {
                locked -> "Translation is off in password fields"
                translated.isNotEmpty() -> translated
                message != null -> message!!
                busy -> "Translating…"
                else -> "Type, then pause to see the translation"
            }
            Text(
                shown,
                modifier = Modifier.weight(1f),
                color = if (translated.isNotEmpty()) fg else fg.copy(alpha = 0.6f),
                fontSize = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (needsPackHelp) {
                Text(
                    "Open", color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onOpenSettings() }.padding(8.dp)
                )
            }
            if (translated.isNotEmpty()) {
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF4F7CFF))
                        .clickable { justInserted = true; onInsert(original, translated); translated = ""; original = "" },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Check, contentDescription = "Insert translation", tint = Color.White, modifier = Modifier.size(22.dp)) }
            }
        }
    }
}

@Composable
private fun LangChip(text: String, fg: Color, selected: Boolean = false, onClick: () -> Unit) {
    Text(
        text,
        color = fg,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0x554F7CFF) else fg.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}
