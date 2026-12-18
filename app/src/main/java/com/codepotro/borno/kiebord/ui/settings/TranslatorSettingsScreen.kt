package com.codepotro.borno.kiebord.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codepotro.borno.feature.ime.translate.API_KEY_INFOS
import com.codepotro.borno.feature.ime.translate.MlKitTranslator
import com.codepotro.borno.feature.ime.translate.TranslationManager
import com.codepotro.borno.feature.ime.translate.TranslatorEngine
import com.codepotro.borno.feature.ime.translate.TranslatorLanguage
import com.codepotro.borno.feature.ime.translate.TranslatorSettings
import kotlinx.coroutines.launch

@Composable
private fun SettingsBox(content: @Composable () -> Unit) {
    val colors = LocalSettingsColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) { content() }
    }
}

@Composable
private fun SectionTitle(text: String, sub: String? = null) {
    val colors = LocalSettingsColors.current
    Text(text, color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    if (sub != null) {
        Spacer(Modifier.height(2.dp))
        Text(sub, color = colors.textSecondary, fontSize = 13.sp)
    }
    Spacer(Modifier.height(10.dp))
}

private fun engineEnabled(settings: TranslatorSettings, engine: TranslatorEngine): Boolean = when (engine) {
    TranslatorEngine.ML_KIT -> true
    TranslatorEngine.AUTOMATIC -> settings.anyKeyPresent()
    else -> settings.hasKey(engine)
}

@Composable
fun TranslatorSettingsScreen(onOpenApi: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalSettingsColors.current
    val settings = remember { TranslatorSettings.get(context) }
    val scope = rememberCoroutineScope()

    var engine by remember { mutableStateOf(settings.engine) }
    var source by remember { mutableStateOf(settings.source) }
    var target by remember { mutableStateOf(settings.target) }
    var picking by remember { mutableStateOf<String?>(null) }
    val packs = remember { mutableStateMapOf<TranslatorLanguage, String>() } // "yes" "no" "busy"

    LaunchedEffect(Unit) {
        TranslatorLanguage.values().forEach { lang ->
            packs[lang] = if (runCatching { MlKitTranslator.isPackDownloaded(lang) }.getOrDefault(false)) "yes" else "no"
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsBox {
            SectionTitle("অনুবাদ ইঞ্জিন", "ডিফল্ট: ML Kit (অফলাইন)। অনলাইন ইঞ্জিন চালু করতে আগে API পেজে key দিন।")
            TranslatorEngine.values().forEach { e ->
                val enabled = engineEnabled(settings, e)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (enabled) { engine = e; settings.engine = e }
                        else Toast.makeText(context, "আগে API key দিন", Toast.LENGTH_SHORT).show()
                    }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = engine == e, onClick = null, enabled = enabled)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            e.label,
                            color = if (enabled) colors.textPrimary else colors.textSecondary,
                            fontSize = 15.sp
                        )
                        if (!enabled) Text("আগে API key দিন", color = colors.textSecondary, fontSize = 12.sp)
                        if (e == TranslatorEngine.AUTOMATIC && enabled) {
                            Text("অনলাইনে key-ওয়ালা ইঞ্জিন, অফলাইন বা ব্যর্থ হলে ML Kit", color = colors.textSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = false, onClick = null, enabled = false)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Bergamot (অফলাইন, ওপেন-সোর্স)", color = colors.textSecondary, fontSize = 15.sp)
                    Text("পরের ধাপে আসছে", color = colors.textSecondary, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = onOpenApi, modifier = Modifier.fillMaxWidth()) { Text("API key দিন / যাচাই করুন") }
        }

        SettingsBox {
            SectionTitle("ডিফল্ট ভাষা")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { picking = "source" }, modifier = Modifier.weight(1f)) {
                    Text("থেকে: ${source.bengaliName}")
                }
                OutlinedButton(onClick = { picking = "target" }, modifier = Modifier.weight(1f)) {
                    Text("এ: ${target.bengaliName}")
                }
            }
        }

        SettingsBox {
            SectionTitle("অফলাইন ভাষা প্যাক", "ML Kit অফলাইনে অনুবাদ করতে প্যাক লাগে (প্রতিটি প্রায় ৩০ MB)। ইংরেজি আগে থেকেই আছে।")
            TranslatorLanguage.values().forEachIndexed { index, lang ->
                if (index > 0) HorizontalDivider(color = colors.divider)
                val state = packs[lang] ?: "busy"
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${lang.bengaliName} · ${lang.nativeName}", color = colors.textPrimary, fontSize = 15.sp)
                        Text(
                            when (state) { "yes" -> "ডাউনলোড করা আছে"; "busy" -> "অপেক্ষা করুন…"; else -> "ডাউনলোড করা নেই" },
                            color = colors.textSecondary, fontSize = 12.sp
                        )
                    }
                    if (lang != TranslatorLanguage.ENGLISH) {
                        if (state == "yes") {
                            TextButton(onClick = {
                                packs[lang] = "busy"
                                scope.launch {
                                    runCatching { MlKitTranslator.deletePack(lang) }
                                    packs[lang] = if (runCatching { MlKitTranslator.isPackDownloaded(lang) }.getOrDefault(false)) "yes" else "no"
                                }
                            }) { Text("মুছুন") }
                        } else if (state == "no") {
                            Button(onClick = {
                                packs[lang] = "busy"
                                scope.launch {
                                    val ok = runCatching { MlKitTranslator.downloadPack(lang) }.isSuccess
                                    packs[lang] = if (ok) "yes" else "no"
                                    if (!ok) Toast.makeText(context, "ডাউনলোড হয়নি, ইন্টারনেট দেখুন", Toast.LENGTH_SHORT).show()
                                }
                            }) { Text("ডাউনলোড") }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    picking?.let { which ->
        AlertDialog(
            onDismissRequest = { picking = null },
            confirmButton = { TextButton(onClick = { picking = null }) { Text("বন্ধ") } },
            title = { Text(if (which == "source") "যে ভাষা থেকে" else "যে ভাষায়") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TranslatorLanguage.values().forEach { lang ->
                        Text(
                            "${lang.bengaliName} · ${lang.nativeName}",
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (which == "source") { source = lang; settings.source = lang }
                                else { target = lang; settings.target = lang }
                                picking = null
                            }.padding(vertical = 10.dp),
                            fontSize = 16.sp
                        )
                    }
                }
            }
        )
    }
}

@Composable
fun ApiSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalSettingsColors.current
    val settings = remember { TranslatorSettings.get(context) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "key শুধু আপনার ফোনে থাকে। অনুবাদের সময় শুধু আপনার বাছাই করা ইঞ্জিনে পাঠানো হয়।",
            color = colors.textSecondary, fontSize = 13.sp
        )
        API_KEY_INFOS.forEach { info ->
            var key by remember { mutableStateOf(settings.apiKey(info.engine)) }
            var status by remember { mutableStateOf(if (settings.isVerified(info.engine)) "✓ যাচাই হয়েছে" else "") }
            var busy by remember { mutableStateOf(false) }
            SettingsBox {
                SectionTitle(info.title, info.note)
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it; settings.setApiKey(info.engine, it); status = "" },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.keyPageUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }) { Text("API key নিন") }
                    Button(enabled = key.isNotBlank() && !busy, onClick = {
                        busy = true; status = "যাচাই চলছে…"
                        scope.launch {
                            val r = TranslationManager.verifyKey(info.engine, key.trim())
                            busy = false
                            if (r.isSuccess) { settings.setVerified(info.engine, true); status = "✓ যাচাই হয়েছে" }
                            else { settings.setVerified(info.engine, false); status = "✗ কাজ করেনি: key বা ইন্টারনেট/বিলিং দেখুন" }
                        }
                    }) { Text("যাচাই করুন") }
                }
                if (status.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(status, color = colors.textSecondary, fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
