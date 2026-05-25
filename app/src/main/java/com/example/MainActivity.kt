package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.CashPlayApp
import com.example.viewmodel.CashPlayViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: CashPlayViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Auto select and initialize user account from Room Database for instant emulator playability
        viewModel.selectUserFromDatabaseDirectlyForDemo()
        
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                CashPlayApp(viewModel = viewModel)
            }
        }
    }
}

