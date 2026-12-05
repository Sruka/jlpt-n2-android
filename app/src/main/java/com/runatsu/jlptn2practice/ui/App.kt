package com.runatsu.jlptn2practice.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import com.runatsu.jlptn2practice.ui.theme.GlassNavBarCorner
import com.runatsu.jlptn2practice.ui.theme.glassBorder
import com.runatsu.jlptn2practice.ui.theme.glassNavBarStyle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * 根导航：底部栏始终可见（今日 / 错题 / 真题 / 我的），与 iOS 的 TabView 对应。
 * 路由：home / mistakes / pastPapers / profile / practice/{setDate} /
 * results/{setDate} / history/{setDate} / mistakeDetail/{questionId} /
 * papersPractice/{setDate} / papersResults/{setDate}。
 * 真题用独立路由（papersPractice / papersResults），套卷从真题题库查，
 * 与每日练习的 practice / results 路由分开，避免 setDate 冲突。
 *
 * 液态玻璃：底部导航栏是悬浮玻璃药丸（与 iOS 26 的 Liquid Glass TabBar 对应）。
 * NavHost 整页铺满并标为 Haze 模糊源，导航栏浮在内容之上、背后实时模糊；
 * 各页滚动内容的底部 padding 用 BottomNavClearance，避免最后一项被栏盖住。
 */
@Composable
fun App(viewModel: AppViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route

    // 回到前台时刷新远程题库与真题（6 小时节流，见 AppViewModel；
    // 与 iOS App 的 scenePhase 刷新一致，两边都刷）。
    val scope = rememberCoroutineScope()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            viewModel.refreshBankIfStale()
            viewModel.refreshPapersIfStale()
        }
    }

    // 当前 tab 由路由推导：练习/结果/历史属于“今日”，错题详情属于“错题”，
    // 真题的练习/结果属于“真题”。
    val selectedTab = when (route) {
        "mistakes", "mistakeDetail/{questionId}" -> 1
        "pastPapers", "papersPractice/{setDate}", "papersResults/{setDate}" -> 2
        "profile" -> 3
        else -> 0
    }

    // 全 App 共用一个 HazeState：NavHost 内容是模糊源，底部导航栏是玻璃面。
    val hazeState = remember { HazeState() }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState),
        ) {
            composable("home") {
                HomeScreen(
                    viewModel = viewModel,
                    onPractice = { navController.navigate("practice/$it") },
                    onResults = { navController.navigate("results/$it") },
                    onHistory = { navController.navigate("history/$it") },
                    onGoMistakes = {
                        navController.navigate("mistakes") {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            composable("mistakes") {
                MistakesScreen(
                    viewModel = viewModel,
                    onDetail = { navController.navigate("mistakeDetail/$it") },
                )
            }
            composable("pastPapers") {
                PastPapersScreen(
                    viewModel = viewModel,
                    onPractice = { navController.navigate("papersPractice/$it") },
                    onResults = { navController.navigate("papersResults/$it") },
                )
            }
            composable("profile") {
                ProfileScreen(viewModel = viewModel)
            }
            composable("practice/{setDate}") { entry ->
                val setDate = entry.arguments?.getString("setDate") ?: ""
                val set = viewModel.setByDate(setDate)
                if (set != null) {
                    PracticeScreen(
                        viewModel = viewModel,
                        set = set,
                        onShowResults = { navController.navigate("results/$setDate") },
                    )
                }
            }
            composable("results/{setDate}") { entry ->
                val setDate = entry.arguments?.getString("setDate") ?: ""
                val set = viewModel.setByDate(setDate)
                if (set != null) {
                    ResultsScreen(
                        viewModel = viewModel,
                        set = set,
                        onBackToHome = {
                            navController.popBackStack("home", inclusive = false)
                        },
                    )
                }
            }
            // 真题的练习 / 结果：套卷从真题题库查；结果页返回真题列表。
            composable("papersPractice/{setDate}") { entry ->
                val setDate = entry.arguments?.getString("setDate") ?: ""
                val set = viewModel.papersSetByDate(setDate)
                if (set != null) {
                    PracticeScreen(
                        viewModel = viewModel,
                        set = set,
                        onShowResults = { navController.navigate("papersResults/$setDate") },
                    )
                }
            }
            composable("papersResults/{setDate}") { entry ->
                val setDate = entry.arguments?.getString("setDate") ?: ""
                val set = viewModel.papersSetByDate(setDate)
                if (set != null) {
                    ResultsScreen(
                        viewModel = viewModel,
                        set = set,
                        returnLabel = "回到真题",
                        onBackToHome = {
                            navController.popBackStack("pastPapers", inclusive = false)
                        },
                    )
                }
            }
            composable("history/{setDate}") { entry ->
                val setDate = entry.arguments?.getString("setDate") ?: ""
                val set = viewModel.setByDate(setDate)
                if (set != null) {
                    HistoryScreen(viewModel = viewModel, set = set)
                }
            }
            composable("mistakeDetail/{questionId}") { entry ->
                val questionId = entry.arguments?.getString("questionId") ?: ""
                val answers by viewModel.answers.collectAsState()
                val bank by viewModel.bank.collectAsState()
                val question = bank.questionByID[questionId]
                val answer = answers[questionId]
                if (question != null && answer != null) {
                    MistakeDetailScreen(
                        viewModel = viewModel,
                        question = question,
                        answer = answer,
                    )
                }
            }
        }

        // 悬浮玻璃导航栏：Cupertino ultraThin（最透），容器透明、背后实时模糊。
        NavigationBar(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                .clip(RoundedCornerShape(GlassNavBarCorner))
                .hazeEffect(state = hazeState, style = glassNavBarStyle())
                .border(glassBorder(), RoundedCornerShape(GlassNavBarCorner)),
            containerColor = Color.Transparent,
        ) {
            NavigationBarItem(
                selected = selectedTab == 0,
                onClick = {
                    navController.navigate("home") {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(Icons.Filled.WbSunny, contentDescription = "今日") },
                label = { Text("今日") },
            )
            NavigationBarItem(
                selected = selectedTab == 1,
                onClick = {
                    navController.navigate("mistakes") {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(Icons.Filled.Cancel, contentDescription = "错题") },
                label = { Text("错题") },
            )
            NavigationBarItem(
                selected = selectedTab == 2,
                onClick = {
                    navController.navigate("pastPapers") {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(Icons.Filled.Description, contentDescription = "真题") },
                label = { Text("真题") },
            )
            NavigationBarItem(
                selected = selectedTab == 3,
                onClick = {
                    navController.navigate("profile") {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(Icons.Filled.Person, contentDescription = "我的") },
                label = { Text("我的") },
            )
        }
    }
}
