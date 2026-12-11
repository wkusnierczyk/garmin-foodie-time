package io.github.wkusnierczyk.foodietime

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private lateinit var store: Store
    private var refused by mutableStateOf(false)

    private val permissions =
        registerForActivityResult(RequestMultiplePermissions()) {
            // Without the notifications it still serves the watch, so only the position decides.
            refused = !FollowService.allowed(this)
            if (!refused) start()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = Store.of(this)
        setContent {
            val config by store.config.collectAsStateWithLifecycle()
            val following by store.following.collectAsStateWithLifecycle()
            val status by Status.now.collectAsStateWithLifecycle()
            val now by produceState(FollowService.now()) {
                while (true) {
                    delay(5_000)
                    value = FollowService.now()
                }
            }
            FoodieTheme {
                Screen(
                    State(config, status, following, refused, now),
                    onFollow = ::follow,
                    onConfig = store::save,
                    onPermissions = {
                        startActivity(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
                    },
                )
            }
        }
    }

    /** Opening the app is how a service that ended comes back, and the permission may have changed meanwhile. */
    override fun onStart() {
        super.onStart()
        val allowed = FollowService.allowed(this)
        refused = store.following.value && !allowed
        if (store.following.value && allowed) FollowService.start(this)
    }

    private fun follow(on: Boolean) {
        if (!on) {
            store.follow(false)
            stopService(Intent(this, FollowService::class.java))
        } else if (FollowService.allowed(this)) {
            start()
        } else {
            val asked = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) asked += Manifest.permission.POST_NOTIFICATIONS
            permissions.launch(asked.toTypedArray())
        }
    }

    private fun start() {
        store.follow(true)
        FollowService.start(this)
    }
}
