package com.example.canMotorTracker.UI

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.canMotorTracker.adapters.MainScreenAdapter.Companion.TRACKER_AMOUNT_PER_PAGE
import com.example.canMotorTracker.adapters.TrackerRecyclerViewAdapter
import com.example.canMotorTracker.data.Constants.APP_TOAST_TRACKER_ALREADY_SUBSCRIBED
import com.example.canMotorTracker.data.Constants.APP_TOAST_TRACKER_ALREADY_UNSUBSCRIBED
import com.example.canMotorTracker.data.Data_TrackerInfo
import com.example.canMotorTracker.databinding.FragmentTrackerBatchBinding
import com.example.canMotorTracker.utils.Utils.performTimerEvent
import com.example.canMotorTracker.viewmodels.MainActivityViewModel
import com.example.canMotorTracker.viewmodels.TrackerViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class TrackerBatchFragment() : Fragment() {
    private var index: Int? = null
    private val trackerRecyclerViewAdapter by lazy { TrackerRecyclerViewAdapter(openButtonFunction, subscriptionButtonFunction) }

    private val trackerViewModel: TrackerViewModel by activityViewModels()
    private lateinit var binding: FragmentTrackerBatchBinding

    private lateinit var openButtonFunction: (String)->Unit
    private lateinit var subscriptionButtonFunction: (String, Boolean, Boolean)->Unit


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        binding = FragmentTrackerBatchBinding.inflate(layoutInflater)
        return binding.root
    }

    override fun onViewCreated(itemView: View, savedInstanceState: Bundle?) {
        val args = arguments
        index = args?.getInt("index", 0)

        if (index != null) {
            val trackerList = trackerViewModel.getTrackerList()
            val currentTrackerList = arrayListOf<Data_TrackerInfo>()
            for (i: Int in (TRACKER_AMOUNT_PER_PAGE * index!!)..<(TRACKER_AMOUNT_PER_PAGE * (index!! + 1))) {
                if (i < trackerList.count()) {
                    currentTrackerList.add(trackerList[i])
                } else {
                    break
                }
            }
            Log.d("TAG_FS", "trackerList = $trackerList; page index = $index; currentList = $currentTrackerList.")

            openButtonFunction = { id ->
                trackerViewModel.selectTracker(id)
                requireView().findNavController()
                    .navigate(FragmentContainerDirections.actionFragmentContainerToSpecificTrackerFragment())
            }
            subscriptionButtonFunction = { id, subscribed, was_subscribed ->
                if (subscribed == was_subscribed) {
                    if (subscribed) {
                        Toast.makeText(activity, APP_TOAST_TRACKER_ALREADY_SUBSCRIBED, Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(activity, APP_TOAST_TRACKER_ALREADY_UNSUBSCRIBED, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    trackerViewModel.selectTracker(id)
                    requireView().findNavController()
                        .navigate(FragmentContainerDirections.actionFragmentContainerToSpecificTrackerFragment())

                    (requireActivity() as MainActivity).handleSubscriptionButtonPress()
                }
            }

            trackerRecyclerViewAdapter.differ.submitList(currentTrackerList)
            binding.apply {
                infoRecyclerView.apply {
                    layoutManager = LinearLayoutManager(activity)
                    adapter = trackerRecyclerViewAdapter
                }
            }
        }
    }

    companion object {
        fun newInstance(position: Int): TrackerBatchFragment {
            val fragment = TrackerBatchFragment()
            val args = Bundle()
            args.putInt("index", position)
            fragment.arguments = args
            return fragment
        }
    }
}