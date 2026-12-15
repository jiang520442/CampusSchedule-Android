package com.example.campusschedule.ui.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.campusschedule.domain.ZfScheduleParser
import com.example.campusschedule.model.Course
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.OriginHeader
import com.example.campusschedule.ui.components.OriginPrimaryButton
import com.example.campusschedule.ui.theme.Origin
import kotlinx.coroutines.launch
import org.json.JSONObject

private const val TAG = "ZfImport"

/** 教务系统入口：正方 jwglxt 学生课表查询页（与鸿蒙版一致） */
private const val ZF_ENTRY_URL =
    "https://jw.unn.edu.cn/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N253508&layout=default"
private const val ZF_GNMKDM = "N253508"

/** 页面状态集中在普通类里，供 JS 桥（后台线程）回调时安全更新 Compose 状态 */
private class ZfImportUiState {
    var statusText by mutableStateOf("请在下方使用学号与密码登录教务系统")
    var errorText by mutableStateOf("")
    var fieldHint by mutableStateOf("")
    var parsedCourses by mutableStateOf<List<Course>?>(null)

    fun handlePayload(payload: String) {
        try {
            val wrapper = JSONObject(payload)
            val kb = wrapper.optString("kb", "")
            val xnm = wrapper.optString("xnm", "")
            val xqm = wrapper.optString("xqm", "")
            Log.i(TAG, "正方课表回传 kb=${kb.length} 字节 学期=$xnm-$xqm")
            val courses = ZfScheduleParser.parseZfSchedule(kb)
            if (courses == null) {
                fieldHint = ZfScheduleParser.describeZfFields(kb)
                errorText = "未解析到课程：可能未登录，或学期参数不匹配"
                parsedCourses = null
            } else {
                parsedCourses = courses
                fieldHint = ""
                errorText = ""
                statusText = "识别到 ${courses.size} 条课程记录"
            }
        } catch (e: Exception) {
            errorText = "回传数据格式异常：${e.message}"
            parsedCourses = null
        }
    }
}

/** 注册给网页的原生桥：网页里通过 window.zfBridge.deliverSchedule(...) 回传数据
 *  注意：类与方法必须是 public，WebView 反射调用非 public 类会抛 IllegalAccessException */
class ZfJsBridge(
    private val onPayload: (String) -> Unit,
    private val onFailure: (String) -> Unit
) {
    @JavascriptInterface
    fun deliverSchedule(payload: String) {
        onPayload(payload)
    }

    @JavascriptInterface
    fun reportFailure(message: String) {
        onFailure(message)
    }
}

/** 注入脚本：与鸿蒙版逻辑一致（仅 /kbcx/ 页面执行，读学期参数，带 Cookie 请求两个接口） */
private fun buildInjectScript(): String = """
(function(){
  var href=location.href;
  if(href.indexOf('login_slogin')>=0){return 'zf-login';}
  if(href.indexOf('/kbcx/')<0){return 'not-kb-page';}
  if(window.__zfStarted){return 'skip';}
  window.__zfStarted=true;
  function val(s){var e=document.querySelector(s);return e&&e.value?e.value:'';}
  var xnm=val('#xnm_id')||val('select[name=xnm]')||val('#xnm');
  var xqm=val('#xqm_id')||val('select[name=xqm]')||val('#xqm');
  if(!xnm){xnm=String(new Date().getFullYear());}
  if(!xqm){xqm='3';}
  function post(u,b){return fetch(u,{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded;charset=UTF-8','X-Requested-With':'XMLHttpRequest'},body:b,credentials:'include'}).then(function(r){return r.text();});}
  Promise.all([
    post('/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=$ZF_GNMKDM','xnm='+xnm+'&xqm='+xqm+'&kzlx=ck&xsdm='),
    post('/kbcx/xskbcx_cxRjc.html?gnmkdm=$ZF_GNMKDM','xnm='+xnm+'&xqm='+xqm+'&kzlx=ck')
  ]).then(function(r){
    if(typeof zfBridge!=='undefined'){zfBridge.deliverSchedule(JSON.stringify({kb:r[0],rjc:r[1],xnm:xnm,xqm:xqm}));}
  }).catch(function(e){
    if(typeof zfBridge!=='undefined'){zfBridge.reportFailure(String(e));}
  });
  return 'started';
})();
""".trimIndent()

@Composable
private fun ZfPillButton(
    text: String,
    primary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(23.dp),
        color = if (primary) Origin.Blue else Color.White,
        border = if (primary) null else BorderStroke(1.dp, Origin.Line),
        modifier = modifier.height(46.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    primary && enabled -> Color.White
                    primary -> Color.White.copy(alpha = 0.6f)
                    enabled -> Origin.Blue
                    else -> Origin.Faint
                }
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ZfImportScreen(
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rememberAccount by vm.rememberZfAccount.collectAsState()

    val uiState = remember { ZfImportUiState() }
    var importing by remember { mutableStateOf(false) }
    var pageReady by remember { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val bridge = remember {
        ZfJsBridge(
            onPayload = { payload -> mainHandler.post { uiState.handlePayload(payload) } },
            onFailure = { message -> mainHandler.post { uiState.errorText = "请求失败：$message" } }
        )
    }

    fun injectFetch(view: WebView?) {
        view ?: return
        view.evaluateJavascript("window.__zfStarted=false;", null)
        view.evaluateJavascript(buildInjectScript()) { raw ->
            val value = raw?.trim('"') ?: ""
            when (value) {
                "zf-login" -> {
                    uiState.statusText = "请在下方使用学号与密码登录教务系统"
                    uiState.errorText = ""
                }
                "started" -> {
                    uiState.statusText = "正在读取课表…"
                    uiState.errorText = ""
                }
                "not-kb-page" -> {
                    uiState.statusText = "登录后请进入「信息查询 → 学生课表查询」页面"
                }
            }
        }
    }

    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            addJavascriptInterface(bridge, "zfBridge")
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    injectFetch(view)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    // 进入页面：读取「记住账密」状态；不记住则清掉登录态与缓存后再加载登录页
    LaunchedEffect(Unit) {
        val remember = vm.loadRememberZfAccount()
        if (!remember) {
            try {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
                webView.clearCache(true)
                webView.clearHistory()
                Log.i(TAG, "未勾选记住账密，已清除登录态与缓存")
            } catch (e: Exception) {
                Log.w(TAG, "清理登录态失败: ${e.message}")
            }
        } else {
            Log.i(TAG, "已勾选记住账密，保留登录态")
        }
        webView.loadUrl(ZF_ENTRY_URL)
        pageReady = true
    }

    Scaffold(
        containerColor = Origin.Bg,
        topBar = {
            OriginHeader(
                title = "从教务系统导入",
                subtitle = "使用学号密码登录后自动识别课表",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            // 状态条
            Surface(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 10.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                shadowElevation = 1.dp,
                border = BorderStroke(1.dp, Origin.Line.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(8.dp).clip(CircleShape).background(Origin.Blue)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.statusText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Origin.Ink
                        )
                    }
                    if (uiState.errorText.isNotEmpty()) {
                        Text(
                            text = uiState.errorText,
                            fontSize = 12.sp,
                            color = Origin.Danger
                        )
                    }
                    if (uiState.fieldHint.isNotEmpty()) {
                        Text(
                            text = "字段: ${uiState.fieldHint}",
                            fontSize = 10.sp,
                            color = Origin.Sub,
                            maxLines = 2
                        )
                    }
                }
            }

            // 教务系统 WebView，放在圆角白卡里
            Surface(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .weight(1f)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 1.dp,
                border = BorderStroke(1.dp, Origin.Line.copy(alpha = 0.6f))
            ) {
                AndroidView(
                    factory = { webView },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 底部操作区
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val parsed = uiState.parsedCourses
                if (parsed == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                scope.launch {
                                    vm.setRememberZfAccount(!rememberAccount)
                                    if (rememberAccount) {
                                        CookieManager.getInstance().removeAllCookies(null)
                                        CookieManager.getInstance().flush()
                                        webView.clearCache(true)
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = if (rememberAccount) Origin.Blue else Color.White,
                            border = BorderStroke(
                                1.5.dp,
                                if (rememberAccount) Origin.Blue else Color(0xFFC9D3E3)
                            ),
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (rememberAccount) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "已勾选",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "记住本次导入的账号和密码",
                            fontSize = 12.sp,
                            color = Origin.Sub
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ZfPillButton(
                            text = "重新识别",
                            primary = true,
                            enabled = pageReady,
                            onClick = {
                                uiState.errorText = ""
                                uiState.statusText = "正在重新识别…"
                                injectFetch(webView)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ZfPillButton(
                            text = "重新加载",
                            primary = false,
                            enabled = pageReady,
                            onClick = {
                                uiState.statusText = "已刷新页面"
                                webView.reload()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Text(
                        text = "识别到 ${parsed.size} 条课程记录",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Origin.Blue
                    )
                    val names = parsed.take(5).map { it.courseName }.joinToString("、")
                    Text(
                        text = "$names${if (parsed.size > 5) " 等" else ""}",
                        fontSize = 12.sp,
                        color = Origin.Sub,
                        maxLines = 2
                    )
                    Text(
                        text = "同一门课的多个时段会各自成条；无固定时段的课程（如网络课）不会导入。",
                        fontSize = 11.sp,
                        color = Origin.Faint
                    )
                    OriginPrimaryButton(
                        text = if (importing) "导入中…" else "确认导入",
                        enabled = !importing,
                        onClick = {
                            if (importing) return@OriginPrimaryButton
                            importing = true
                            scope.launch {
                                try {
                                    vm.importZfCourses(parsed)
                                    Toast.makeText(context, "已导入 ${parsed.size} 条课程记录", Toast.LENGTH_SHORT).show()
                                    onBack()
                                } catch (e: Exception) {
                                    uiState.errorText = "导入失败，已回滚：${e.message}"
                                } finally {
                                    importing = false
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
