package com.shuto.happyvalley.niopowerswapassist.feature.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shuto.happyvalley.niopowerswapassist.core.designsystem.LocalNioTokens
import com.shuto.happyvalley.niopowerswapassist.core.designsystem.NioCard
import com.shuto.happyvalley.niopowerswapassist.core.designsystem.NioSectionHeader

@Composable
fun InsightsScreen(
    onOpenSettings: () -> Unit
) {
    val tokens = LocalNioTokens.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NioCard {
                NioSectionHeader(
                    title = "补能与用车洞察",
                    subtitle = "30 天费用统计、Canvas 充电曲线、行程轨迹、换电账单与签到将在下一阶段接入"
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "当前处于 M1 基础验证阶段：车辆实时遥测、换电站槽位与双风格切换已就绪。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onOpenSettings) {
                    Text("检查后端状态")
                }
            }
        }
    }
}
