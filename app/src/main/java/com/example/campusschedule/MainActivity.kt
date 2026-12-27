package com.example.campusschedule

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.campusschedule.ui.AppViewModel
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

    // 系统栏底色跟随皮肤（仅视觉）：原版 #F5F7FB；毛玻璃版与页面渐变首尾同色
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        window.statusBarColor = android.graphics.Color.parseColor(if (glass) "#E8F3FF" else "#F5F7FB")
        window.navigationBarColor = android.graphics.Color.parseColor(if (glass) "#E2EFFF" else "#F5F7FB")
    }

    // 底部胶囊导航的顶层三个页面之间切换：保留 schedule 为栈底，切换时保存/恢复各页状态
    val switchTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo("schedule") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 打底层固定占一个子节点位置：切皮肤时 NavHost 槽位不变，页面内状态不会被重建
        Box(modifier = Modifier.fillMaxSize()) {
            if (glass) GlassBackdrop()
        }
        NavHost(
            navController = navController,
            startDestination = "schedule",
            modifier = Modifier.fillMaxSize()
        ) {
        composable("schedule") {
            ScheduleScreen(
                vm = vm,
                onAddCourse = { navController.navigate("course_edit/new") },
                onCourseClick = { courseId -> navController.navigate("course_detail/$courseId") },
                onOpenTasks = { switchTopLevel("tasks") },
                onOpenGrades = { switchTopLevel("grades") },
                onOpenSettings = { switchTopLevel("settings") }
            )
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
            TaskCenterScreen(
                vm = vm,
                onOpenSchedule = { switchTopLevel("schedule") },
                onOpenGrades = { switchTopLevel("grades") },
                onOpenSettings = { switchTopLevel("settings") },
                onAdd = { navController.navigate("task_edit/new") },
                onEdit = { taskId -> navController.navigate("task_edit/$taskId") }
            )
        }
        composable("grades") {
            GradesScreen(
                vm = vm,
                onOpenSchedule = { switchTopLevel("schedule") },
                onOpenTasks = { switchTopLevel("tasks") },
                onOpenSettings = { switchTopLevel("settings") },
                onOpenImport = { navController.navigate("transfer") }
            )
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
            SettingsScreen(
                vm = vm,
                onOpenSchedule = { switchTopLevel("schedule") },
                onOpenTasks = { switchTopLevel("tasks") },
                onOpenGrades = { switchTopLevel("grades") },
                onOpenTransfer = { navController.navigate("transfer") },
                onOpenAbout = { navController.navigate("about") }
            )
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
    }
}
