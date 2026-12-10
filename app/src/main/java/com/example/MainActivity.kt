package com.example

import android.content.ComponentCallbacks2
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MotionCraftApp
import com.example.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
  private var studioViewModelRef: StudioViewModel? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val studioViewModel: StudioViewModel = viewModel()
      studioViewModelRef = studioViewModel
      MotionCraftApp(viewModel = studioViewModel)
    }
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
      level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
    ) {
      studioViewModelRef?.onTrimMemory()
    }
  }
}
