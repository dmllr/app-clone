package com.eillance.appclone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.eillance.appclone.ui.AppCloneTheme
import com.eillance.appclone.ui.AppCloneUi
import com.eillance.appclone.ui.MainViewModel

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppCloneTheme { AppCloneUi(model) } }
    }

    override fun onResume() {
        super.onResume()
        model.refresh()
    }
}
