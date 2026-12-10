package dev.codex.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.codex.ui.ui.CodexTheme
import dev.codex.ui.PermissionModes
import dev.codex.ui.ui.webui.WebuiApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            CodexTheme {
                val vm: ChatViewModel = viewModel()
                val accountVm: WebuiAccountViewModel = viewModel()
                val state by vm.state.collectAsState()
                val account by accountVm.account.collectAsState()

                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding()
                ) {
                    WebuiApp(
                        blocks = state.blocks,
                        connected = state.connected,
                        busy = state.busy,
                        status = state.status,
                        threadTitle = state.threads
                            .firstOrNull { it.id == state.threadId }
                            ?.title
                            ?.takeIf { it.isNotBlank() && it != "null" }
                            ?: "新任务",
                        threadPath = state.cwd ?: "",
                        modelLabel = state.modelLabel,
                        currentModelId = state.model,
                        effortLabel = state.effortLabel,
                        permissionLabel = PermissionModes
                            .firstOrNull { it.id == state.permission }
                            ?.label
                            ?: "请求审批",
                        models = state.models,
                        input = state.input,
                        onInput = { vm.setInput(it) },
                        onSend = { vm.send(state.input) },
                        onStop = { vm.stop() },
                        onNewTask = { vm.newThread() },
                        onCompact = { vm.compactThread() },
                        onMcpStatus = { vm.showMcpStatus() },
                        onTaskStatus = { vm.showTaskStatus() },
                        onPickModel = { vm.chooseModel(it) },
                        onPickEffort = { vm.chooseEffort(it) },
                        onPickPermission = { vm.choosePermission(it) },
                        onOpenThreads = { vm.refreshThreadList() },
                        onDecision = { id, decision -> vm.respond(id, decision) },
                        onFolderPicked = { vm.setCwd(it) },
                        onProjectlessPicked = { vm.setProjectless() },
                        onListFolders = { path, callback -> vm.listDirectories(path, callback) },
                        projectLabel = if (state.projectless) {
                            "Tasks"
                        } else {
                            state.cwd?.trimEnd('/')?.substringAfterLast('/')?.ifBlank { null } ?: "Tasks"
                        },
                        permission = state.permission,
                        effort = state.effort,
                        usagePercent = state.usagePercent,
                        usageText = state.usage,
                        threads = state.threads,
                        sideTasks = state.sideTasks,
                        currentThreadId = state.threadId,
                        onSelectThread = { vm.openThread(it) },
                        onDeleteThread = { vm.deleteThread(it) },
                        error = state.error,
                        onErrorShown = { vm.clearError() },
                        accountName = account.name,
                        accountInitials = account.initials,
                        accountPlan = account.plan,
                        accountCanLogout = account.canLogout,
                        accountError = account.error,
                        onAccountRefresh = { accountVm.refresh() },
                        onLogout = { accountVm.logout() },
                        onAccountErrorShown = { accountVm.clearError() },
                    )
                }
            }
        }
    }
}
