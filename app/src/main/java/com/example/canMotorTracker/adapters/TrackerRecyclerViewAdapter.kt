package com.example.canMotorTracker.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.recyclerview.widget.AsyncListDiffer
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.example.canMotorTracker.R
import com.example.canMotorTracker.data.Constants.APP_TRACKER_ITEM_OPTIONS_OPEN
import com.example.canMotorTracker.data.Constants.APP_TRACKER_ITEM_OPTIONS_SUBSCRIBE
import com.example.canMotorTracker.data.Constants.APP_TRACKER_ITEM_OPTIONS_UNSUBSCRIBE
import com.example.canMotorTracker.data.Data_TrackerInfo
import com.example.canMotorTracker.databinding.TrackerItemBinding
import java.util.Calendar


class TrackerRecyclerViewAdapter(private val openFunction: (String) -> Unit,
                                 private val subscribeFunction: (String, Boolean, Boolean) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private lateinit var binding: TrackerItemBinding

    class ItemViewHolder(private val binding: TrackerItemBinding, private val recycler: TrackerRecyclerViewAdapter) :
        RecyclerView.ViewHolder(binding.root) {
        fun setTracker(item: Data_TrackerInfo) {
            binding.apply {
                val c = Calendar.getInstance()
                c.timeInMillis = item.lastTimeActive!!

                trackerId.text = "${item.trackerId}"
                isSubscribed.text = when(item.isSubscribed) {
                    true -> "☑"
                    else -> "☒"
                }
                lastActive.text = c.time.toString()
                currentParams.text = when (item.isAuthenticated) {
                    true -> "Authenticated"
                    else -> "Not authenticated"
                }

                optionsSpinner.adapter = ArrayAdapter((optionsSpinner.context), R.layout.invisible_spinner_item, arrayListOf(
                    "", APP_TRACKER_ITEM_OPTIONS_OPEN, APP_TRACKER_ITEM_OPTIONS_SUBSCRIBE, APP_TRACKER_ITEM_OPTIONS_UNSUBSCRIBE)).also { adapter ->
                    adapter.setDropDownViewResource(R.layout.spinner_dropdown_item)
                }
                optionsSpinner.onItemSelectedListener = object: AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                        when (optionsSpinner.getItemAtPosition(position)) {
                            APP_TRACKER_ITEM_OPTIONS_OPEN -> recycler.openFunction(item.trackerId!!)
                            APP_TRACKER_ITEM_OPTIONS_SUBSCRIBE -> recycler.subscribeFunction(item.trackerId!!, true, item.isSubscribed!!)
                            APP_TRACKER_ITEM_OPTIONS_UNSUBSCRIBE -> recycler.subscribeFunction(item.trackerId!!, false, item.isSubscribed!!)
                        }
                    }
                    override fun onNothingSelected(parent: AdapterView<*>?) {}
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        binding = TrackerItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ItemViewHolder(binding, this)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        (holder as ItemViewHolder).setTracker(differ.currentList[position])
        //holder.setIsRecyclable(false)
    }

    override fun getItemCount(): Int {
        return differ.currentList.size
    }

    private val differCallback = object : DiffUtil.ItemCallback<Data_TrackerInfo>() {
        override fun areItemsTheSame(oldItem: Data_TrackerInfo, newItem: Data_TrackerInfo): Boolean {
            return oldItem.trackerId == newItem.trackerId
        }

        override fun areContentsTheSame(oldItem: Data_TrackerInfo, newItem: Data_TrackerInfo): Boolean {
            return oldItem == newItem
        }
    }

    val differ = AsyncListDiffer(this, differCallback)
}