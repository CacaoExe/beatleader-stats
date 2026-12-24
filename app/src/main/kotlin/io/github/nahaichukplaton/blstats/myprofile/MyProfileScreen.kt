package io.github.nahaichukplaton.blstats.myprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme

/**
 * Вкладка «Мой профиль».
 *
 * Если профиль закреплён, сама ничего не показывает, а открывает поверх себя экран профиля.
 * При возврате с него «Назад» вкладка закрывается: иначе она тут же открыла бы профиль снова.
 *
 * @param onOpenProfile открыть экран профиля закреплённого игрока.
 * @param onFindPlayer перейти к поиску, чтобы выбрать игрока для закрепления.
 * @param onLeave закрыть вкладку после возврата с экрана профиля.
 */
@Composable
fun MyProfileRoute(
    onOpenProfile: (playerId: String) -> Unit,
    onFindPlayer: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MyProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var profileOpened by rememberSaveable { mutableStateOf(false) }

    val pinnedId = (state as? MyProfileUiState.Pinned)?.playerId
    if (pinnedId != null) {
        LaunchedEffect(pinnedId) {
            if (profileOpened) {
                onLeave()
            } else {
                profileOpened = true
                onOpenProfile(pinnedId)
            }
        }
    }

    MyProfileScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                MyProfileEvent.FindPlayer -> onFindPlayer()
            }
        },
        modifier = modifier,
    )
}

@Composable
fun MyProfileScreen(
    state: MyProfileUiState,
    onEvent: (MyProfileEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Пока хранилище читается или профиль открывается поверх, экран пуст: это доли секунды.
    if (state != MyProfileUiState.NotPinned) return
    Column(
        // На крупном шрифте и в альбомной ориентации текст с кнопкой не помещаются целиком.
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EmptyState(
            title = stringResource(R.string.my_profile_empty_title),
            description = stringResource(R.string.my_profile_empty_description),
        )
        BlStatsButton(
            text = stringResource(R.string.my_profile_find_player),
            onClick = { onEvent(MyProfileEvent.FindPlayer) },
        )
    }
}

@Preview
@Composable
private fun MyProfileScreenPreview() {
    BlStatsTheme {
        Surface {
            MyProfileScreen(state = MyProfileUiState.NotPinned, onEvent = {})
        }
    }
}
