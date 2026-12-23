package com.example.canMotorTracker.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.AsyncListDiffer
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.example.canMotorTracker.data.Data_StringString
import com.example.canMotorTracker.databinding.SpinnerItemBinding
import com.example.canMotorTracker.databinding.TrackerDataItemBinding


class DataRecyclerViewAdapter(private val clickFunction: ((String) -> Unit)? = null, private val valueFieldIsPrimary: Boolean = false) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private lateinit var binding: TrackerDataItemBinding

    class ItemViewHolder(private val binding: TrackerDataItemBinding, private val recycler: DataRecyclerViewAdapter) :
        RecyclerView.ViewHolder(binding.root) {
        fun setTracker(item: Data_StringString) {
            binding.apply {
                val text = when {
                    item.title != null && item.value != null -> "${item.title}:${System.lineSeparator()}${item.value}"
                    /*
                    item.title != null -> item.title
                    item.value != null -> item.value
                    */
                    else -> throw IllegalArgumentException("DataRecyclerViewAdapter: received a Data_StringString with null values.")
                }
                textMain.text = text
                if (recycler.clickFunction != null) {
                    root.setOnClickListener {
                        if (recycler.valueFieldIsPrimary) {
                            recycler.clickFunction.invoke(item.value!!)
                        } else {
                            recycler.clickFunction.invoke(item.title!!)
                        }
                    }
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        binding = TrackerDataItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ItemViewHolder(binding, this)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        (holder as ItemViewHolder).setTracker(differ.currentList[position])
        //holder.setIsRecyclable(false)
    }

    override fun getItemCount(): Int {
        return differ.currentList.size
    }

    private val differCallback = object : DiffUtil.ItemCallback<Data_StringString>() {
        override fun areItemsTheSame(oldItem: Data_StringString, newItem: Data_StringString): Boolean {
            return ((oldItem.value == newItem.value) && valueFieldIsPrimary) || ((oldItem.title == newItem.title) && !valueFieldIsPrimary)
        }

        override fun areContentsTheSame(oldItem: Data_StringString, newItem: Data_StringString): Boolean {
            return oldItem == newItem
        }
    }

    val differ = AsyncListDiffer(this, differCallback)
}