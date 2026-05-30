package com.example

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.example.ui.PrintNowApp
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodels.PrintNowViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun greeting_screenshot() {
    composeTestRule.setContent { MyApplicationTheme { androidx.compose.material3.Text("PrintNow Application Screen Preview") } }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }

  @Test
  fun full_app_composition_test() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = PrintNowViewModel(app)
    composeTestRule.setContent {
      MyApplicationTheme {
        PrintNowApp(viewModel)
      }
    }
    // Perform standard wait/assert to ensure it composed without crashing
    composeTestRule.waitForIdle()
  }
}
