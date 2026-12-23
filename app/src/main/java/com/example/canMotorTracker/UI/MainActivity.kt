package com.example.canMotorTracker.UI

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.navigation.findNavController
import androidx.navigation.navOptions
import com.example.canMotorTracker.Bluetooth.BleService
import com.example.canMotorTracker.R
import com.example.canMotorTracker.data.Constants.APP_BLUETOOTH_PERMISSIONS_LIST
import com.example.canMotorTracker.data.Constants.APP_LINK_CONFIRM_EMAIL
import com.example.canMotorTracker.data.Constants.APP_LINK_CONFIRM_RESET
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_AUTOUPDATE
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_DEFAULT_AUTOUPDATE
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_DEFAULT_STAY
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_STAY
import com.example.canMotorTracker.data.Constants.APP_TOAST_BLUETOOTH_DATA_SENDING_NOT_AVAILABLE
import com.example.canMotorTracker.data.Constants.APP_TOAST_NOT_SIGNED_IN
import com.example.canMotorTracker.databinding.ActivityMainBinding
import com.example.canMotorTracker.utils.Utils.performTimerEvent
import com.example.canMotorTracker.viewmodels.BleViewModel
import com.example.canMotorTracker.viewmodels.MainActivityViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val viewModel: MainActivityViewModel by viewModels()
    private val bleViewModel: BleViewModel by viewModels()
    private lateinit var binding: ActivityMainBinding

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(componentName: ComponentName, service: IBinder) {
            bleViewModel.attachService((service as BleService.LocalBinder).getService())

            Log.d("APP_DEBUGGER", "BLE service was initialized.")
        }

        override fun onServiceDisconnected(componentName: ComponentName) {
            bleViewModel.detachService()
        }
    }

    private val gattUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            bleViewModel.handleGattIntent(intent)
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        supportActionBar!!.setBackgroundDrawable(ColorDrawable(Color.parseColor("#05080D")))

        viewModel.editPreferences(
            APP_PREFERENCES_STAY,
            viewModel.getPreference(APP_PREFERENCES_STAY, APP_PREFERENCES_DEFAULT_STAY)
        )
        viewModel.editPreferences(
            APP_PREFERENCES_AUTOUPDATE,
            viewModel.getPreference(APP_PREFERENCES_AUTOUPDATE, APP_PREFERENCES_DEFAULT_AUTOUPDATE)
        )

        for (permission: String in APP_BLUETOOTH_PERMISSIONS_LIST) {
            if (ActivityCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                this.requestPermissions(APP_BLUETOOTH_PERMISSIONS_LIST.toTypedArray(), REQUEST_CODE_LOC_BLUETOOTH)
                return
            }
        }

        handleIntentData()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentData()
    }


    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        val currentFragment = supportFragmentManager.primaryNavigationFragment!!.childFragmentManager.fragments.last()
        when (item.itemId) {
            R.id.settings -> {
                if (!viewModel.isUserSingedIn()) {
                    Toast.makeText(this, APP_TOAST_NOT_SIGNED_IN, Toast.LENGTH_SHORT).show()
                    return false
                } else if (currentFragment::class.java == BluetoothPickerFragment::class.java || currentFragment::class.java == BluetoothReaderFragment::class.java || currentFragment::class.java == SettingsFragment::class.java) {
                    Log.d("TAG", "Refusing to go to settings.")
                    return false
                } else {
                    moveToFragment(R.id.settingsFragment)
                    return true
                }
            }
            R.id.reloadButton -> {
                when (currentFragment::class.java) {
                    FragmentContainer::class.java -> {
                        (currentFragment as FragmentContainer).reloadFragment()
                        return true
                    }
                    SpecificTrackerFragment::class.java -> {
                        (currentFragment as SpecificTrackerFragment).reloadFragment()
                        return true
                    }
                    BluetoothPickerFragment::class.java -> {
                        bleViewModel.failConnection(true)
                        bleViewModel.deselectDevice()
                        bleViewModel.disableSearch()
                        (currentFragment as BluetoothPickerFragment).initiateBluetoothSetup()
                        return true
                    }
                    else -> {
                        Log.d("TAG", "Refusing to reload fragment.")
                        return false
                    }
                }
            }

            R.id.fragment_bluetooth -> {
                if (currentFragment::class.java != BluetoothPickerFragment::class.java && currentFragment::class.java != BluetoothReaderFragment::class.java) {
                    moveToFragment(R.id.bluetoothPickerFragment, true)
                    return true
                } else {
                    Log.d("TAG", "Refusing to go to the bluetooth segment.")
                    return false
                }
            }
            R.id.fragment_login -> {
                if (currentFragment::class.java == BluetoothPickerFragment::class.java || currentFragment::class.java == BluetoothReaderFragment::class.java || currentFragment::class.java == SettingsFragment::class.java) {
                    viewModel.authCheckRequired = true
                    moveToFragment(R.id.loginFragment, true)
                    return true
                } else {
                    Log.d("TAG", "Refusing to go to the account segment.")
                    return false
                }
            }
        }
        return super.onOptionsItemSelected(item)
    }

    @SuppressLint("SuspiciousIndentation")
    private fun handleIntentData() {
        val data: Uri? = intent?.data
        data?.let {
            val key = it.lastPathSegment
            val window = it.pathSegments[0]

            if (arrayListOf(APP_LINK_CONFIRM_EMAIL, APP_LINK_CONFIRM_RESET).contains(window)) {
                viewModel.authCheckRequired = false
                performTimerEvent({
                    if (key != null && !viewModel.isUserSingedIn()) {
                        var currentFragment = supportFragmentManager.primaryNavigationFragment!!.childFragmentManager.fragments.last()
                        if (currentFragment::class.java != LoginFragment::class.java) {
                            moveToFragment(R.id.loginFragment, true)
                            currentFragment = supportFragmentManager.primaryNavigationFragment!!.childFragmentManager.fragments.last()
                        }
                        Log.d("APP_DEBUGGER", "window = ${window}, key = ${key}.")
                        (currentFragment as LoginFragment).confirmationFunction(window, key)
                    }
                }, 50L)
            } else {
                Log.d("APP_DEBUGGER", "MainActivity: Unknown confirmation link supplied (${window}), refusing to go.")
            }
        }
    }

    fun handleSubscriptionButtonPress() {
        performTimerEvent({
            val currentFragment = supportFragmentManager.primaryNavigationFragment!!.childFragmentManager.fragments.last()
            if (currentFragment::class.java != SpecificTrackerFragment::class.java) {
                Log.d("APP_DEBUGGER", "Refusing to perform button press due to wrong fragment class (${currentFragment::class.java}).")
            } else {
                (currentFragment as SpecificTrackerFragment).openTrackerSubscriptionMenu()
            }
        }, 50L)
    }

    fun logOut(editPreferences: Boolean = false) {
        viewModel.signOut()
        if (editPreferences) {
            viewModel.editPreferences(APP_PREFERENCES_STAY, false)
        }
        this.title = resources.getString(R.string.app_name)

        binding.container.findNavController().navigate(R.id.loginFragment)
    }

    private fun moveToFragment(resId: Int, shouldClearStack: Boolean = false) {
        val navController = binding.container.findNavController()
        if (shouldClearStack) {
            navController.navigate(resId, null, navOptions {
                popUpTo(navController.graph.id) {
                    inclusive = true
                }
            })
        } else {
            navController.navigate(resId)
        }
    }


    override fun onStart() {
        super.onStart()
        val serviceIntent = Intent(this, BleService::class.java)
        bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onStop() {
        unbindService(serviceConnection)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        ContextCompat.registerReceiver(this, gattUpdateReceiver, bleViewModel.getIntentFilter(), ContextCompat.RECEIVER_EXPORTED)
        if (bleViewModel.getCurrentService() == null) {
            Log.d("APP_DEBUGGER", "Warning: ble service wasn't initialized!")
            val serviceIntent = Intent(this, BleService::class.java)
            bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE)
        }
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(gattUpdateReceiver)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            REQUEST_CODE_LOC_BLUETOOTH -> if (grantResults.isNotEmpty()) {
                for (gr in grantResults) {
                    if (gr != PackageManager.PERMISSION_GRANTED) {
                        viewModel.setBluetoothAvailable(false)
                        Toast.makeText(this, APP_TOAST_BLUETOOTH_DATA_SENDING_NOT_AVAILABLE, Toast.LENGTH_SHORT).show()
                        return
                    }
                }
            }
            else -> return
        }
    }

    companion object {
        const val REQUEST_CODE_LOC_BLUETOOTH = 4
    }
}