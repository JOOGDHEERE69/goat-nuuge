package com.xawile.goatnuuge.ui

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.xawile.goatnuuge.engine.Buy
import com.xawile.goatnuuge.engine.LoopStatus
import com.xawile.goatnuuge.engine.Store
import com.xawile.goatnuuge.ui.theme.GoatTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the screens to PNGs for design review (no assertions). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreensScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    @Before fun seed() {
        Store.saveNumbers(app, listOf("657450000", "659995999", "659994999", "658880111", "658880888", "659929999"))
        Store.saveAmount(app, 3000)
        val now = System.currentTimeMillis()
        listOf("EE261211.2338.27576686", "EE261211.2341.27577102", "EE261211.2344.27578810").forEachIndexed { i, tix ->
            Store.recordBuy(app, Buy(now - (3 - i) * 95_000L, "657450000", 3000, tix, -1), 26_820L)
        }
    }

    private fun shot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        // The live dot pulses forever: drive the clock by hand or the test never goes idle.
        compose.mainClock.autoAdvance = false
        compose.setContent {
            GoatTheme(darkOverride = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
            }
        }
        compose.mainClock.advanceTimeBy(600)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun homeRunningDark() {
        val vm = MainViewModel(app)
        shot("home-running-dark", true) {
            HomeScreen(vm, LoopStatus(running = true, number = "659995999", tries = 37, today = 7, balance = 26_820))
        }
    }

    @Test fun homeStoppedLight() {
        val vm = MainViewModel(app)
        shot("home-stopped-light", false) { HomeScreen(vm, LoopStatus(today = 3, balance = 26_820)) }
    }

    @Test fun homeFullDark() {
        val vm = MainViewModel(app)
        shot("home-limit-dark", true) {
            HomeScreen(vm, LoopStatus(today = 20, tries = 112, balance = 4_200, lastStop = com.xawile.goatnuuge.engine.StopReason.LIMIT_COUNT))
        }
    }

    @Test fun signInDark() {
        val vm = MainViewModel(app)
        shot("signin-dark", true) { SignInScreen(vm) }
    }

    @Test fun permissionsLight() {
        val vm = MainViewModel(app)
        shot("permissions-light", false) { PermissionsScreen(vm) }
    }
}
