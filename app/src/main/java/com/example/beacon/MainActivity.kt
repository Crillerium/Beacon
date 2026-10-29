package com.example.beacon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.beacon.ui.BeaconViewModel
import com.example.beacon.ui.BeaconApp
import com.example.beacon.ui.theme.BeaconTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as BeaconApplication).container
        setContent {
            BeaconTheme {
                val beaconViewModel: BeaconViewModel = viewModel(
                    factory = BeaconViewModel.Factory(container),
                )
                BeaconApp(
                    viewModel = beaconViewModel,
                    locationProvider = container.locationProvider,
                    photoFileStore = container.photoFileStore,
                )
            }
        }
    }
}
