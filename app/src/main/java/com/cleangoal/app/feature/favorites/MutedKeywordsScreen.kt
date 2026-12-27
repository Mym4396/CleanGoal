package com.cleangoal.app.feature.favorites

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.data.di.DataContainer
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MutedKeywordsUiState(
    val keywords: List<MutedKeywordEntity> = emptyList(),
    val strictAntiBettingFilter: Boolean = true,
) {
    val suggestedPresets: List<String>
        get() {
            val active = keywords.mapTo(HashSet()) { it.keyword.lowercase() }
            return PRESET_SUGGESTIONS.filterNot { it.lowercase() in active }
        }

    companion object {
        val PRESET_SUGGESTIONS = listOf(
            "转会传闻",
            "花边",
            "绯闻",
            "场外",
            "盘点",
            "集锦",
            "官宣",
            "伤病",
        )
    }
}

class MutedKeywordsViewModel(
    private val userLibraryRepository: UserLibraryRepository,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<MutedKeywordsUiState> = combine(
        userLibraryRepository.observeMutedKeywords(),
        preferencesRepository.preferences,
    ) { keywords, prefs ->
        MutedKeywordsUiState(
            keywords = keywords,
            strictAntiBettingFilter = prefs.strictAntiBettingFilter,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MutedKeywordsUiState(),
    )

    fun addKeyword(rawKeyword: String) {
        val cleaned = rawKeyword.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            userLibraryRepository.addMutedKeyword(cleaned)
        }
    }

    fun removeKeyword(keyword: String) {
        viewModelScope.launch {
            userLibraryRepository.removeMutedKeyword(keyword)
        }
    }

    fun setStrictAntiBettingFilter(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setStrictAntiBettingFilter(enabled)
        }
    }

    companion object {
        fun factory(dataContainer: DataContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MutedKeywordsViewModel(
                        userLibraryRepository = dataContainer.userLibraryRepository,
                        preferencesRepository = dataContainer.coreContainer.preferencesRepository,
                    ) as T
                }
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MutedKeywordsScreen(
    viewModel: MutedKeywordsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var inputText by rememberSaveable { mutableStateOf("") }
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    val submitInput = {
        val trimmed = inputText.trim()
        if (trimmed.isNotEmpty()) {
            viewModel.addKeyword(trimmed)
            inputText = ""
        }
    }

    Scaffold(
        containerColor = colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "屏蔽词管理",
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
            item(key = "default_protection_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.primaryContainer.copy(alpha = if (isDark) 0.35f else 0.55f),
                    border = BorderStroke(
                        width = if (isDark) 1.dp else 0.5.dp,
                        color = colorScheme.primary.copy(alpha = 0.35f),
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = "广告、预测推单与游戏推广已默认永久屏蔽",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onPrimaryContainer,
                            )
                        }
                        Text(
                            text = "商业广告、竞彩/足彩/赔率/专家推单以及手游/小游戏推广均在底层默认过滤，无需在此手动添加。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "严格反推单与反游戏词过滤",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "拦截标题中含盘口、稳胆、礼包码等软文",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                )
                            }
                            Switch(
                                checked = state.strictAntiBettingFilter,
                                onCheckedChange = viewModel::setStrictAntiBettingFilter,
                            )
                        }
                    }
                }
            }

            item(key = "add_keyword_input") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("输入想屏蔽的词（如：转会传闻）") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitInput() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colorScheme.surfaceContainer,
                            unfocusedContainerColor = colorScheme.surfaceContainer,
                            focusedBorderColor = colorScheme.primary,
                            unfocusedBorderColor = Color.Transparent,
                        ),
                    )
                    FilledTonalButton(
                        onClick = submitInput,
                        enabled = inputText.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
                    ) {
                        Text(text = "添加")
                    }
                }
            }

            item(key = "active_keywords_section") {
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
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "自定义屏蔽词 (${state.keywords.size})",
                            style = MaterialTheme.typography.titleSmall.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                        )
                        if (state.keywords.isEmpty()) {
                            Text(
                                text = "暂未添加自定义屏蔽词。添加后，资讯流、主队动态与搜索结果将实时隐藏包含该关键词的文章。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                state.keywords.forEach { entity ->
                                    InputChip(
                                        selected = false,
                                        onClick = { viewModel.removeKeyword(entity.keyword) },
                                        label = { Text(text = entity.keyword) },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "删除屏蔽词 ${entity.keyword}",
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.suggestedPresets.isNotEmpty()) {
                item(key = "preset_suggestions_section") {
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
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "快速添加推荐",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                state.suggestedPresets.forEach { preset ->
                                    AssistChip(
                                        onClick = { viewModel.addKeyword(preset) },
                                        label = { Text(text = preset) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}
