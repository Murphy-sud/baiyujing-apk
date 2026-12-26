package com.byj.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.byj.app.data.Repo
import com.byj.app.data.Session
import com.byj.app.data.SiteConfig
import kotlinx.coroutines.launch

@Composable
fun Root() {
    var token by remember { mutableStateOf(Session.token) }
    var site by remember { mutableStateOf<SiteConfig?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val snack: (String) -> Unit = { msg ->
        scope.launch { snackbar.showSnackbar(msg) }
    }

    LaunchedEffect(Unit) {
        Session.onUnauthorized = { scope.launch { token = null } }
        runCatching { Repo.siteConfig() }.onSuccess { site = it }
    }

    Box(Modifier.fillMaxSize()) {
        AppBackground()
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            containerColor = Color.Transparent,
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                if (token.isNullOrBlank()) {
                    LoginScreen(site = site, onLogged = { token = it })
                } else {
                    MainScaffold(
                        site = site,
                        snack = snack,
                        onLogout = {
                            Session.clear()
                            token = null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MainScaffold(
    site: SiteConfig?,
    snack: (String) -> Unit,
    onLogout: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var courseMode by rememberSaveable { mutableIntStateOf(0) }
    var overlay by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = overlay != null) { overlay = null }

    if (overlay == "pay") {
        PayScreen(snack = snack, onBack = { overlay = null })
        return
    }
    if (overlay == "tickets") {
        TicketsScreen(snack = snack, onBack = { overlay = null })
        return
    }
    if (overlay == "chat") {
        ChatHallScreen(snack = snack, onBack = { overlay = null })
        return
    }
    if (overlay == "wheel") {
        WheelScreen(snack = snack, onBack = { overlay = null })
        return
    }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            NavigationBar(containerColor = Color.White.copy(alpha = 0.94f)) {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.Home, contentDescription = "首页") },
                    label = { Text("首页") },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Filled.ShoppingCart, contentDescription = "下单") },
                    label = { Text("下单") },
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = "订单") },
                    label = { Text("订单") },
                )
                NavigationBarItem(
                    selected = tab == 3,
                    onClick = { tab = 3 },
                    icon = { Icon(Icons.Filled.Person, contentDescription = "我的") },
                    label = { Text("我的") },
                )
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> HomeScreen(
                    site = site,
                    snack = snack,
                    onGoCourse = { mode ->
                        courseMode = mode
                        tab = 1
                    },
                    onGoOrders = { tab = 2 },
                    onGoPay = { overlay = "pay" },
                    onGoTickets = { overlay = "tickets" },
                    onGoChat = { overlay = "chat" },
                    onGoWheel = { overlay = "wheel" },
                    onGoMine = { tab = 3 },
                )

                1 -> CourseScreen(
                    snack = snack,
                    mode = courseMode,
                    onModeChange = { courseMode = it },
                )

                2 -> OrdersScreen(snack = snack)
                else -> MineScreen(
                    site = site,
                    snack = snack,
                    onGoPay = { overlay = "pay" },
                    onGoTickets = { overlay = "tickets" },
                    onGoChat = { overlay = "chat" },
                    onGoWheel = { overlay = "wheel" },
                    onLogout = onLogout,
                )
            }
        }
    }
}
