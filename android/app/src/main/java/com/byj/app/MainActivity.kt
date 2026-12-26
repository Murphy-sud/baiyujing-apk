package com.byj.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.byj.app.data.Appearance
import com.byj.app.data.Session
import com.byj.app.ui.ByjTheme
import com.byj.app.ui.Root

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.init(applicationContext)
        Appearance.init(applicationContext)
        setContent {
            ByjTheme {
                Root()
            }
        }
    }
}
