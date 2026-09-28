package com.example

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.GovLearningTheme
import com.example.ui.theme.Slate50
import com.example.viewmodel.GovLearningViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.io.InputStream

class MainActivity : ComponentActivity() {

    private val viewModel: GovLearningViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsState()
            GovLearningTheme(darkTheme = state.isDarkMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    DashboardScreen(
                        viewModel = viewModel,
                        onImportUris = { uris ->
                            handleImportUris(uris)
                        }
                    )
                }
            }
        }
    }

    private fun handleImportUris(uris: List<Uri>) {
        if (uris.isEmpty()) return

        lifecycleScope.launch(Dispatchers.IO) {
            val streamList = ArrayList<Pair<String, InputStream>>(uris.size)
            for (uri in uris) {
                try {
                    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null && bytes.isNotEmpty()) {
                        val fileName = queryFileName(uri)
                        streamList.add(Pair(fileName, ByteArrayInputStream(bytes)))
                    }
                } catch (e: Exception) {
                    // Ignore individual read error
                }
            }

            if (streamList.isNotEmpty()) {
                viewModel.ingestStreams(streamList)
            }
        }
    }

    private fun queryFileName(uri: Uri): String {
        var result = uri.lastPathSegment ?: "data.csv"
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx != -1) {
                        val name = cursor.getString(nameIdx)
                        if (!name.isNullOrBlank()) {
                            result = name
                        }
                    }
                }
            }
        } catch (_: Exception) {}
        return result
    }
}
