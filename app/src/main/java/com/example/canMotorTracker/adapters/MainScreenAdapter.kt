package com.example.canMotorTracker.adapters

import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.canMotorTracker.UI.TrackerBatchFragment

class MainScreenAdapter(fragment: Fragment): FragmentStateAdapter(fragment) {
    private var trackerCount: Int = 0

    fun setTrackerCount(count: Int) {
        trackerCount = count
    }

    override fun getItemCount(): Int {
        return Math.ceil(trackerCount.toDouble() / TRACKER_AMOUNT_PER_PAGE).toInt()
    }

    override fun createFragment(position: Int): Fragment {
        return TrackerBatchFragment.newInstance(position)
    }

    companion object {
        const val TRACKER_AMOUNT_PER_PAGE = 10
    }
}