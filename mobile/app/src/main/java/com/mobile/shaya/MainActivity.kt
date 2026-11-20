package com.mobile.shaya

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mobile.shaya.core.designsystem.theme.ShayaTheme
import com.mobile.shaya.core.navigation.ShayaRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShayaTheme {
                ShayaRoot()
            }
        }
    }
}
