package com.example.campusschedule

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.OriginDock
import com.example.campusschedule.ui.components.SwipeTabContainer
import com.example.campusschedule.ui.screens.AboutScreen
import com.example.campusschedule.ui.screens.CourseDetailScreen
import com.example.campusschedule.ui.screens.CourseEditScreen
import com.example.campusschedule.ui.screens.GradesScreen
import com.example.campusschedule.ui.screens.ScheduleScreen
import com.example.campusschedule.ui.screens.SettingsScreen
import com.example.campusschedule.ui.screens.TaskCenterScreen
import com.example.campusschedule.ui.screens.TaskEditScreen
import com.example.campusschedule.ui.screens.TransferScreen
import com.example.campusschedule.ui.screens.ZfImportScreen
import com.example.campusschedule.ui.theme.CampusTheme
import com.example.campusschedule.ui.theme.GlassBackdrop
import com.example.campusschedule.ui.theme.SkinState

/** 顶层页面路由（与底部 Dock 的 0..3 项一一对应） */
private val TopRoutes = listOf("schedule", "tasks", "grades", "settings")

private fun tabIndexOf(route: String?): Int = TopRoutes.indexOf(route)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.parseColor("#F5F7FB")
        window.navigationBarColor = android.graphics.Color.parseColor("#F5F7FB")
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = true
        controller.isAppearanceLightNavigationBars = true
        setContent {
            CampusTheme {
                AppRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 每次回到前台按当前时间重排下一条提醒（对应鸿蒙版冷启动滚动重建）
        (application as CampusApp).requestReschedule()
    }
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun AppRoot() {
    val navController = rememberNavController()
    val vm: AppViewModel = viewModel()
    val glass = SkinState.isGlass
    val view = LocalView.current
    val tasks by vm.tasks.collectAsState()
    val pendingCount = tasks.count { !it.isDone }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val topIndex = tabIndexOf(backStackEntry?.destination?.route)

    // 离开顶层页时保留最后一次选中的索引，Dock 淡出动画期间胶囊不会跳回第 0 项
    var lastTopIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(topIndex) {
        if (topIndex >= 0) lastTopIndex = topIndex
    }

    // 皮肤切换柔光过渡：切换瞬间覆一层淡白 / 淡蓝薄雾并在 420ms 内淡出（只改绘制层，不重建页面状态）
    val veil = remember { Animatable(0f) }
    var firstSkin by remember { mutableStateOf(true) }
    LaunchedEffect(SkinState.skin) {
        if (firstSkin) {
            firstSkin = false
        } else {
            veil.snapTo(0.24f)
            veil.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
        }
    }

    // 系统栏底色跟随皮肤（仅视觉）：原版 #F5F7FB；毛玻璃版与页面渐变首尾同色
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        window.statusBarColor = android.graphics.Color.parseColor(if (glass) "#E8F3FF" else "#F5F7FB")
        window.navigationBarColor = android.graphics.Color.parseColor(if (glass) "#E2EFFF" else "#F5F7FB")
    }

    // 顶层四个页面之间切换：保留 schedule 为栈底，切换时保存/恢复各页状态
    val switchTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo("schedule") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val onSwipeTo: (Int) -> Unit = { target -> switchTopLevel(TopRoutes[target]) }

    Box(modifier = Modifier.fillMaxSize()) {
        // 打底层固定占一个子节点位置：切皮肤时 NavHost 槽位不变，页面内状态不会被重建
        Box(modifier = Modifier.fillMaxSize()) {
            if (glass) GlassBackdrop()
        }
        NavHost(
            navController = navController,
            startDestination = "schedule",
            modifier = Modifier.fillMaxSize(),
            // 顶层页之间切换：新页整页滑入、旧页轻微左移淡出，让左右滑动 / 点击切换有方向感
            enterTransition = {
                val from = tabIndexOf(initialState.destination.route)
                val to = tabIndexOf(targetState.destination.route)
                if (from != null && to != null) {
                    val forward = to > from
                    slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { width ->
                        if (forward) width else -width
                    } + fadeIn(tween(220, delayMillis = 30))
                } else {
                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { width -> width / 5 } +
                        fadeIn(tween(220))
                }
            },
            exitTransition = {
                val from = tabIndexOf(initialState.destination.route)
                val to = tabIndexOf(targetState.destination.route)
                if (from != null && to != null) {
                    val forward = to > from
                    slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { width ->
                        if (forward) -width / 4 else width / 4
                    } + fadeOut(tween(200))
                } else if (from != null) {
                    fadeOut(tween(160)) + scaleOut(tween(200, easing = FastOutSlowInEasing), targetScale = 0.98f)
                } else {
                    fadeOut(tween(160))
                }
            },
            popEnterTransition = {
                val to = tabIndexOf(targetState.destination.route)
                if (to != null) {
                    fadeIn(tween(220)) +
                        scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = 0.98f)
                } else {
                    fadeIn(tween(200)) +
                        slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { width -> -width / 6 }
                }
            },
            popExitTransition = {
                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { width -> width / 3 } +
                    fadeOut(tween(180))
            }
        ) {
            composable("schedule") {
                SwipeTabContainer(index = 0, count = TopRoutes.size, onSwipeTo = onSwipeTo) {
                    ScheduleScreen(
                        vm = vm,
                        onAddCourse = { navController.navigate("course_edit/new") },
                        onCourseClick = { courseId -> navController.navigate("course_detail/$courseId") }
                    )
                }
            }
            composable(
                route = "course_detail/{courseId}",
                arguments = listOf(navArgument("courseId") { type = NavType.StringType })
            ) { entry ->
                val courseId = entry.arguments?.getString("courseId").orEmpty()
                CourseDetailScreen(
                    vm = vm,
                    courseId = courseId,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate("course_edit/$courseId") }
                )
            }
            composable(
                route = "course_edit/{courseId}",
                arguments = listOf(navArgument("courseId") { type = NavType.StringType })
            ) { entry ->
                val courseId = entry.arguments?.getString("courseId") ?: "new"
                CourseEditScreen(
                    vm = vm,
                    courseId = courseId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("tasks") {
                SwipeTabContainer(index = 1, count = TopRoutes.size, onSwipeTo = onSwipeTo) {
                    TaskCenterScreen(
                        vm = vm,
                        onAdd = { navController.navigate("task_edit/new") },
                        onEdit = { taskId -> navController.navigate("task_edit/$taskId") }
                    )
                }
            }
            composable("grades") {
                SwipeTabContainer(index = 2, count = TopRoutes.size, onSwipeTo = onSwipeTo) {
                    GradesScreen(
                        vm = vm,
                        onOpenImport = { navController.navigate("transfer") }
                    )
                }
            }
            composable(
                route = "task_edit/{taskId}",
                arguments = listOf(navArgument("taskId") { type = NavType.StringType })
            ) { entry ->
                val taskId = entry.arguments?.getString("taskId") ?: "new"
                TaskEditScreen(
                    vm = vm,
                    taskId = taskId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("settings") {
                SwipeTabContainer(index = 3, count = TopRoutes.size, onSwipeTo = onSwipeTo) {
                    SettingsScreen(
                        vm = vm,
                        onOpenTransfer = { navController.navigate("transfer") },
                        onOpenAbout = { navController.navigate("about") }
                    )
                }
            }
            composable("transfer") {
                TransferScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() },
                    onOpenZfImport = { navController.navigate("zf_import") }
                )
            }
            composable("zf_import") {
                ZfImportScreen(
                    vm = vm,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("about") {
                AboutScreen(onBack = { navController.popBackStack() })
            }
        }

        // 底部悬浮 Dock 挂在根布局：跨顶层页切换时保持同一实例，选中胶囊可以连续滑动
        AnimatedVisibility(
            visible = topIndex >= 0,
            enter = fadeIn(tween(180)) +
                slideInVertically(tween(260, easing = FastOutSlowInEasing)) { height -> height / 3 },
            exit = fadeOut(tween(130)) +
                slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { height -> height / 3 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            OriginDock(
                selected = if (topIndex >= 0) topIndex else lastTopIndex,
                badgeCount = pendingCount,
                onSelect = { index -> switchTopLevel(TopRoutes[index]) }
            )
        }

        // 皮肤切换柔光薄雾（alpha 在绘制层读取，不引起页面重组）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = veil.value }
                .background(if (glass) Color.White else Color(0xFFDCEBFF))
        )
    }
}
