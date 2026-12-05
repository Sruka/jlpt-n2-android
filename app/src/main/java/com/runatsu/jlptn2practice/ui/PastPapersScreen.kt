package com.runatsu.jlptn2practice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.runatsu.jlptn2practice.ui.theme.BottomNavClearance
import com.runatsu.jlptn2practice.ui.theme.glassLargeTopAppBarColors

/**
 * 真题页：目前只有空状态占位，不含任何真题内容。
 *
 * 预留结构（等用户发来真题后实现）：真题按套卷列出（套卷标识如 2024-07、
 * 2024-12），点开一套后复用现有的 PracticeScreen 一题一题刷；
 * 数据与每日题库一样走 GitHub 仓库的 JSON，另加套卷标识字段区分。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PastPapersScreen() {
    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text("真题") },
                colors = glassLargeTopAppBarColors(),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(bottom = BottomNavClearance),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "还没有真题",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "等用户发来真题，拆分导入后按套卷刷",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
