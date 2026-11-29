// SPDX-License-Identifier: GPL-2.0-or-later
package com.example.uketuner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.uketuner.ui.UkeTunerScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            UkeTunerScreen()
        }
    }
}
