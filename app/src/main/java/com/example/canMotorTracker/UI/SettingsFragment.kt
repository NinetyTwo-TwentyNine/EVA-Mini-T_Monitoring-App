package com.example.canMotorTracker.UI

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.findNavController
import com.example.canMotorTracker.R
import com.example.canMotorTracker.data.Constants.APP_EMAIL_SELECTOR_OPTIONS_NEW_ACCOUNT
import com.example.canMotorTracker.data.Constants.API_SERVER_LINK
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_AUTOUPDATE
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_STAY
import com.example.canMotorTracker.databinding.FragmentSettingsBinding
import com.example.canMotorTracker.utils.Utils.getArrayListDeepCopy
import com.example.canMotorTracker.viewmodels.MainActivityViewModel
import com.example.canMotorTracker.viewmodels.TrackerViewModel
import dagger.hilt.android.AndroidEntryPoint


@AndroidEntryPoint
class SettingsFragment : Fragment() {
    private val mainViewModel: MainActivityViewModel by activityViewModels()
    private val trackerViewModel: TrackerViewModel by activityViewModels()
    private lateinit var binding: FragmentSettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.enablePushesCheckBox.isChecked =
            mainViewModel.getPreference(APP_PREFERENCES_AUTOUPDATE, false)
        binding.staySignedInCheckBox.isChecked =
            mainViewModel.getPreference(APP_PREFERENCES_STAY, false)

        binding.enablePushesCheckBox.setOnCheckedChangeListener { v, checked ->
            mainViewModel.editPreferences(APP_PREFERENCES_AUTOUPDATE, checked)
        }
        binding.staySignedInCheckBox.setOnCheckedChangeListener() { v, checked ->
            mainViewModel.editPreferences(APP_PREFERENCES_STAY, checked)
        }

        val email_list = getArrayListDeepCopy(mainViewModel.getKnownUserEmails())
        email_list.add(APP_EMAIL_SELECTOR_OPTIONS_NEW_ACCOUNT)
        binding.emailSelectionSpinner.adapter = ArrayAdapter(
            (activity as MainActivity),
            R.layout.spinner_item,
            email_list
        ).also { adapter ->
            adapter.setDropDownViewResource(R.layout.spinner_dropdown_item)
        }
        for (i in 0 until binding.emailSelectionSpinner.adapter.count) {
            if (binding.emailSelectionSpinner.getItemAtPosition(i).toString() == mainViewModel.getUserEmail()) {
                binding.emailSelectionSpinner.setSelection(i)
                break
            }
            if (i == binding.emailSelectionSpinner.adapter.count) {
                throw(IllegalStateException("SettingsFragment: failed to select user's email, none of the options match."))
            }
        }
        binding.emailSelectionSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    val chosenEmail = parent!!.getItemAtPosition(position).toString()
                    if (chosenEmail == APP_EMAIL_SELECTOR_OPTIONS_NEW_ACCOUNT) {
                        switchUser(null)
                    } else if (chosenEmail != mainViewModel.getUserEmail()) {
                        switchUser(chosenEmail)
                    }
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }

        val tracker_list = arrayListOf("")
        trackerViewModel.getTrackerList().forEach {
            if (it.isSubscribed!!) {
                tracker_list.add(it.trackerId!!.toString())
            }
        }
        binding.trackerSelectionSpinner.adapter = ArrayAdapter(
            (activity as MainActivity),
            R.layout.spinner_item,
            tracker_list
        ).also { adapter ->
            adapter.setDropDownViewResource(R.layout.spinner_dropdown_item)
        }
        binding.trackerSelectionSpinner.setSelection(0)
        binding.trackerSelectionSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    val selectedItem = parent!!.getItemAtPosition(position).toString()
                    if (selectedItem.isNotBlank()) {
                        binding.trackerSelectionText.visibility = View.GONE

                        val trackerId = selectedItem
                        trackerViewModel.selectTracker(trackerId)

                        requireView().findNavController()
                            .navigate(SettingsFragmentDirections.actionSettingsFragmentToSpecificTrackerFragment())
                    }
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }


        binding.logoutTrigger.setOnClickListener {
            (requireActivity() as MainActivity).logOut(true)
        }

        binding.contactUsTextView.setOnClickListener {
            var url = API_SERVER_LINK
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                url = "http://$url"
            }
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(browserIntent)
        }
    }

    private fun switchUser(chosenEmail: String? = null) {
        mainViewModel.switchAccount(chosenEmail)
        (activity as MainActivity).title = resources.getString(R.string.app_name)

        requireView().findNavController()
            .navigate(SettingsFragmentDirections.actionSettingsFragmentToLoginFragment())
    }

}