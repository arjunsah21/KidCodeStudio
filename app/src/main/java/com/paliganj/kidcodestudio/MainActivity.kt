package com.paliganj.kidcodestudio

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.paliganj.kidcodestudio.engine.PythonExecutionEngine
import com.paliganj.kidcodestudio.ui.EditorScreen
import com.paliganj.kidcodestudio.ui.theme.KidCodeStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()

        val pythonEngine = PythonExecutionEngine(this)

        setContent {
            KidCodeStudioTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    EditorScreen(engine = pythonEngine)
                }
            }
        }
    }
}
