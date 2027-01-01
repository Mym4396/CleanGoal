package com.cleangoal.app.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.core.network.DataSourceEndpoints
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataSourceConfigScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savedEndpoints = state.preferences.dataSourceEndpoints
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var initializedFromPrefs by rememberSaveable { mutableStateOf(false) }
    var feedInput by rememberSaveable { mutableStateOf(savedEndpoints.feedBaseUrl) }
    var statsInput by rememberSaveable { mutableStateOf(savedEndpoints.statsBaseUrl) }
    var webInput by rememberSaveable { mutableStateOf(savedEndpoints.webBaseUrl) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var isSaving by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(savedEndpoints) {
        if (!initializedFromPrefs && savedEndpoints.isConfigured) {
            feedInput = savedEndpoints.feedBaseUrl
            statsInput = savedEndpoints.statsBaseUrl
            webInput = savedEndpoints.webBaseUrl
            initializedFromPrefs = true
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val candidate = DataSourceEndpoints(
            feedBaseUrl = feedInput.trim(),
            statsBaseUrl = statsInput.trim(),
            webBaseUrl = webInput.trim(),
        )
        val hasRealConfig = savedEndpoints.isConfigured || candidate.isConfigured
        val exportedJson = DataSourceConfig.exportEndpointsJson(candidate)
        scope.launch {
            val writeResult = withContext(Dispatchers.IO) {
                runCatching {
                    val outputStream = context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("无法写入所选文件")
                    outputStream.use { out ->
                        out.write(exportedJson.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
            }
            writeResult.onSuccess {
                snackbarHostState.showSnackbar(
                    if (hasRealConfig) "已导出数据源配置文件" else "已导出示例模板配置文件",
                )
            }.onFailure { error ->
                snackbarHostState.showSnackbar(
                    error.message?.takeIf { it.isNotBlank() } ?: "导出配置文件失败，请重试",
                )
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null || isSaving) return@rememberLauncherForActivityResult
        scope.launch {
            var snackbarMessage: String? = null
            isSaving = true
            try {
                val rawJsonResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val inputStream = context.contentResolver.openInputStream(uri)
                            ?: throw IOException("无法读取所选文件")
                        inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                            reader.readText()
                        }
                    }
                }
                val rawJson = rawJsonResult.getOrNull()
                if (rawJson == null) {
                    val message = rawJsonResult.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                        ?: "读取配置文件失败"
                    validationError = message
                    snackbarMessage = message
                } else {
                    val parsedResult = DataSourceConfig.parseEndpointsJson(rawJson)
                    val parsed = parsedResult.getOrNull()
                    if (parsed == null) {
                        val message = parsedResult.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                            ?: "配置文件格式无效"
                        validationError = message
                        snackbarMessage = message
                    } else {
                        val saveResult = viewModel.saveDataSourceEndpoints(
                            feedRaw = parsed.feedBaseUrl,
                            statsRaw = parsed.statsBaseUrl,
                            webRaw = parsed.webBaseUrl,
                        )
                        saveResult.onSuccess { saved ->
                            feedInput = saved.feedBaseUrl
                            statsInput = saved.statsBaseUrl
                            webInput = saved.webBaseUrl
                            initializedFromPrefs = true
                            validationError = null
                            onBack()
                        }.onFailure { error ->
                            val message = error.message?.takeIf { it.isNotBlank() } ?: "保存数据源配置失败"
                            validationError = message
                            snackbarMessage = message
                        }
                    }
                }
            } finally {
                isSaving = false
            }
            snackbarMessage?.let { snackbarHostState.showSnackbar(it) }
        }
    }

    Scaffold(
        containerColor = colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "数据源配置",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "ds_status_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (savedEndpoints.isConfigured) {
                        colorScheme.primaryContainer.copy(alpha = if (isDark) 0.35f else 0.6f)
                    } else {
                        colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        width = if (isDark) 1.dp else 0.5.dp,
                        color = if (savedEndpoints.isConfigured) {
                            colorScheme.primary.copy(alpha = 0.35f)
                        } else {
                            colorScheme.outlineVariant
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Dns,
                            contentDescription = null,
                            tint = if (savedEndpoints.isConfigured) {
                                colorScheme.primary
                            } else {
                                colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (savedEndpoints.isConfigured) {
                                    "已配置 · ${savedEndpoints.displayHostSummary}"
                                } else {
                                    "尚未配置数据源"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "应用不内置任何第三方商业站点地址，所填接口保存在本机双层持久化存储中，覆盖更新版本后自动保留。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item(key = "ds_form_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                    border = BorderStroke(
                        width = if (isDark) 1.dp else 0.5.dp,
                        color = colorScheme.outlineVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = feedInput,
                            onValueChange = {
                                feedInput = it
                                validationError = null
                            },
                            label = { Text("资讯与赛程接口 (feedBaseUrl)") },
                            placeholder = { Text("https://api.example.com/") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = statsInput,
                            onValueChange = {
                                statsInput = it
                                validationError = null
                            },
                            label = { Text("赛事与统计接口 (statsBaseUrl)") },
                            placeholder = { Text("https://stats.example.com/") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = webInput,
                            onValueChange = {
                                webInput = it
                                validationError = null
                            },
                            label = { Text("网页原文基址 (webBaseUrl，可选)") },
                            placeholder = { Text("https://www.example.com") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (!validationError.isNullOrBlank()) {
                            Text(
                                text = validationError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.error,
                            )
                        }

                        Button(
                            enabled = !isSaving,
                            onClick = {
                                if (isSaving) return@Button
                                scope.launch {
                                    isSaving = true
                                    try {
                                        val result = viewModel.saveDataSourceEndpoints(
                                            feedRaw = feedInput,
                                            statsRaw = statsInput,
                                            webRaw = webInput,
                                        )
                                        result.onSuccess { saved ->
                                            feedInput = saved.feedBaseUrl
                                            statsInput = saved.statsBaseUrl
                                            webInput = saved.webBaseUrl
                                            initializedFromPrefs = true
                                            validationError = null
                                            onBack()
                                        }.onFailure { error ->
                                            validationError = error.message ?: "配置无效，请检查地址"
                                        }
                                    } finally {
                                        isSaving = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (isSaving) "正在保存…" else "保存并生效")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                enabled = !isSaving,
                                onClick = { showImportDialog = true },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentPaste,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("导入 JSON")
                            }
                            OutlinedButton(
                                enabled = !isSaving,
                                onClick = {
                                    val exported = DataSourceConfig.exportEndpointsJson(
                                        DataSourceEndpoints(
                                            feedBaseUrl = feedInput.trim(),
                                            statsBaseUrl = statsInput.trim(),
                                            webBaseUrl = webInput.trim(),
                                        ),
                                    )
                                    clipboardManager.setText(AnnotatedString(exported))
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (savedEndpoints.isConfigured || (feedInput.isNotBlank() && statsInput.isNotBlank())) {
                                                "已复制当前配置 JSON"
                                            } else {
                                                "已复制示例模板 JSON"
                                            },
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("复制配置")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                enabled = !isSaving,
                                onClick = {
                                    importFileLauncher.launch(
                                        arrayOf("application/json", "text/plain", "*/*"),
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FileUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("导入文件")
                            }
                            OutlinedButton(
                                enabled = !isSaving,
                                onClick = {
                                    exportFileLauncher.launch("cleangoal-datasource.json")
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FileDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("导出文件")
                            }
                        }

                        if (savedEndpoints.isConfigured) {
                            OutlinedButton(
                                enabled = !isSaving,
                                onClick = {
                                    if (isSaving) return@OutlinedButton
                                    scope.launch {
                                        var snackbarMessage: String? = null
                                        isSaving = true
                                        try {
                                            val clearResult = viewModel.clearDataSourceEndpoints()
                                            clearResult.onSuccess {
                                                feedInput = ""
                                                statsInput = ""
                                                webInput = ""
                                                validationError = null
                                                snackbarMessage = "已清空数据源配置"
                                            }.onFailure { error ->
                                                validationError = error.message ?: "清空数据源配置失败"
                                            }
                                        } finally {
                                            isSaving = false
                                        }
                                        snackbarMessage?.let { snackbarHostState.showSnackbar(it) }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("清空数据源")
                            }
                        }
                    }
                }
            }

            item(key = "ds_help_card") {
                val sampleJson = remember {
                    DataSourceConfig.exportEndpointsJson(DataSourceEndpoints())
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                    border = BorderStroke(
                        width = if (isDark) 1.dp else 0.5.dp,
                        color = colorScheme.outlineVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "JSON 导入格式说明",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = "所有接口均要求使用 HTTPS 协议，保存后立即在资讯、比赛、主队与数据页热生效；配置会同步写入本机双层持久化存储，覆盖更新版本后自动保留，也可通过「导出文件 / 导入文件」完成换机或卸载重装后的快速迁移。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = colorScheme.surfaceContainer,
                        ) {
                            Text(
                                text = sampleJson,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                                color = colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        var jsonInput by rememberSaveable { mutableStateOf("") }
        var importError by rememberSaveable { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!isSaving) showImportDialog = false },
            title = { Text("导入数据源 JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = {
                            jsonInput = it
                            importError = null
                        },
                        placeholder = {
                            Text("""{"feedBaseUrl":"https://...","statsBaseUrl":"https://..."}""")
                        },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!importError.isNullOrBlank()) {
                        Text(
                            text = importError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        if (isSaving) return@TextButton
                        DataSourceConfig.parseEndpointsJson(jsonInput)
                            .onSuccess { endpoints ->
                                scope.launch {
                                    isSaving = true
                                    try {
                                        val saveResult = viewModel.saveDataSourceEndpoints(
                                            feedRaw = endpoints.feedBaseUrl,
                                            statsRaw = endpoints.statsBaseUrl,
                                            webRaw = endpoints.webBaseUrl,
                                        )
                                        saveResult.onSuccess { saved ->
                                            feedInput = saved.feedBaseUrl
                                            statsInput = saved.statsBaseUrl
                                            webInput = saved.webBaseUrl
                                            initializedFromPrefs = true
                                            validationError = null
                                            showImportDialog = false
                                            onBack()
                                        }.onFailure { error ->
                                            importError = error.message ?: "保存数据源配置失败"
                                        }
                                    } finally {
                                        isSaving = false
                                    }
                                }
                            }
                            .onFailure { error ->
                                importError = error.message ?: "JSON 格式无效"
                            }
                    },
                ) {
                    Text(if (isSaving) "保存中…" else "导入并保存")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = { showImportDialog = false },
                ) {
                    Text("取消")
                }
            },
        )
    }
}
