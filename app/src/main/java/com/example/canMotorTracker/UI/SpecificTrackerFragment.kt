package com.example.canMotorTracker.UI

import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import android.widget.Toast
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.MutableLiveData
import androidx.navigation.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.canMotorTracker.adapters.DataRecyclerViewAdapter
import com.example.canMotorTracker.data.AuthenticationStatus
import com.example.canMotorTracker.data.Constants.APP_MESSAGE_SUBSCRIBE_TO_TRACKER
import com.example.canMotorTracker.data.Constants.APP_MESSAGE_TRACKER_INFO_JUST_RECEIVED
import com.example.canMotorTracker.data.Constants.APP_MESSAGE_TRACKER_RECEIVING_INFO
import com.example.canMotorTracker.data.Constants.APP_MESSAGE_TRACKER_TOPIC_PROBLEM
import com.example.canMotorTracker.data.Constants.APP_MESSAGE_UNSUBSCRIBE_FROM_TRACKER
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_AUTOUPDATE
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_DEFAULT_AUTOUPDATE
import com.example.canMotorTracker.data.Constants.APP_TOAST_SUBSCRIPTION_FAILED
import com.example.canMotorTracker.data.Constants.APP_TOAST_SUBSCRIPTION_SUCCESS
import com.example.canMotorTracker.data.Constants.APP_TOAST_TRACKERS_DOWNLOAD_FAILED
import com.example.canMotorTracker.data.Constants.APP_TRACKER_INFO_REFRESH_PERIOD
import com.example.canMotorTracker.data.Constants.APP_TRACKER_ITEM_OPTIONS_CANCEL
import com.example.canMotorTracker.data.Constants.APP_TRACKER_ITEM_OPTIONS_SUBSCRIBE
import com.example.canMotorTracker.data.Constants.APP_TRACKER_ITEM_OPTIONS_UNSUBSCRIBE
import com.example.canMotorTracker.data.Data_TrackerInfo
import com.example.canMotorTracker.data.DownloadStatus
import com.example.canMotorTracker.databinding.BasicPopupWindowBinding
import com.example.canMotorTracker.databinding.FragmentSpecificTrackerBinding
import com.example.canMotorTracker.utils.Utils.getArrayListDeepCopy
import com.example.canMotorTracker.utils.Utils.performTimerEvent
import com.example.canMotorTracker.viewmodels.MainActivityViewModel
import com.example.canMotorTracker.viewmodels.TrackerViewModel
import dagger.hilt.android.AndroidEntryPoint
import java.util.Timer

@AndroidEntryPoint
class SpecificTrackerFragment() : Fragment() {
    private val mainViewModel: MainActivityViewModel by activityViewModels()
    private val trackerViewModel: TrackerViewModel by activityViewModels()
    private lateinit var binding: FragmentSpecificTrackerBinding
    private lateinit var popupBinding: BasicPopupWindowBinding

    private val dataRecyclerViewAdapter by lazy { DataRecyclerViewAdapter() }
    private lateinit var authState: MutableLiveData<AuthenticationStatus>
    private lateinit var trackerDownloadState: MutableLiveData<DownloadStatus<ArrayList<Data_TrackerInfo>>>
    private var event_timer = Timer()

    private lateinit var currentTracker: Data_TrackerInfo


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        binding = FragmentSpecificTrackerBinding.inflate(layoutInflater)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (trackerViewModel.getSelectedTracker() == null) {
            throw(IllegalStateException("SpecificTrackerFragment: no tracker is selected."))
        }
        currentTracker = trackerViewModel.getSelectedTracker()!!
        updateSubscribeButton()

        binding.trackerId.text = currentTracker.trackerId!!.toString()

        binding.topicState.text = APP_MESSAGE_TRACKER_RECEIVING_INFO

        val trackerDataList = trackerViewModel.selectedTrackerDataList.value!!
        dataRecyclerViewAdapter.differ.submitList(trackerDataList)
        binding.apply {
            infoRecyclerView.apply {
                layoutManager = LinearLayoutManager(activity)
                adapter = dataRecyclerViewAdapter
            }
        }

        trackerViewModel.resetAuthValidity()
        trackerViewModel.resetMqttTopicValidity()
        trackerViewModel.selectedTrackerDataList.observe(viewLifecycleOwner) {
            cancelTimerEvent()

            if (it.isEmpty()) {
                binding.topicState.text = APP_MESSAGE_TRACKER_TOPIC_PROBLEM
            } else {
                binding.topicState.text = APP_MESSAGE_TRACKER_INFO_JUST_RECEIVED
                performTimerEvent({
                    binding.topicState.text = APP_MESSAGE_TRACKER_RECEIVING_INFO
                }, 500L)
            }
            dataRecyclerViewAdapter.differ.submitList(getArrayListDeepCopy(it))

            if (!trackerViewModel.isMqttTopicValid()) {
                reloadFragment()
            } else {
                startReloadTimer()
            }
        }

        binding.subscribeButton.setOnClickListener {
            if (trackerViewModel.getSelectedTracker()!!.isSubscribed!!) {
                createPopupWindow(APP_MESSAGE_UNSUBSCRIBE_FROM_TRACKER, true, APP_TRACKER_ITEM_OPTIONS_UNSUBSCRIBE) {
                    val allowed = !(trackerDownloadState.value is DownloadStatus.Progress || trackerDownloadState.value is DownloadStatus.WeakProgress)
                    if (allowed) {
                        trackerViewModel.unsubscribeFromTracker(authState, tokenString = mainViewModel.getTokenString())
                    }
                    allowed
                }
            } else {
                createPopupWindow(APP_MESSAGE_SUBSCRIBE_TO_TRACKER, false, APP_TRACKER_ITEM_OPTIONS_SUBSCRIBE) {
                    val allowed = !(trackerDownloadState.value is DownloadStatus.Progress || trackerDownloadState.value is DownloadStatus.WeakProgress)
                    if (allowed) {
                        trackerViewModel.subscribeToTracker(authState, password = popupBinding.enterText.text.toString(), tokenString = mainViewModel.getTokenString())
                    }
                    allowed
                }
            }
        }

        initSubscriptionObservers()
        initDownloadObservers()

        if (trackerViewModel.getSelectedTracker()!!.isSubscribed!!) {
            trackerViewModel.subscribeToTrackerMqtt(mainViewModel.getTokenString())
        }
    }

    private fun createPopupWindow(warning: String, editTextHidden: Boolean, yesText: String, noText: String = APP_TRACKER_ITEM_OPTIONS_CANCEL, affirmativeFunc: ()->Boolean) {
        popupBinding = BasicPopupWindowBinding.inflate(layoutInflater)
        val popupView: View = popupBinding.root

        val width = ConstraintLayout.LayoutParams.WRAP_CONTENT
        val height = ConstraintLayout.LayoutParams.WRAP_CONTENT

        val popupWindow = PopupWindow(popupView, width, height, true)
        popupBinding.popupText.text = warning
        popupBinding.yesButton.text = yesText
        popupBinding.noButton.text = noText

        if (editTextHidden) {
            popupBinding.enterText.isEnabled = false
            popupBinding.enterText.visibility = View.GONE
        }

        popupBinding.yesButton.setOnClickListener {
            val result = affirmativeFunc()
            if (result) {
                popupWindow.dismiss()
            }
        }
        popupBinding.noButton.setOnClickListener {
            popupWindow.dismiss()
        }

        popupWindow.showAtLocation(this.view, Gravity.CENTER, 0, 0)
        popupWindow.setOnDismissListener { }
    }

    private fun initSubscriptionObservers() {
        authState = MutableLiveData()
        authState.observe(viewLifecycleOwner) {authStatus->
            when (authStatus) {
                is AuthenticationStatus.Success -> {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(activity, "$APP_TOAST_SUBSCRIPTION_SUCCESS.", Toast.LENGTH_SHORT).show()
                    binding.subscribeButton.isEnabled = true
                    currentTracker.isSubscribed = !currentTracker.isSubscribed!!
                    if (currentTracker.isSubscribed!!) {
                        trackerViewModel.subscribeToTrackerMqtt(mainViewModel.getTokenString())
                    } else {
                        trackerViewModel.unsubscribeFromLastMqttTopic()
                    }
                    updateSubscribeButton()
                    Log.d("APP_DEBUGGER", "Successful send")
                }
                is AuthenticationStatus.Error -> {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(activity, "$APP_TOAST_SUBSCRIPTION_FAILED: ${authStatus.message}", Toast.LENGTH_LONG).show()
                    binding.subscribeButton.isEnabled = true
                    Log.d("APP_DEBUGGER", authStatus.message)

                    if (!trackerViewModel.isAuthValid()) {
                        (requireActivity() as MainActivity).logOut()
                    }
                }
                is AuthenticationStatus.Progress -> {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.subscribeButton.isEnabled = false
                }
            }
        }
    }

    private fun initDownloadObservers() {
        trackerDownloadState = MutableLiveData()
        trackerDownloadState.observe(viewLifecycleOwner) { downloadStatus ->

            when (downloadStatus) {
                is DownloadStatus.Progress -> {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.subscribeButton.isEnabled = false
                }
                is DownloadStatus.WeakProgress -> {
                    Toast.makeText(activity, downloadStatus.message, Toast.LENGTH_LONG).show()
                }
                is DownloadStatus.Error -> {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(activity, "$APP_TOAST_TRACKERS_DOWNLOAD_FAILED: ${downloadStatus.message}", Toast.LENGTH_LONG).show()
                    binding.subscribeButton.isEnabled = true

                    if (!trackerViewModel.isAuthValid()) {
                        (requireActivity() as MainActivity).logOut()
                    }
                }
                is DownloadStatus.Success<ArrayList<Data_TrackerInfo>> -> {
                    binding.progressBar.visibility = View.GONE
                    binding.subscribeButton.isEnabled = true

                    if (trackerViewModel.getSelectedTracker() == null) {
                        requireView().findNavController()
                            .navigate(SpecificTrackerFragmentDirections.actionSpecificTrackerFragmentToFragmentContainer())
                    } else {
                        if (trackerViewModel.getSelectedTracker()!!.trackerId != currentTracker.trackerId) {
                            currentTracker = trackerViewModel.getSelectedTracker()!!
                            binding.trackerId.text = currentTracker.trackerId
                        }
                        trackerViewModel.subscribeToTrackerMqtt(mainViewModel.getTokenString())

                        startReloadTimer()
                    }
                }
                else -> {
                    throw IllegalStateException()
                }
            }
        }
    }

    private fun updateSubscribeButton() {
        if (currentTracker.isSubscribed!!) {
            binding.subscribeButton.text = APP_TRACKER_ITEM_OPTIONS_UNSUBSCRIBE
        } else {
            binding.subscribeButton.text = APP_TRACKER_ITEM_OPTIONS_SUBSCRIBE
        }
    }

    fun openTrackerSubscriptionMenu() {
        binding.subscribeButton.performClick()
    }

    fun reloadFragment(fromTimer: Boolean = false) {
        if (!(fromTimer && !mainViewModel.getPreference(APP_PREFERENCES_AUTOUPDATE, APP_PREFERENCES_DEFAULT_AUTOUPDATE))) {
            val downloadPossible = !(authState.value is AuthenticationStatus.Progress) && !(trackerDownloadState.value is DownloadStatus.Progress || trackerDownloadState.value is DownloadStatus.WeakProgress)
            when (downloadPossible) {
                true -> {
                    trackerViewModel.unsubscribeFromLastMqttTopic()
                    trackerViewModel.downloadTrackers(trackerDownloadState, mainViewModel.getTokenString())
                }
                else -> {
                    Log.d("APP_DEBUGGER", "Not reloading current fragment because of an unfinished process.")
                }
            }
        }

        if (fromTimer) {
            startReloadTimer()
        }
    }

    private fun startReloadTimer() {
        cancelTimerEvent()
        performTimerEvent({
            reloadFragment(true)
        }, APP_TRACKER_INFO_REFRESH_PERIOD, event_timer)
    }

    private fun cancelTimerEvent() {
        event_timer.cancel()
        event_timer = Timer()
    }


    override fun onResume() {
        super.onResume()
        startReloadTimer()
    }

    override fun onPause() {
        super.onPause()
        cancelTimerEvent()
    }

    override fun onDestroy() {
        super.onDestroy()
        trackerViewModel.unsubscribeFromLastMqttTopic()
    }
}