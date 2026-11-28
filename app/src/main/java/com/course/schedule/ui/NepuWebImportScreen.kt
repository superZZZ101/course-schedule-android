package com.course.schedule.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.course.schedule.web.NepuWebParser
import org.json.JSONObject

private const val INJECTED_HOOK_JS = """
(function() {
  if (window.__nepuHookInstalled) {
    try {
      if (window.NepuCourseBridge) {
        window.NepuCourseBridge.onTokenState(!!localStorage.getItem('Token'), location.href);
      }
    } catch (e) {}
    return;
  }
  window.__nepuHookInstalled = true;
  window.__nepuCaptured = { dataResp: null, indexResp: null };

  function notifyToken() {
    try {
      if (window.NepuCourseBridge) {
        var hasToken = !!localStorage.getItem('Token');
        window.NepuCourseBridge.onTokenState(hasToken, location.href);
      }
    } catch (e) {}
  }

  function recordResponse(url, text) {
    if (!url || !text) return;
    try {
      if (url.indexOf('/Studentkb/data') >= 0) {
        var parsed = JSON.parse(text);
        if (parsed && (parsed.code == 200 || parsed.code == 0) && parsed.kbList) {
          window.__nepuCaptured.dataResp = parsed;
          if (window.NepuCourseBridge) {
            window.NepuCourseBridge.onInterceptedApi('data', text);
          }
        }
      } else if (url.indexOf('/Studentkb/index') >= 0) {
        var parsedIdx = JSON.parse(text);
        if (parsedIdx && (parsedIdx.code == 200 || parsedIdx.code == 0)) {
          window.__nepuCaptured.indexResp = parsedIdx;
          if (window.NepuCourseBridge) {
            window.NepuCourseBridge.onInterceptedApi('index', text);
          }
        }
      }
    } catch (e) {}
  }

  // Hook XMLHttpRequest (used by axios in entss_app)
  var origOpen = XMLHttpRequest.prototype.open;
  var origSend = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.open = function(method, url) {
    this.__nepuUrl = typeof url === 'string' ? url : String(url || '');
    return origOpen.apply(this, arguments);
  };
  XMLHttpRequest.prototype.send = function() {
    this.addEventListener('load', function() {
      try {
        if (this.status === 200 && this.__nepuUrl && this.__nepuUrl.indexOf('Studentkb') >= 0) {
          recordResponse(this.__nepuUrl, this.responseText);
        }
        if (this.__nepuUrl && (this.__nepuUrl.indexOf('login') >= 0 || this.__nepuUrl.indexOf('getInfo') >= 0)) {
          setTimeout(notifyToken, 200);
        }
      } catch (e) {}
    });
    return origSend.apply(this, arguments);
  };

  // Hook fetch as fallback
  if (window.fetch) {
    var origFetch = window.fetch;
    window.fetch = function(input, init) {
      var reqUrl = typeof input === 'string' ? input : (input && input.url ? input.url : '');
      return origFetch.apply(this, arguments).then(function(resp) {
        if (reqUrl.indexOf('Studentkb') >= 0) {
          resp.clone().text().then(function(t) { recordResponse(reqUrl, t); }).catch(function(){});
        }
        return resp;
      });
    };
  }

  // Periodically sync token/route status to Android
  notifyToken();
  setInterval(notifyToken, 1200);

  // Triggered when user taps "一键读取课表"
  window.__nepuFetchTimetable = function() {
    var token = localStorage.getItem('Token') || '';
    var headers = { 'Content-Type': 'application/json;charset=utf-8' };
    if (token) headers['token'] = token;

    if (!token && !window.__nepuCaptured.dataResp && !window.__nepuCaptured.indexResp) {
      if (window.NepuCourseBridge) {
        window.NepuCourseBridge.onFetchError('尚未检测到登录凭证，请先在页面中完成登录');
      }
      return;
    }

    function postApi(path, bodyObj) {
      return fetch(path, {
        method: 'POST',
        headers: headers,
        credentials: 'include',
        body: JSON.stringify(bodyObj)
      }).then(function(r) { return r.json(); }).catch(function() { return null; });
    }

    Promise.all([
      postApi('/dev-api/appapi/Studentkb/data', { teadm: null }),
      postApi('/dev-api/appapi/Studentkb/index', { zc: 'all', jc: '', teadm: null })
    ]).then(function(results) {
      var dataResp = results[0] || window.__nepuCaptured.dataResp;
      var indexResp = results[1] || window.__nepuCaptured.indexResp;

      if (!dataResp && !indexResp) {
        if (window.NepuCourseBridge) {
          window.NepuCourseBridge.onFetchError('请求教务课表接口失败，请确认网络正常且已登录');
        }
        return;
      }

      var payload = {
        dataResp: dataResp,
        indexResp: indexResp,
        sourceUrl: location.href
      };
      if (window.NepuCourseBridge) {
        window.NepuCourseBridge.onFetchResult(JSON.stringify(payload));
      }
    }).catch(function(err) {
      if (window.NepuCourseBridge) {
        window.NepuCourseBridge.onFetchError('读取课表出错：' + (err && err.message ? err.message : String(err)));
      }
    });
  };
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NepuWebImportScreen(
    initialUrl: String = NepuWebParser.DEFAULT_TIMETABLE_URL,
    onClose: () -> Unit,
    onPayloadCaptured: (rawCombinedJson: String) -> Unit,
    onShowError: (message: String) -> Unit
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var isLoggedIn by remember { mutableStateOf(false) }
    var hasInterceptedData by remember { mutableStateOf(false) }
    var isFetching by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }

    // Keep latest passively intercepted responses in Kotlin too
    val capturedDataRef = remember { mutableStateOf<String?>(null) }
    val capturedIndexRef = remember { mutableStateOf<String?>(null) }

    val jsBridge = remember {
        object {
            @JavascriptInterface
            fun onTokenState(hasToken: Boolean, url: String) {
                mainHandler.post {
                    isLoggedIn = hasToken
                    if (url.isNotBlank()) currentUrl = url
                }
            }

            @JavascriptInterface
            fun onInterceptedApi(endpoint: String, responseText: String) {
                mainHandler.post {
                    if (endpoint == "data") capturedDataRef.value = responseText
                    if (endpoint == "index") capturedIndexRef.value = responseText
                    hasInterceptedData = true
                    isLoggedIn = true
                }
            }

            @JavascriptInterface
            fun onFetchResult(combinedJson: String) {
                mainHandler.post {
                    isFetching = false
                    onPayloadCaptured(combinedJson)
                }
            }

            @JavascriptInterface
            fun onFetchError(message: String) {
                mainHandler.post {
                    isFetching = false
                    onShowError(message)
                }
            }
        }
    }

    BackHandler(enabled = true) {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimetableColors.BgTop)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
    ) {
        // Top Navigation Bar
        Surface(
            color = Color.White,
            shadowElevation = 2.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = TimetableColors.TextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "教务系统导入课表",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TimetableColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentUrl,
                            fontSize = 11.sp,
                            color = TimetableColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { showUrlDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = "粘贴课表链接",
                            tint = TimetableColors.TextPrimary
                        )
                    }
                    IconButton(onClick = { webViewRef?.reload() }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "刷新",
                            tint = TimetableColors.TextPrimary
                        )
                    }
                }
                if (pageProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { pageProgress / 100f },
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = TimetableColors.AccentPrimary
                    )
                }
            }
        }

        // Embedded WebView loading jwcwx.nepu.edu.cn
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        webViewRef = this
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            cacheMode = WebSettings.LOAD_DEFAULT
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                        }

                        addJavascriptInterface(jsBridge, "NepuCourseBridge")

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val url = request?.url?.toString() ?: return null
                                // Prevent dead-end redirect to open.weixin.qq.com ("请在企业微信客户端打开链接")
                                // by signaling qydlym="1" so the official NEPU password & CAS login page renders.
                                if (url.contains("/appapi/appwxauth")) {
                                    val json = """{"msg":"app_retrun_success_public","code":200,"redirect_uri":"","qydlym":"1"}"""
                                    return WebResourceResponse(
                                        "application/json",
                                        "UTF-8",
                                        200,
                                        "OK",
                                        mapOf("Access-Control-Allow-Origin" to "*"),
                                        ByteArrayInputStream(json.toByteArray(Charsets.UTF_8))
                                    )
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val url = request?.url?.toString() ?: return false
                                if (url.contains("open.weixin.qq.com/connect/oauth2/authorize")) {
                                    view?.loadUrl("http://jwcwx.nepu.edu.cn/#/login?redirect=/appTimetable")
                                    return true
                                }
                                return !(url.startsWith("http://") || url.startsWith("https://"))
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                if (!url.isNullOrBlank()) currentUrl = url
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) currentUrl = url
                                view?.evaluateJavascript(INJECTED_HOOK_JS, null)
                            }
                        }

                        loadUrl(initialUrl)
                    }
                }
            )
        }

        // Bottom Status & One-Tap Fetch Action Bar
        Surface(
            color = Color.White,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    hasInterceptedData -> Color(0xFF2CB67D)
                                    isLoggedIn -> TimetableColors.AccentPrimary
                                    else -> Color(0xFFE6A23C)
                                }
                            )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            hasInterceptedData -> "已自动捕获教务课表数据，点击下方按钮立即导入"
                            isLoggedIn -> "已登录教务系统，可一键读取全学期课表"
                            else -> "请在上方登录教务账号，或点击右上角粘贴微信课表链接"
                        },
                        fontSize = 12.5.sp,
                        color = TimetableColors.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            webViewRef?.loadUrl(NepuWebParser.DEFAULT_TIMETABLE_URL)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.9f)
                    ) {
                        Text("打开课表页", fontSize = 13.5.sp, color = TimetableColors.TextPrimary)
                    }

                    Button(
                        onClick = {
                            // If we already passively intercepted Studentkb/data, we can still fetch fresh or use captured
                            val wv = webViewRef
                            if (wv != null) {
                                isFetching = true
                                wv.evaluateJavascript(INJECTED_HOOK_JS, null)
                                wv.evaluateJavascript("window.__nepuFetchTimetable && window.__nepuFetchTimetable();", null)
                            } else if (capturedDataRef.value != null || capturedIndexRef.value != null) {
                                val combined = JSONObject().apply {
                                    capturedDataRef.value?.let { put("dataResp", JSONObject(it)) }
                                    capturedIndexRef.value?.let { put("indexResp", JSONObject(it)) }
                                }.toString()
                                onPayloadCaptured(combined)
                            }
                        },
                        enabled = !isFetching,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLoggedIn || hasInterceptedData) {
                                TimetableColors.AccentPrimary
                            } else {
                                Color(0xFF8B95B0)
                            }
                        ),
                        modifier = Modifier.weight(1.4f)
                    ) {
                        if (isFetching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("正在读取...", fontSize = 14.sp)
                        } else {
                            Icon(Icons.Rounded.CloudDownload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("一键读取课表", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }

    if (showUrlDialog) {
        var urlInput by remember { mutableStateOf(currentUrl) }
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            containerColor = TimetableColors.SheetSurface,
            title = { Text("输入 / 粘贴教务课表链接", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "可直接粘贴微信中复制的东北石油大学教务课表链接（支持携带 code / state 自动免密登录）",
                        fontSize = 12.5.sp,
                        color = TimetableColors.TextSecondary,
                        lineHeight = 18.sp
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("网页地址") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = urlInput.trim()
                        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                            showUrlDialog = false
                            currentUrl = trimmed
                            webViewRef?.loadUrl(trimmed)
                        } else {
                            onShowError("请输入有效的 http:// 或 https:// 网址")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TimetableColors.AccentPrimary)
                ) {
                    Text("打开")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUrlDialog = false }) { Text("取消") }
            }
        )
    }
}
