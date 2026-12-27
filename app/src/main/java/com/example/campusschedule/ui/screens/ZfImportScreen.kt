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
import com.example.campusschedule.domain.GradeRules
import com.example.campusschedule.domain.ZfGradeParser
import com.example.campusschedule.domain.ZfScheduleParser
import com.example.campusschedule.model.Course
import com.example.campusschedule.model.GradeRecord
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.OriginHeader
import com.example.campusschedule.ui.components.PressSpec
import com.example.campusschedule.ui.components.OriginPrimaryButton
import com.example.campusschedule.ui.components.pressScale
import com.example.campusschedule.ui.components.rememberInteraction
import com.example.campusschedule.ui.theme.Origin
import kotlinx.coroutines.launch
import org.json.JSONObject

private const val TAG = "ZfImport"

/** 教务系统入口：正方 jwglxt 学生课表查询页（与鸿蒙版一致） */
private const val ZF_ENTRY_URL =
    "https://jw.unn.edu.cn/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N253508&layout=default"
private const val ZF_GNMKDM = "N253508"

/** 成绩查询模块功能码：cjcx_cxDgXscj.html?gnmkdm=N305005 */
private const val ZF_GRADE_GNMKDM = "N305005"

/** 页面状态集中在普通类里，供 JS 桥（后台线程）回调时安全更新 Compose 状态 */
private class ZfImportUiState {
    var statusText by mutableStateOf("请在下方使用学号与密码登录教务系统")
    var errorText by mutableStateOf("")
    var fieldHint by mutableStateOf("")
    var parsedCourses by mutableStateOf<List<Course>?>(null)
    var parsedGrades by mutableStateOf<List<GradeRecord>?>(null)
    var gradeErrorText by mutableStateOf("")
    var gradeFieldHint by mutableStateOf("")

    fun handlePayload(payload: String) {
        try {
            val wrapper = JSONObject(payload)
            val kb = wrapper.optString("kb", "")
            val xnm = wrapper.optString("xnm", "")
            val xqm = wrapper.optString("xqm", "")
            val gradesRaw = wrapper.optString("grades", "")
            val gradeFetchError = wrapper.optString("gradeError", "")
            val batches = wrapper.optJSONArray("gradeBatches")
            Log.i(
                TAG,
                "正方回传 kb=${kb.length} 字节 学期=$xnm-$xqm 成绩批次=${batches?.length() ?: -1}"
            )

            val courses = ZfScheduleParser.parseZfSchedule(kb)
            if (courses == null) {
                fieldHint = ZfScheduleParser.describeZfFields(kb)
                errorText = "未解析到课程：可能未登录，或学期参数不匹配"
                parsedCourses = null
            } else {
                Log.i(
                    TAG,
                    "课表解析 ${courses.size} 条，周次样本: ${ZfScheduleParser.describeWeekSamples(kb)}"
                )
                parsedCourses = courses
                fieldHint = ""
                errorText = ""
            }

            var gradeError = ""
            var gradeHint = ""
            var grades: List<GradeRecord>? = null
            if (batches != null) {
                val all = mutableListOf<GradeRecord>()
                var okCount = 0
                var failCount = 0
                var firstFailRaw = ""
                var firstFailReason = ""
                for (i in 0 until batches.length()) {
                    val batch = batches.optJSONObject(i) ?: continue
                    val bXnm = batch.optString("xnm", xnm)
                    val bXqm = batch.optString("xqm", xqm)
                    val data = batch.optString("data", "")
                    val err = batch.optString("error", "")
                    if (err.isNotBlank()) {
                        failCount++
                        if (firstFailReason.isEmpty()) firstFailReason = err
                        continue
                    }
                    val parsed = ZfGradeParser.parseZfGrades(data, bXnm, bXqm)
                    if (parsed == null) {
                        failCount++
                        if (firstFailRaw.isEmpty()) firstFailRaw = data
                        continue
                    }
                    okCount++
                    all.addAll(parsed)
                }
                if (okCount == 0 && failCount > 0) {
                    grades = null
                    if (firstFailRaw.isNotBlank()) {
                        gradeHint = ZfGradeParser.describeZfFields(firstFailRaw)
                        gradeError = "成绩未解析：成绩接口字段可能与预期不同"
                    } else {
                        gradeError = "成绩请求失败：${firstFailReason.ifBlank { "网络异常" }}"
                    }
                } else {
                    grades = all
                    if (failCount > 0) {
                        gradeError = "部分学期成绩获取失败（$failCount 个学期），已获取 ${all.size} 条"
                        if (firstFailRaw.isNotBlank()) {
                            gradeHint = ZfGradeParser.describeZfFields(firstFailRaw)
                        }
                    }
                }
            } else {
                grades = when {
                    gradeFetchError.isNotBlank() -> {
                        gradeError = "成绩请求失败：$gradeFetchError"
                        null
                    }
                    gradesRaw.isBlank() -> {
                        gradeError = "成绩未返回内容（可能登录态失效）"
                        null
                    }
                    else -> {
                        val parsed = ZfGradeParser.parseZfGrades(gradesRaw, xnm, xqm)
                        if (parsed == null) {
                            gradeHint = ZfGradeParser.describeZfFields(gradesRaw)
                            gradeError = "成绩未解析：成绩接口字段可能与预期不同"
                            null
                        } else {
                            gradeError = ""
                            parsed
                        }
                    }
                }
            }
            parsedGrades = grades
            gradeErrorText = gradeError
            gradeFieldHint = gradeHint

            val parts = mutableListOf<String>()
            if (courses != null) parts.add("课表 ${courses.size} 条")
            if (grades != null) {
                if (grades.isEmpty()) {
                    parts.add("暂无成绩记录")
                } else {
                    val termCount = grades.map { GradeRules.termKey(it) }.distinct().size
                    parts.add("成绩 ${grades.size} 条（$termCount 个学期）")
                }
            }
            statusText = if (parts.isEmpty()) {
                "未识别到数据，请确认已登录并处于课表或成绩查询页"
            } else {
                "识别到 " + parts.joinToString("、")
            }
        } catch (e: Exception) {
            errorText = "回传数据格式异常：${e.message}"
            parsedCourses = null
            parsedGrades = null
            gradeErrorText = ""
            gradeFieldHint = ""
            statusText = "识别失败"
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

/**
 * 注入脚本（与课表抓取同一技术模式）：
 * 仅在 /kbcx/ 或 /cjcx/ 页面执行；读取页面上学年/学期下拉选项与当前日期，
 * 带 Cookie 并发请求课表两个接口 + 账号下所有学年学期成绩接口（cjcx_cxXsgrcj, gnmkdm=N305005）。
 */
private fun buildInjectScript(): String = """
(function(){
  var href=location.href;
  if(href.indexOf('login_slogin')>=0){return 'zf-login';}
  var isKb=href.indexOf('/kbcx/')>=0;
  var isCj=href.indexOf('/cjcx/')>=0;
  if(!isKb && !isCj){return 'not-kb-page';}
  if(window.__zfStarted){return 'skip';}
  window.__zfStarted=true;
  function findSelect(sels){for(var i=0;i<sels.length;i++){var e=document.querySelector(sels[i]);if(e&&e.tagName==='SELECT'){return e;}}return null;}
  function optionValues(sel){var out=[];if(!sel||!sel.options){return out;}for(var i=0;i<sel.options.length;i++){var v=String(sel.options[i].value==null?'':sel.options[i].value).trim();if(v&&out.indexOf(v)<0){out.push(v);}}return out;}
  var xnmEl=findSelect(['#xnm_id','#xnm','select[name=xnm]']);
  var xqmEl=findSelect(['#xqm_id','#xqm','select[name=xqm]']);
  var domXnm=xnmEl&&xnmEl.value?String(xnmEl.value).trim():'';
  var domXqm=xqmEl&&xqmEl.value?String(xqmEl.value).trim():'';
  var d=new Date();var y=d.getFullYear();var m=d.getMonth()+1;
  var cur=(m>=8)?{xnm:String(y),xqm:'3'}:(m<=1?{xnm:String(y-1),xqm:'3'}:{xnm:String(y-1),xqm:'12'});
  function yearNum(v){var n=parseInt(v,10);return isNaN(n)?0:n;}
  var kbXnm,kbXqm;
  if(isCj){kbXnm=cur.xnm;kbXqm=cur.xqm;} else {kbXnm=domXnm||cur.xnm;kbXqm=domXqm||cur.xqm;}
  // 学年列表：页面下拉选项 + 当前学年往前共 6 个学年，覆盖往届/过往学期
  var xnmSet={};
  var domYears=optionValues(xnmEl).filter(function(v){return /^\d{4}/.test(v);});
  for(var i=0;i<domYears.length;i++){xnmSet[domYears[i]]=1;}
  var curYear=yearNum(cur.xnm)||y;
  for(var i=0;i<6;i++){xnmSet[String(curYear-i)]=1;}
  var xnmList=Object.keys(xnmSet).sort(function(a,b){return yearNum(b)-yearNum(a);}).slice(0,8);
  // 学期代码列表：优先用页面下拉选项（兼容各校编码），否则用正方常规 3/12
  var xqmSet={};
  var domTerms=optionValues(xqmEl).filter(function(v){return /^\d+$/.test(v);});
  for(var i=0;i<domTerms.length;i++){xqmSet[domTerms[i]]=1;}
  if(domTerms.length===0){xqmSet['3']=1;xqmSet['12']=1;}
  if(cur.xqm){xqmSet[cur.xqm]=1;}
  var xqmList=Object.keys(xqmSet).sort(function(a,b){return Number(a)-Number(b);});
  var seen={};var pairs=[];
  function addPair(a,b){if(!a||!b){return;}var k=a+'|'+b;if(seen[k]){return;}seen[k]=1;pairs.push({xnm:a,xqm:b});}
  addPair(domXnm||cur.xnm,domXqm||cur.xqm);
  addPair(cur.xnm,cur.xqm);
  for(var i=0;i<xnmList.length;i++){for(var j=0;j<xqmList.length;j++){addPair(xnmList[i],xqmList[j]);}}
  function post(u,b){return fetch(u,{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded;charset=UTF-8','X-Requested-With':'XMLHttpRequest'},body:b,credentials:'include'}).then(function(r){return r.text();});}
  var gradeUrl='/cjcx/cjcx_cxXsgrcj.html?doType=query&gnmkdm=$ZF_GRADE_GNMKDM';
  function gradeBody(a,b){return 'xnm='+encodeURIComponent(a)+'&xqm='+encodeURIComponent(b)+'&_search=false&nd='+Date.now()+'&queryModel.showCount=100&queryModel.currentPage=1&queryModel.sortName=&queryModel.sortOrder=asc&time=0';}
  var gradePromises=pairs.map(function(p){
    return post(gradeUrl,gradeBody(p.xnm,p.xqm)).then(function(t){return {xnm:p.xnm,xqm:p.xqm,data:t};}).catch(function(e){return {xnm:p.xnm,xqm:p.xqm,data:'',error:String(e)};});
  });
  Promise.all([
    post('/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=$ZF_GNMKDM','xnm='+encodeURIComponent(kbXnm)+'&xqm='+encodeURIComponent(kbXqm)+'&kzlx=ck&xsdm='),
    post('/kbcx/xskbcx_cxRjc.html?gnmkdm=$ZF_GNMKDM','xnm='+encodeURIComponent(kbXnm)+'&xqm='+encodeURIComponent(kbXqm)+'&kzlx=ck'),
    Promise.all(gradePromises)
  ]).then(function(r){
    if(typeof zfBridge!=='undefined'){zfBridge.deliverSchedule(JSON.stringify({kb:r[0],rjc:r[1],gradeBatches:r[2],xnm:domXnm||cur.xnm,xqm:domXqm||cur.xqm}));}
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
    val interaction = rememberInteraction()
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = RoundedCornerShape(23.dp),
        color = if (primary) Origin.Blue else Color.White,
        border = if (primary) null else BorderStroke(1.dp, Origin.Line),
        modifier = modifier.height(46.dp).pressScale(interaction, PressSpec.BUTTON, enabled)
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
                    uiState.statusText = "正在读取课表与成绩…"
                    uiState.errorText = ""
                    uiState.gradeErrorText = ""
                }
                "not-kb-page" -> {
                    uiState.statusText = "登录后请进入「信息查询 → 学生课表查询」或「成绩查询」页面"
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
                subtitle = "使用学号密码登录后同时识别课表与各学期成绩",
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
                            text = "课表字段: ${uiState.fieldHint}",
                            fontSize = 10.sp,
                            color = Origin.Sub,
                            maxLines = 2
                        )
                    }
                    if (uiState.gradeErrorText.isNotEmpty()) {
                        Text(
                            text = uiState.gradeErrorText,
                            fontSize = 12.sp,
                            color = Origin.Warm
                        )
                    }
                    if (uiState.gradeFieldHint.isNotEmpty()) {
                        Text(
                            text = "成绩字段: ${uiState.gradeFieldHint}",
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
                val coursesNow = uiState.parsedCourses
                val gradesNow = uiState.parsedGrades
                if (coursesNow == null && gradesNow == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val rememberInteraction = rememberInteraction()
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
                            modifier = Modifier.size(24.dp).pressScale(rememberInteraction, PressSpec.CHIP)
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
                                uiState.gradeErrorText = ""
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
                    val summary = buildList {
                        if (coursesNow != null) add("${coursesNow.size} 条课程记录")
                        if (gradesNow != null) {
                            if (gradesNow.isEmpty()) {
                                add("暂无成绩记录")
                            } else {
                                val termCount = gradesNow.map { GradeRules.termKey(it) }.distinct().size
                                add("${gradesNow.size} 条成绩记录（$termCount 个学期）")
                            }
                        }
                    }.joinToString("、")
                    Text(
                        text = "识别到 $summary",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Origin.Blue
                    )
                    if (coursesNow != null) {
                        val names = coursesNow.take(4).map { it.courseName }.joinToString("、")
                        Text(
                            text = "课程：$names${if (coursesNow.size > 4) " 等" else ""}",
                            fontSize = 12.sp,
                            color = Origin.Sub,
                            maxLines = 2
                        )
                    }
                    if (gradesNow != null && gradesNow.isNotEmpty()) {
                        val gradePreview = gradesNow.take(4).joinToString("、") {
                            "${it.courseName} ${GradeRules.scoreDisplay(it)}"
                        }
                        Text(
                            text = "成绩：$gradePreview${if (gradesNow.size > 4) " 等" else ""}",
                            fontSize = 12.sp,
                            color = Origin.Sub,
                            maxLines = 2
                        )
                    }
                    if (uiState.gradeErrorText.isNotEmpty()) {
                        Text(
                            text = uiState.gradeErrorText,
                            fontSize = 11.sp,
                            color = Origin.Warm
                        )
                    }
                    val hasAnything = coursesNow != null || !gradesNow.isNullOrEmpty()
                    if (hasAnything) {
                        Text(
                            text = "确认后将同时替换当前课表与成绩（分别入库）；暂无成绩记录时不会清空已有成绩。",
                            fontSize = 11.sp,
                            color = Origin.Faint,
                            lineHeight = 16.sp
                        )
                        val buttonText = when {
                            coursesNow != null && !gradesNow.isNullOrEmpty() -> "确认导入课表与成绩"
                            coursesNow != null -> "确认导入课表"
                            else -> "确认导入成绩"
                        }
                        OriginPrimaryButton(
                            text = if (importing) "导入中…" else buttonText,
                            enabled = !importing,
                            onClick = {
                                if (importing) return@OriginPrimaryButton
                                importing = true
                                scope.launch {
                                    try {
                                        val coursesToImport = uiState.parsedCourses
                                        val gradesToImport = uiState.parsedGrades?.takeIf { it.isNotEmpty() }
                                        vm.importZfData(coursesToImport, gradesToImport)
                                        val msg = buildString {
                                            append("已导入")
                                            coursesToImport?.let { append(" ${it.size} 条课程") }
                                            gradesToImport?.let { g -> append("、${g.size} 条成绩") }
                                        }
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        onBack()
                                    } catch (e: Exception) {
                                        uiState.errorText = "导入失败，已回滚：${e.message}"
                                    } finally {
                                        importing = false
                                    }
                                }
                            }
                        )
                    } else {
                        Text(
                            text = "没有可导入的数据：本次未解析到课表，也暂无成绩记录。",
                            fontSize = 12.sp,
                            color = Origin.Warm
                        )
                    }
                }
            }
        }
    }
}
