package com.xawile.goatnuuge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.xawile.goatnuuge.engine.Alerts
import com.xawile.goatnuuge.ui.AppDialog
import com.xawile.goatnuuge.ui.HomeScreen
import com.xawile.goatnuuge.ui.LogScreen
import com.xawile.goatnuuge.ui.MainViewModel
import com.xawile.goatnuuge.ui.PermissionsScreen
import com.xawile.goatnuuge.ui.Screen
import com.xawile.goatnuuge.ui.SignInScreen
import com.xawile.goatnuuge.ui.theme.GoatTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { GoatTheme { Root(vm) } }
    }

    override fun onResume() {
        super.onResume()
        vm.reload()
    }
}

@Composable
private fun Root(vm: MainViewModel) {
    val status by vm.loop.collectAsState()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AnimatedContent(
            targetState = vm.screen,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "screen",
        ) { screen ->
            when (screen) {
                Screen.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                Screen.SIGN_IN -> SignInScreen(vm)
                Screen.HOME -> HomeScreen(vm, status)
                Screen.PERMISSIONS -> PermissionsScreen(vm)
                Screen.LOG -> LogScreen(vm)
            }
        }
    }
    if (vm.screen == Screen.PERMISSIONS || vm.screen == Screen.LOG) {
        BackHandler { vm.go(Screen.HOME) }
    }

    if (vm.showLimit) {
        // The limit alert, word for word.
        AppDialog(
            title = Alerts.LIMIT_TEXT,
            onDismiss = vm::dismissLimit,
            confirmLabel = "OK",
            onConfirm = vm::dismissLimit,
            cancelLabel = null,
        )
    }
    vm.notice?.let { n ->
        AppDialog(
            title = n.title,
            onDismiss = { vm.notice = null },
            confirmLabel = "OK",
            onConfirm = { vm.notice = null },
            cancelLabel = null,
        ) { Text(n.text) }
    }
    if (vm.askXawile) {
        AppDialog(
            title = "Xawile system is on",
            onDismiss = { vm.askXawile = false },
            confirmLabel = "Start anyway",
            onConfirm = vm::startAnyway,
        ) {
            Text("Xawile watches the same pop-ups. Turn off forwarding in Xawile on this phone first.")
        }
    }
}
