package com.example.furnexa.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Furniture3DViewerScreen(
    furnitureName: String,
    modelUrl: String,
    onBack: () -> Unit
) {
    var isLoading by remember { mutableStateOf(true) }
    var hasError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Use exact modelUrl without silent hacks
    val exactUrl = remember(modelUrl) { modelUrl.trim() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("3D View: $furnitureName") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (exactUrl.isBlank()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = "No 3D model available for this item.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onBack) {
                            Text("Go Back")
                        }
                    }
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                allowFileAccess = true
                                allowContentAccess = true
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                    consoleMessage?.let {
                                        val msg = it.message()
                                        Log.d(
                                            "FURNEXA_3D_CONSOLE",
                                            "JS Console: $msg (Line ${it.lineNumber()} of ${it.sourceId()})"
                                        )
                                        if (msg.contains("MODEL_ERROR")) {
                                            hasError = true
                                            errorMessage = msg
                                            isLoading = false
                                        } else if (msg.contains("MODEL_LOADED")) {
                                            isLoading = false
                                            hasError = false
                                        }
                                    }
                                    return true
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    Log.d(
                                        "FURNEXA_3D_WEB",
                                        "Page finished loading for URL: $exactUrl"
                                    )
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        super.onReceivedError(view, request, error)
                                        Log.e(
                                            "FURNEXA_3D_WEB",
                                            "WebResourceError: ${error?.description} (Code ${error?.errorCode})"
                                        )
                                        isLoading = false
                                        hasError = true
                                        errorMessage = "HTTP Error: ${error?.description}"
                                    }
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val url = request?.url?.toString() ?: return false
                                    if (url.startsWith("intent://") || url.startsWith("market://") || url.startsWith(
                                            "https://arvr.google.com/"
                                        )
                                    ) {
                                        try {
                                            val intent = if (url.startsWith("intent://")) {
                                                Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                                            } else {
                                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            }
                                            intent.addCategory(Intent.CATEGORY_DEFAULT)
                                            ctx.startActivity(intent)
                                            return true
                                        } catch (e: ActivityNotFoundException) {
                                            try {
                                                if (url.startsWith("intent://")) {
                                                    val parsedIntent = Intent.parseUri(
                                                        url,
                                                        Intent.URI_INTENT_SCHEME
                                                    )
                                                    val fallbackUrl =
                                                        parsedIntent.getStringExtra("browser_fallback_url")
                                                    if (!fallbackUrl.isNullOrBlank()) {
                                                        ctx.startActivity(
                                                            Intent(
                                                                Intent.ACTION_VIEW,
                                                                Uri.parse(fallbackUrl)
                                                            )
                                                        )
                                                        return true
                                                    }
                                                }
                                            } catch (_: Exception) {
                                                // ignore
                                            }
                                            Toast.makeText(
                                                ctx,
                                                "Google Scene Viewer / AR is not available on this device.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                            return true
                                        } catch (e: Exception) {
                                            Toast.makeText(
                                                ctx,
                                                "Unable to launch 3D AR view: ${e.localizedMessage}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            return true
                                        }
                                    }
                                    return false
                                }
                            }

                            val htmlContent = """
                                <!DOCTYPE html>
                                <html>
                                <head>
                                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                                    <script type="module" src="https://ajax.googleapis.com/ajax/libs/model-viewer/3.4.0/model-viewer.min.js"></script>
                                    <style>
                                        body, html { margin: 0; width: 100%; height: 100%; background: #f0f0f0; overflow: hidden; }
                                        model-viewer { width: 100%; height: 100%; background-color: #f8f9fa; }
                                    </style>
                                </head>
                                <body>
                                    <model-viewer id="viewer" src="$exactUrl" alt="$furnitureName" auto-rotate camera-controls shadow-intensity="1" ar></model-viewer>
                                    <script>
                                        const viewer = document.getElementById('viewer');
                                        viewer.addEventListener('load', () => {
                                            console.log("MODEL_LOADED: $exactUrl");
                                        });
                                        viewer.addEventListener('error', (event) => {
                                            console.error("MODEL_ERROR: " + JSON.stringify(event.detail));
                                        });
                                        viewer.addEventListener('progress', (event) => {
                                            console.log("MODEL_PROGRESS: " + event.detail.totalProgress);
                                        });
                                    </script>
                                </body>
                                </html>
                            """.trimIndent()

                            loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                if (hasError) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Failed to load 3D model: ${errorMessage ?: "Unknown error"}",
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(onClick = {
                                    isLoading = true; hasError = false; errorMessage = null
                                }) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
