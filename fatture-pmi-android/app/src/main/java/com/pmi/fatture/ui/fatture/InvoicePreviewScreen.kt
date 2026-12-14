package com.pmi.fatture.ui.fatture

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.pmi.fatture.ui.common.ErrorText
import com.pmi.fatture.ui.common.LoadingBox
import com.pmi.fatture.ui.common.ScreenScaffold

@Composable
fun InvoicePreviewScreen(vm: InvoicePreviewViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.load() }

    ScreenScaffold(title = vm.title, onBack = onBack) { padding ->
        when {
            vm.loading && vm.html == null -> LoadingBox()
            vm.error != null && vm.html == null -> {
                Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                    ErrorText(vm.error)
                }
            }
            else -> {
                Column(Modifier.fillMaxSize().padding(padding)) {
                    if (vm.errors.isNotEmpty()) {
                        Card(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    "Convalida FatturaPA",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyColumn(Modifier.height((vm.errors.size * 28).coerceAtMost(140).dp)) {
                                    items(vm.errors) { msg ->
                                        Text(
                                            "• $msg",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                    val html = vm.html
                    if (html != null) {
                        InvoiceHtmlWebView(html = html, modifier = Modifier.fillMaxSize().weight(1f))
                    } else {
                        ErrorText(vm.error ?: "Anteprima non disponibile.")
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoiceHtmlWebView(html: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                webViewClient = WebViewClient()
                settings.javaScriptEnabled = false
                settings.domStorageEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        }
    )
}
