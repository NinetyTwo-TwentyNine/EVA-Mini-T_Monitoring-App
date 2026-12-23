package com.example.canMotorTracker.viewmodels

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.canMotorTracker.Bluetooth.BleService
import com.example.canMotorTracker.data.BleConnectionState
import com.example.canMotorTracker.data.Constants.APP_BLE_AUTH_RESPONSE_NEGATIVE
import com.example.canMotorTracker.data.Constants.APP_BLE_AUTH_RESPONSE_POSITIVE
import com.example.canMotorTracker.data.Constants.API_SERVER_SALT
import com.example.canMotorTracker.data.Constants.APP_DEVICE_BLUETOOTH_UUID_MAIN_SERVICE
import com.example.canMotorTracker.data.Constants.APP_DEVICE_BLUETOOTH_UUID_UART_CHARACTERISTIC
import com.example.canMotorTracker.data.Constants.APP_TRACKER_BLE_AUTH_MAX_PERIOD
import com.example.canMotorTracker.data.Constants.APP_TRACKER_BLE_CONN_MAX_PERIOD
import com.example.canMotorTracker.data.Constants.APP_TRACKER_BLE_SCAN_PERIOD
import com.example.canMotorTracker.data.Data_BleTrackerInfo
import com.example.canMotorTracker.data.Data_StringString
import com.example.canMotorTracker.utils.Utils.convertTrackerJson
import com.example.canMotorTracker.utils.Utils.performTimerEvent
import com.google.gson.Gson
import java.io.ByteArrayOutputStream
import java.util.Timer
import java.util.UUID

@SuppressLint("MissingPermission")
class BleViewModel: ViewModel() {
    private var bluetoothService: BleService? = null
    private var uartCharacteristic: BluetoothGattCharacteristic? = null

    private var bluetoothScanner: BluetoothLeScanner? = null
    private var isScanning = false

    val discoveredDevices: MutableLiveData<ArrayList<BluetoothDevice>> = MutableLiveData(arrayListOf())
    private var selectedDevice: BluetoothDevice? = null

    private var connectionTimer = Timer()
    private var authenticationTimer = Timer()
    private var scanTimer = Timer()
    private var dataTimer = Timer()

    private val bleTrackerData = ByteArrayOutputStream()

    val connectionState = MutableLiveData(BleConnectionState.DISCONNECTED)
    val selectedTrackerDataList: MutableLiveData<ArrayList<Data_StringString>> = MutableLiveData(arrayListOf())

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device

            Log.d("BLE_SCAN", "FOUND: name=${device.name}, address=${device.address}, rssi=${result.rssi}")

            if (discoveredDevices.value!!.none { it.address == device.address }) {
                Log.d("BLE_SCAN", "device added.")
                discoveredDevices.value!!.add(device)
                discoveredDevices.postValue(discoveredDevices.value)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e("BLE_SCAN", "SCAN FAILED: errorCode=$errorCode")
        }
    }

    fun enableSearch(adapter: BluetoothAdapter) {
        if (isScanning) {
            scanTimer.cancel()
            startScanTimer()
            return
        }

        selectedDevice = null
        discoveredDevices.value!!.clear()
        discoveredDevices.postValue(discoveredDevices.value)

        bluetoothScanner = adapter.bluetoothLeScanner
        bluetoothScanner?.startScan(scanCallback)
        isScanning = true

        startScanTimer()

        Log.d("BLE_SCAN", "BLE scan started.")
    }

    fun disableSearch() {
        if (!isScanning) {
            return
        }

        bluetoothScanner?.stopScan(scanCallback)
        isScanning = false

        scanTimer.cancel()

        Log.d("BLE_SCAN", "BLE scan stopped.")
    }

    fun getCurrentService(): BleService? {
        return bluetoothService
    }

    fun attachService(service: BleService) {
        bluetoothService = service
        Log.d("APP_DEBUGGER", "BLE service attached to BleViewModel.")
    }

    fun detachService() {
        bluetoothService = null
        uartCharacteristic = null

        Log.d("APP_DEBUGGER", "BLE service detached from BleViewModel.")
    }

    fun getIntentFilter(): IntentFilter {
        val filter = IntentFilter()

        filter.addAction(BleService.ACTION_GATT_CONNECTED)
        filter.addAction(BleService.ACTION_GATT_DISCONNECTED)
        filter.addAction(BleService.ACTION_GATT_SERVICES_DISCOVERED)
        filter.addAction(BleService.ACTION_DATA_CHANGED)
        filter.addAction(BleService.ACTION_DATA_READ)

        return filter
    }

    fun handleGattIntent(intent: Intent) {
        when (intent.action) {

            BleService.ACTION_GATT_CONNECTED -> {
                handleGattConnected()
            }

            BleService.ACTION_GATT_DISCONNECTED -> {
                handleGattDisconnected()
            }

            BleService.ACTION_GATT_SERVICES_DISCOVERED -> {
                handleServicesDiscovered()
            }

            BleService.ACTION_DATA_CHANGED -> {
                handleDataChanged(intent)
            }

            BleService.ACTION_DATA_READ -> {
                handleDataRead(intent)
            }
        }
    }

    private fun handleGattConnected() {
        Log.d("BLE_EVENT", "GATT connected.")

        connectionState.value = BleConnectionState.CONNECTED
    }

    private fun handleGattDisconnected() {
        Log.d("BLE_EVENT", "GATT disconnected.")

        connectionTimer.cancel()
        authenticationTimer.cancel()
        
        uartCharacteristic = null

        if (connectionState.value != BleConnectionState.ERROR) {
            connectionState.value = BleConnectionState.DISCONNECTED
        }
    }

    private fun handleServicesDiscovered() {
        Log.d("BLE_EVENT", "GATT services discovered.")

        val services = bluetoothService?.getSupportedGattServices()
        if (services == null) {
            Log.w("BLE_EVENT", "Services discovered event received, but services are unavailable.")

            failConnection()
            return
        }

        val mainService = services.firstOrNull {
            it?.uuid == UUID.fromString(APP_DEVICE_BLUETOOTH_UUID_MAIN_SERVICE)
        }
        if (mainService == null) {
            Log.w("BLE_EVENT", "Required BLE service FFE0 was not found.")

            failConnection()
            return
        }

        val characteristic = mainService.characteristics.firstOrNull {
            it.uuid == UUID.fromString(APP_DEVICE_BLUETOOTH_UUID_UART_CHARACTERISTIC)
        }
        if (characteristic == null) {
            Log.w("BLE_EVENT", "Required BLE characteristic FFE1 was not found.")

            failConnection()
            return
        }

        uartCharacteristic = characteristic

        Log.d("BLE_EVENT", "UART characteristic found: ${characteristic.uuid}")

        connectionState.value = BleConnectionState.SERVICES_READY
        connectionTimer.cancel()

        performTimerEvent({
            bluetoothService?.setCharacteristicNotification(characteristic, true)
        }, 200L)
        performTimerEvent({
            startAuthentication()
        }, 1200L)
    }

    private fun handleDataChanged(intent: Intent) {
        val uuid = intent.getStringExtra(BleService.EXTRA_KEY_UUID)
        val value = intent.getByteArrayExtra(BleService.EXTRA_KEY_VALUE)

        if (uuid == null || value == null) {
            Log.w("BLE_EVENT", "Received DATA_CHANGED without UUID/value.")
            return
        }

        if (!uuid.equals(APP_DEVICE_BLUETOOTH_UUID_UART_CHARACTERISTIC, ignoreCase = true)) {
            return
        }

        Log.d("BLE_EVENT", "Received ${value.size} bytes from UART characteristic.")

        when (connectionState.value) {
            BleConnectionState.AUTHENTICATING -> {
                handleAuthenticationResponse(value)
            }
            BleConnectionState.READY -> {
                bleTrackerData.write(value)

                dataTimer.cancel()
                dataTimer = Timer()
                performTimerEvent({
                    try {
                        val rawString = bleTrackerData.toByteArray().toString(Charsets.UTF_8)
                        Log.d("APP_BLE_DEBUGGER", "stage 1: $rawString")

                        val startIndex = rawString.indexOf('{')
                        val endIndex = rawString.lastIndexOf('}')
                        if (startIndex == -1 || endIndex == -1 || endIndex < startIndex) {
                            throw(IllegalStateException("No valid JSON found in string."))
                        }
                        val jsonString = rawString.substring(startIndex, endIndex + 1)
                        Log.d("APP_BLE_DEBUGGER", "stage 2: $jsonString")

                        val trackerInfo = Gson().fromJson(jsonString, Data_BleTrackerInfo::class.java)
                        Log.d("APP_BLE_DEBUGGER", "stage 3: $trackerInfo")

                        val trackerDataList = arrayListOf<Data_StringString>()
                        convertTrackerJson(trackerDataList, trackerInfo, useGeocoder = false)
                        Log.d("APP_BLE_DEBUGGER", "stage 4: $trackerDataList")

                        selectedTrackerDataList.value = trackerDataList
                        selectedTrackerDataList.postValue(selectedTrackerDataList.value)
                    } catch (e: Exception) {
                        Log.d("APP_BLE_DEBUGGER", "Read a wrong message format: ${value}.")
                        Log.d("APP_BLE_DEBUGGER", e.message.toString())
                    } finally {
                        bleTrackerData.reset()
                    }
                }, 50L, dataTimer)
            }
            else -> {
                Log.d("APP_BLE_DEBUGGER", "Data received in wrong state: ${connectionState.value}.")
            }
        }
    }

    private fun handleDataRead(intent: Intent) {
        val uuid = intent.getStringExtra(BleService.EXTRA_KEY_UUID)
        val value = intent.getByteArrayExtra(BleService.EXTRA_KEY_VALUE)

        if (uuid == null || value == null) {
            Log.w("BLE_EVENT", "Received DATA_READ without UUID/value.")
            return
        }

        Log.d("BLE_EVENT", "Characteristic read: UUID=$uuid, size=${value.size}")
    }

    private fun handleAuthenticationResponse(value: ByteArray) {
        if (value.contentEquals(APP_BLE_AUTH_RESPONSE_POSITIVE)) {
            Log.d("BLE_EVENT", "BLE authentication successful.")

            authenticationTimer.cancel()
            connectionState.value = BleConnectionState.READY
        } else if (value.contentEquals(APP_BLE_AUTH_RESPONSE_NEGATIVE)) {
            Log.w("BLE_EVENT", "BLE authentication rejected.")

            failConnection()
        } else {
            Log.w("BLE_EVENT", "Unknown authentication response: $value.")
        }
    }

    fun failConnection(graceful: Boolean = false) {
        Log.w("BLE_EVENT", "BLE connection attempt failed.")

        connectionTimer.cancel()
        authenticationTimer.cancel()

        uartCharacteristic = null

        connectionState.value = if (graceful) {
            BleConnectionState.DISCONNECTED
        } else {
            BleConnectionState.ERROR
        }
        disconnect()
    }


    fun getSelectedDevice(): BluetoothDevice? {
        return selectedDevice
    }

    fun selectDevice(address: String) {
        val device = discoveredDevices.value!!.find { it.address == address }

        if (device == null) {
            Log.w("BLE_SCAN", "Could not find discovered device with address $address.")
            return
        }

        selectedDevice = device
        Log.d("BLE_SCAN", "Selected device: ${device.name} / ${device.address}")
    }

    fun deselectDevice() {
        selectedDevice = null
        Log.d("BLE_SCAN", "Deselected device.")
    }


    fun connectSelectedDevice(adapter: BluetoothAdapter?): Boolean {
        val device = selectedDevice

        if (adapter == null) {
            Log.w("BLE_EVENT", "Cannot connect: Bluetooth adapter isn't available.")
            return false
        }

        if (device == null) {
            Log.w("BLE_EVENT", "Cannot connect: no device selected.")
            return false
        }

        if (connectionState.value != BleConnectionState.DISCONNECTED && connectionState.value != BleConnectionState.ERROR) {
            Log.w("BLE_EVENT", "Cannot connect: BLE operation is already in progress.")
            return false
        }

        uartCharacteristic = null

        connectionState.value = BleConnectionState.CONNECTING
        startConnectionTimeout()

        val result = connect(adapter, device.address)
        if (!result) {
            connectionTimer.cancel()
            connectionState.value = BleConnectionState.ERROR
        }

        return result
    }

    private fun startAuthentication() {
        connectionState.value = BleConnectionState.AUTHENTICATING
        startAuthenticationTimeout()

        sendData(API_SERVER_SALT.toByteArray(Charsets.UTF_8))
    }


    private fun startConnectionTimeout() {
        connectionTimer.cancel()
        connectionTimer = Timer()
        performTimerEvent({
            Log.w("BLE_EVENT", "BLE connection timeout.")

            connectionState.value = BleConnectionState.ERROR
            disconnect()
        }, APP_TRACKER_BLE_CONN_MAX_PERIOD, connectionTimer)
    }

    private fun startAuthenticationTimeout() {
        authenticationTimer.cancel()
        authenticationTimer = Timer()
        performTimerEvent({
            Log.w("BLE_EVENT", "BLE authentication timeout.")

            connectionState.value = BleConnectionState.ERROR
            disconnect()
        }, APP_TRACKER_BLE_AUTH_MAX_PERIOD, authenticationTimer)
    }

    private fun startScanTimer() {
        scanTimer.cancel()
        scanTimer = Timer()
        performTimerEvent({
            Log.w("BLE_EVENT", "BLE scan timeout.")

            disableSearch()
        }, APP_TRACKER_BLE_SCAN_PERIOD, scanTimer)
    }


    private fun sendData(value: ByteArray): Boolean {
        val service = bluetoothService
        val characteristic = uartCharacteristic

        if (service == null) {
            Log.w("BLE_EVENT", "Cannot send data: BLE service isn't attached.")
            return false
        }

        if (characteristic == null) {
            Log.w("BLE_EVENT", "Cannot send data: UART characteristic isn't ready.")
            return false
        }

        service.writeCharacteristic(characteristic, value)

        Log.d("BLE_EVENT", "Sent ${value.size} bytes over BLE.")

        return true
    }

    private fun connect(bluetoothAdapter: BluetoothAdapter, address: String): Boolean {
        return bluetoothService?.connect(bluetoothAdapter, address) ?: run {
            Log.w("BLE_EVENT", "Cannot connect because BleService isn't attached.")
            false
        }
    }

    private fun disconnect() {
        Log.d("APP_BLE_DEBUGGER", "disconnect called.")
        bluetoothService?.disconnect() ?: run {
            Log.w("BLE_EVENT", "Cannot disconnect because BleService isn't attached.")
            false
        }
    }

}