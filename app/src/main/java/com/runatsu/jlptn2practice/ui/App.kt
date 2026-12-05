package com.runatsu.jlptn2practice.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

/**
 * 根导航：底部栏始终可见（今日 / 错题 / 真题 / 我的），与 iOS 的 TabView 对应。
 * 路由：home / mistakes / pastPapers / profile / practice/{setDate} /
 * results/{setDate} / history/{setDate} / mistakeDetail/{questionId}。
 */
@Composable
fun App(viewModel: AppViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route

    // 回到前台时刷新远程题库（6 小时节流，见 AppViewModel）。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshBankIfStale()
    }

    // 当前 tab 由路由推导：练习/结果/历史属于“今日”，错题详情属于“错题”。
    val selectedTab = when (route) {
        "mistakes", "mistakeDetail/{questionId}" -> 1
        "pastPapers" -> 2
        "profile" -> 3
        else -> 0
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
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
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding),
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
                PastPapersScreen()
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
    }
}
