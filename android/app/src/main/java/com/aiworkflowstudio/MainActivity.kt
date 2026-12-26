package com.aiworkflowstudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aiworkflowstudio.core.designsystem.AIWorkflowStudioTheme
import com.aiworkflowstudio.ui.MainViewModel
import com.aiworkflowstudio.ui.navigation.StudioRoot

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        MainViewModel.factory((application as WorkflowStudioApp).container.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            AIWorkflowStudioTheme(darkTheme = state.darkTheme) {
                StudioRoot(
                    state = state,
                    viewModel = viewModel,
                    repository = (application as WorkflowStudioApp).container.repository,
                )
            }
        }
    }
}
