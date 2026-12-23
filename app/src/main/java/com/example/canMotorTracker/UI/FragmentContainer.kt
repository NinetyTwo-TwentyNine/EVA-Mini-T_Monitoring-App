package com.example.canMotorTracker.UI

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.MutableLiveData
import com.example.canMotorTracker.R
import com.example.canMotorTracker.adapters.MainScreenAdapter
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_AUTOUPDATE
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_DEFAULT_AUTOUPDATE
import com.example.canMotorTracker.data.Constants.APP_TOAST_TRACKERS_DOWNLOAD_FAILED
import com.example.canMotorTracker.data.Constants.APP_TRACKER_INFO_REFRESH_PERIOD
import com.example.canMotorTracker.data.Data_TrackerInfo
import com.example.canMotorTracker.data.DownloadStatus
import com.example.canMotorTracker.databinding.FragmentContainerBinding
import com.example.canMotorTracker.utils.Utils.performTimerEvent
import com.example.canMotorTracker.viewmodels.MainActivityViewModel
import com.example.canMotorTracker.viewmodels.TrackerViewModel
import com.google.android.material.tabs.TabLayoutMediator
import dagger.hilt.android.AndroidEntryPoint
import java.util.Timer

@AndroidEntryPoint
class FragmentContainer : Fragment() {
    private val mainViewModel: MainActivityViewModel by activityViewModels()
    private val trackerViewModel: TrackerViewModel by activityViewModels()
    private lateinit var mainScreenAdapter: MainScreenAdapter
    private lateinit var binding: FragmentContainerBinding

    private lateinit var trackerDownloadState: MutableLiveData<DownloadStatus<ArrayList<Data_TrackerInfo>>>
    private var event_timer = Timer()

    private var pageNumberSave: Int = 0

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        // Inflate the layout for this fragment
        binding = FragmentContainerBinding.inflate(layoutInflater)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initObservers()
        trackerViewModel.resetAuthValidity()
        trackerViewModel.downloadTrackers(trackerDownloadState, mainViewModel.getTokenString())
    }

    override fun onStart() {
        super.onStart()
        (activity as MainActivity).title = resources.getString(R.string.app_tracker_menu)
    }

    private fun setupViewPager2() {
        val trackerCount = trackerViewModel.getTrackerList().count()
        if (trackerCount == 0) {
            Log.d("TAG_FS", "Tracker count is 0 in fragment container.")
        }

        mainScreenAdapter = MainScreenAdapter(this)
        mainScreenAdapter.setTrackerCount(trackerCount)

        binding.fragmentViewPager2.adapter = mainScreenAdapter
        binding.fragmentViewPager2.currentItem = mainScreenAdapter.itemCount / 2

        TabLayoutMediator(binding.tabLayout, binding.fragmentViewPager2) { tab, position ->
            tab.text = position.toString()
        }.attach()

        for (i in 0 until mainScreenAdapter.itemCount) {
            binding.tabLayout.getTabAt(i)?.text = "${i + 1}"
        }

        if (pageNumberSave > 0 && mainScreenAdapter.itemCount > 0) {
            binding.fragmentViewPager2.currentItem = minOf(binding.fragmentViewPager2.adapter!!.itemCount - 1, pageNumberSave - 1)
        }
    }

    private fun initObservers() {
        trackerDownloadState = MutableLiveData()
        trackerDownloadState.observe(viewLifecycleOwner) { downloadStatus ->

            when (downloadStatus) {
                is DownloadStatus.Progress -> {
                    binding.progressBar.visibility = View.VISIBLE
                }
                is DownloadStatus.WeakProgress -> {
                    Toast.makeText(activity, downloadStatus.message, Toast.LENGTH_LONG).show()
                }
                is DownloadStatus.Error -> {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(activity, "$APP_TOAST_TRACKERS_DOWNLOAD_FAILED: ${downloadStatus.message}", Toast.LENGTH_LONG).show()

                    if (!trackerViewModel.isAuthValid()) {
                        (requireActivity() as MainActivity).logOut()
                    }
                }
                is DownloadStatus.Success<ArrayList<Data_TrackerInfo>> -> {
                    binding.progressBar.visibility = View.GONE
                    setupViewPager2()

                    startReloadTimer()
                }
                else -> {
                    throw IllegalStateException()
                }
            }
        }
    }

    fun reloadFragment(fromTimer: Boolean = false) {
        if (!(fromTimer && !mainViewModel.getPreference(APP_PREFERENCES_AUTOUPDATE, APP_PREFERENCES_DEFAULT_AUTOUPDATE))) {
            when (trackerDownloadState.value) {
                is DownloadStatus.Success, is DownloadStatus.Error -> {
                    pageNumberSave = binding.fragmentViewPager2.currentItem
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
}