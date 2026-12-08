package com.example.murmur

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.murmur.ui.theme.MurmurTheme
import org.junit.Rule
import org.junit.Test

class MurmurSmokeTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun themeRendersGreetingText() {
    composeTestRule.setContent {
      MurmurTheme {
        androidx.compose.material3.Text("Press the glowing circle and say something.")
      }
    }
    composeTestRule.onNodeWithText("Press the glowing circle and say something.").assertExists()
  }
}
