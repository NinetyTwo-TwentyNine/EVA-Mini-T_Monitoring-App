package com.example.canMotorTracker.UI

import android.annotation.SuppressLint
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.findNavController
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.canMotorTracker.adapters.DataRecyclerViewAdapter
import com.example.canMotorTracker.data.BleConnectionState
import com.example.canMotorTracker.data.Constants.APP_BLE_STATUS_AUTHENTICATING
import com.example.canMotorTracker.data.Constants.APP_BLE_STATUS_CONNECTED
import com.example.canMotorTracker.data.Constants.APP_BLE_STATUS_CONNECTING
import com.example.canMotorTracker.data.Constants.APP_BLE_STATUS_DISCONNECTED
import com.example.canMotorTracker.data.Constants.APP_BLE_STATUS_DISCOVERING
import com.example.canMotorTracker.data.Constants.APP_BLE_STATUS_FAILED
import com.example.canMotorTracker.data.Constants.APP_BLE_STATUS_PREPARING
import com.example.canMotorTracker.data.Constants.APP_TOAST_BLUETOOTH_DATA_SENDING_NOT_AVAILABLE
import com.example.canMotorTracker.data.Constants.APP_TOAST_BLUETOOTH_NOT_AVAILABLE
import com.example.canMotorTracker.data.Data_StringString
import com.example.canMotorTracker.databinding.FragmentBluetoothPickerBinding
import com.example.canMotorTracker.utils.Utils.performTimerEvent
import com.example.canMotorTracker.viewmodels.BleViewModel
import com.example.canMotorTracker.viewmodels.MainActivityViewModel
import dagger.hilt.android.AndroidEntryPoint

@SuppressLint("MissingPermission")
@AndroidEntryPoint
class BluetoothPickerFragment : Fragment() {
    private val mainViewModel: MainActivityViewModel by activityViewModels()
    private val bleViewModel: BleViewModel by activityViewModels()

    private lateinit var binding: FragmentBluetoothPickerBinding
    private lateinit var bleRecyclerViewAdapter: DataRecyclerViewAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        binding = FragmentBluetoothPickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.deviceId.text = "No device selected."
        binding.connectionState.text = ""
        binding.connectButton.isEnabled = false

        bleRecyclerViewAdapter = DataRecyclerViewAdapter(clickFunction = {
            if (bleViewModel.connectionState.value == BleConnectionState.DISCONNECTED || bleViewModel.connectionState.value == BleConnectionState.ERROR) {
                bleViewModel.selectDevice(it)
                if (bleViewModel.getSelectedDevice() != null) {
                    binding.deviceId.text = bleViewModel.getSelectedDevice()!!.address
                    binding.connectButton.isEnabled = true
                }
            }
        }, valueFieldIsPrimary = true)

        bleRecyclerViewAdapter.differ.submitList(arrayListOf())
        binding.apply {
            bleRecyclerView.apply {
                layoutManager = LinearLayoutManager(activity)
                adapter = bleRecyclerViewAdapter
            }
        }

        bleViewModel.discoveredDevices.observe(viewLifecycleOwner) {
            val items = it.map { device ->
                Data_StringString(title = (device.name ?: "Unknown device"), value = device.address)
            }
            if (bleViewModel.getSelectedDevice() == null) {
                binding.deviceId.text = "No device selected."
                binding.connectionState.text = ""
                binding.connectButton.isEnabled = false
            }

            bleRecyclerViewAdapter.differ.submitList(items)
        }

        bleViewModel.connectionState.observe(viewLifecycleOwner) {
            binding.connectButton.isEnabled = (it == BleConnectionState.DISCONNECTED || it == BleConnectionState.ERROR) && bleViewModel.getSelectedDevice() != null
            when (it) {
                BleConnectionState.DISCONNECTED -> {
                    binding.connectionState.text = APP_BLE_STATUS_DISCONNECTED
                    if (bleViewModel.getSelectedDevice() == null) {
                        binding.deviceId.text = ""
                    }
                }
                BleConnectionState.CONNECTING -> {
                    binding.connectionState.text = APP_BLE_STATUS_CONNECTING
                }
                BleConnectionState.CONNECTED, BleConnectionState.DISCOVERING_SERVICES -> {
                    binding.connectionState.text = APP_BLE_STATUS_DISCOVERING
                }
                BleConnectionState.SERVICES_READY -> {
                    binding.connectionState.text = APP_BLE_STATUS_PREPARING
                }
                BleConnectionState.AUTHENTICATING -> {
                    binding.connectionState.text = APP_BLE_STATUS_AUTHENTICATING
                }
                BleConnectionState.READY -> {
                    binding.connectionState.text = APP_BLE_STATUS_CONNECTED

                    performTimerEvent({
                        requireView().findNavController()
                            .navigate(BluetoothPickerFragmentDirections.actionBluetoothPickerFragmentToBluetoothReaderFragment())
                    }, 500L)
                }
                BleConnectionState.ERROR -> {
                    binding.connectionState.text = APP_BLE_STATUS_FAILED
                    if (bleViewModel.getSelectedDevice() == null) {
                        binding.deviceId.text = ""
                    }
                }
            }
        }
        
        binding.connectButton.setOnClickListener { 
            mainViewModel.updateBluetoothAdapter(requireContext())
            bleViewModel.connectSelectedDevice(mainViewModel.getBluetoothAdapter())
        }

        initiateBluetoothSetup()
    }

    fun initiateBluetoothSetup() {
        mainViewModel.updateBluetoothAdapter(requireActivity())
        val adapter = mainViewModel.getBluetoothAdapter()

        if (adapter == null || !adapter.isEnabled) {
            Toast.makeText(requireActivity(), "$APP_TOAST_BLUETOOTH_NOT_AVAILABLE\n" + APP_TOAST_BLUETOOTH_DATA_SENDING_NOT_AVAILABLE, Toast.LENGTH_SHORT).show()
            return
        }

        bleViewModel.enableSearch(adapter)
    }

    override fun onDestroy() {
        if (mainViewModel.isBluetoothAvailable() == true) {
            bleViewModel.disableSearch()
        }
        super.onDestroy()
    }
}