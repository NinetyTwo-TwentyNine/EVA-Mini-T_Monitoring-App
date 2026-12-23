package com.example.canMotorTracker.UI

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Observer
import androidx.navigation.findNavController
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.canMotorTracker.adapters.DataRecyclerViewAdapter
import com.example.canMotorTracker.data.BleConnectionState
import com.example.canMotorTracker.data.Constants.APP_MESSAGE_TRACKER_INFO_JUST_RECEIVED
import com.example.canMotorTracker.data.Constants.APP_MESSAGE_TRACKER_RECEIVING_INFO
import com.example.canMotorTracker.data.Constants.APP_TRACKER_BLE_INFO_MAX_PERIOD
import com.example.canMotorTracker.data.Constants.APP_TRACKER_INFO_REFRESH_PERIOD
import com.example.canMotorTracker.databinding.FragmentBluetoothReaderBinding
import com.example.canMotorTracker.utils.Utils.performTimerEvent
import com.example.canMotorTracker.viewmodels.BleViewModel
import com.example.canMotorTracker.viewmodels.MainActivityViewModel
import dagger.hilt.android.AndroidEntryPoint
import java.util.Timer

@AndroidEntryPoint
class BluetoothReaderFragment : Fragment() {
    private val mainViewModel: MainActivityViewModel by activityViewModels()
    private val bleViewModel: BleViewModel by activityViewModels()

    private lateinit var binding: FragmentBluetoothReaderBinding
    private val bleRecyclerViewAdapter by lazy { DataRecyclerViewAdapter() }

    private var event_timer = Timer()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        binding = FragmentBluetoothReaderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (bleViewModel.getSelectedDevice() == null) {
            throw(IllegalStateException("BluetoothReaderFragment opened with no selected device."))
        }

        binding.deviceId.text = bleViewModel.getSelectedDevice()!!.address
        binding.connectionState.text = APP_MESSAGE_TRACKER_RECEIVING_INFO

        binding.disconnectButton.isEnabled = true
        binding.disconnectButton.setOnClickListener {
            cancelTimerEvent()

            bleViewModel.failConnection(true)
            bleViewModel.deselectDevice()

            requireView().findNavController()
                .navigate(BluetoothReaderFragmentDirections.actionBluetoothReaderFragmentToBluetoothPickerFragment())
        }

        bleRecyclerViewAdapter.differ.submitList(arrayListOf())
        binding.apply {
            bleRecyclerView.apply {
                layoutManager = LinearLayoutManager(activity)
                adapter = bleRecyclerViewAdapter
            }
        }

        bleViewModel.selectedTrackerDataList.observe(viewLifecycleOwner) {
            if (it.isNotEmpty()) {
                bleRecyclerViewAdapter.differ.submitList(it)

                binding.connectionState.text = APP_MESSAGE_TRACKER_INFO_JUST_RECEIVED
                performTimerEvent({
                    binding.connectionState.text = APP_MESSAGE_TRACKER_RECEIVING_INFO
                }, 500L)

                startDisconnectTimer()
            }
        }
    }

    private fun startDisconnectTimer() {
        cancelTimerEvent()
        performTimerEvent({
            bleViewModel.failConnection(true)
            bleViewModel.deselectDevice()

            requireView().findNavController()
                .navigate(BluetoothReaderFragmentDirections.actionBluetoothReaderFragmentToBluetoothPickerFragment())
        }, APP_TRACKER_BLE_INFO_MAX_PERIOD, event_timer)
    }

    private fun cancelTimerEvent() {
        event_timer.cancel()
        event_timer = Timer()
    }


    override fun onResume() {
        super.onResume()
        startDisconnectTimer()
    }

    override fun onPause() {
        super.onPause()
        cancelTimerEvent()
    }

    override fun onDestroy() {
        super.onDestroy()
        bleViewModel.failConnection(true)
        bleViewModel.deselectDevice()
    }
}