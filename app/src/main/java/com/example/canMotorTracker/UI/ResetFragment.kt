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
import androidx.navigation.findNavController
import com.example.canMotorTracker.data.AuthenticationStatus
import com.example.canMotorTracker.data.Constants.APP_MIN_PASSWORD_LENGTH
import com.example.canMotorTracker.data.Constants.APP_TOAST_PASSWORD_TOO_SHORT
import com.example.canMotorTracker.data.Constants.APP_TOAST_RESET_SEND_FAILED
import com.example.canMotorTracker.data.Constants.APP_TOAST_RESET_SEND_SUCCESS
import com.example.canMotorTracker.databinding.FragmentResetBinding
import com.example.canMotorTracker.utils.Utils.getBlankStringsChecker
import com.example.canMotorTracker.viewmodels.MainActivityViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ResetFragment : Fragment() {
    private val viewModel: MainActivityViewModel by activityViewModels()
    private lateinit var binding: FragmentResetBinding
    private lateinit var setButtonState: ()->Unit

    private lateinit var authState: MutableLiveData<AuthenticationStatus>

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        binding = FragmentResetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.loginButton.setOnClickListener {
            view.findNavController()
                .navigate(ResetFragmentDirections.actionResetFragmentToLoginFragment())
        }

        setButtonState = {
            if (authState.value != AuthenticationStatus.Progress) {
                binding.resetButton.isEnabled = !(binding.userEmail.text.toString().isBlank() || binding.userPassword.text.toString().isBlank())
            }
        }
        binding.userEmail.addTextChangedListener(getBlankStringsChecker(binding.userEmail, setButtonState))
        binding.userPassword.addTextChangedListener(getBlankStringsChecker(binding.userPassword, setButtonState))

        initObservers()
        binding.resetButton.setOnClickListener {
            if (binding.userPassword.text.toString().count() < APP_MIN_PASSWORD_LENGTH) {
                Toast.makeText(activity, APP_TOAST_PASSWORD_TOO_SHORT, Toast.LENGTH_SHORT).show()
            } else {
                viewModel.sendResetMessage(authState, binding.userEmail.text.toString(), binding.userPassword.text.toString())
            }
        }
    }

    private fun initObservers() {
        authState = MutableLiveData()
        authState.observe(viewLifecycleOwner) {authStatus->
            when (authStatus) {
                is AuthenticationStatus.Success -> {
                    setButtonState()
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(activity, "$APP_TOAST_RESET_SEND_SUCCESS.", Toast.LENGTH_SHORT).show()
                    Log.d("APP_DEBUGGER", "Successful send")
                }
                is AuthenticationStatus.Error -> {
                    setButtonState()
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(activity, "$APP_TOAST_RESET_SEND_FAILED: ${authStatus.message}", Toast.LENGTH_LONG).show()
                    Log.d("APP_DEBUGGER", authStatus.message)
                }
                is AuthenticationStatus.Progress -> {
                    binding.resetButton.isEnabled = false
                    binding.progressBar.visibility = View.VISIBLE
                }
            }
        }
    }
}