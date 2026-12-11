package com.minispace.app

import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment

class BrowserActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialUrl = intent.getStringExtra(EXTRA_URL) ?: "https://www.google.com"
        setContent { MiniSpaceBrowser(initialUrl) }
    }

    companion object {
        const val EXTRA_URL = "browser_url"
    }
}

@Composable
private fun MiniSpaceBrowser(initialUrl: String) {
    var address by remember { mutableStateOf(initialUrl) }
    val webView = remember { mutableStateOf<WebView?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current

    fun navigate(input: String) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        val destination = when {
            trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("http://") -> "https://${trimmed.removePrefix("http://")}"
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${UriEncode.encode(trimmed)}"
        }
        address = destination
        webView.value?.loadUrl(destination)
        keyboard?.hide()
    }

    MaterialTheme {
        Scaffold { insets ->
            Column(Modifier.fillMaxSize().padding(insets).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("Search or enter a website") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { navigate(address) })
                    )
                    Button(onClick = { navigate(address) }) { Text("Go") }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    listOf("Google" to "https://www.google.com", "YouTube" to "https://m.youtube.com",
                        "Wikipedia" to "https://www.wikipedia.org").forEach { (name, url) ->
                        AssistChip(onClick = { navigate(url) }, label = { Text(name) }, modifier = Modifier.padding(end = 5.dp))
                    }
                }
                AndroidView(
                    factory = { viewContext ->
                        WebView(viewContext).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: android.webkit.WebResourceRequest
                                ): Boolean {
                                    when (request.url.scheme) {
                                        "https" -> return false
                                        "http" -> view.loadUrl(request.url.toString().replaceFirst("http://", "https://"))
                                        else -> return true
                                    }
                                    return true
                                }

                                override fun onPageFinished(view: WebView, url: String) { address = url }
                            }
                            webView.value = this
                            loadUrl(initialUrl)
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(onClick = { webView.value?.goBack() }) { Text("Back") }
                    TextButton(onClick = { webView.value?.goForward() }) { Text("Forward") }
                    TextButton(onClick = { webView.value?.reload() }) { Text("Refresh") }
                }
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            webView.value?.apply {
                stopLoading()
                destroy()
            }
        }
    }
}

private object UriEncode {
    fun encode(value: String): String = java.net.URLEncoder.encode(value, Charsets.UTF_8.name())
}
