package com.example.canMotorTracker.UI

import android.os.Bundle
import android.text.SpannableStringBuilder
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.MutableLiveData
import androidx.navigation.findNavController
import com.example.canMotorTracker.R
import com.example.canMotorTracker.data.AuthenticationStatus
import com.example.canMotorTracker.data.Constants.APP_LINK_CONFIRM_EMAIL
import com.example.canMotorTracker.data.Constants.APP_LINK_CONFIRM_RESET
import com.example.canMotorTracker.data.Constants.APP_MIN_PASSWORD_LENGTH
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_STAY
import com.example.canMotorTracker.data.Constants.APP_TOAST_LOGIN_FAILED
import com.example.canMotorTracker.data.Constants.APP_TOAST_LOGIN_SUCCESS
import com.example.canMotorTracker.databinding.FragmentLoginBinding
import com.example.canMotorTracker.utils.Utils.getBlankStringsChecker
import com.example.canMotorTracker.utils.Utils.performTimerEvent
import com.example.canMotorTracker.viewmodels.MainActivityViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class LoginFragment : Fragment() {
    private val viewModel: MainActivityViewModel by activityViewModels()
    private lateinit var binding: FragmentLoginBinding
    private lateinit var setButtonState: ()->Unit

    private lateinit var authState: MutableLiveData<AuthenticationStatus>

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initializeView()
        initAuthObservers()
        performTimerEvent({
            if (!viewModel.getPreference(APP_PREFERENCES_STAY, false)) {
                viewModel.signOut()
            }
            else if (viewModel.authCheckRequired) {
                viewModel.checkUserAuthentication(authState)
            }
        }, 50L)
    }

    private fun initAuthObservers() {
        authState = MutableLiveData()
        authState.observe(viewLifecycleOwner) {authStatus->
            when (authStatus) {
                is AuthenticationStatus.Success -> {
                    setButtonState()
                    binding.progressBar.visibility = View.GONE

                    performTimerEvent({
                        val success = viewModel.isUserSingedIn()
                        if (success) {
                            Toast.makeText(activity, "$APP_TOAST_LOGIN_SUCCESS.", Toast.LENGTH_SHORT).show()
                            Log.d("APP_DEBUGGER", "Successful login")
                            requireView().findNavController()
                                .navigate(LoginFragmentDirections.actionLoginFragmentToFragmentContainer())
                        } else {
                            val email = viewModel.getUserEmail(true)
                            if (email != null) {
                                binding.userEmail.setText(email)
                            }
                        }
                    }, 50L)
                }
                is AuthenticationStatus.Error -> {
                    setButtonState()
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(activity, "$APP_TOAST_LOGIN_FAILED: ${authStatus.message}", Toast.LENGTH_LONG).show()
                    Log.d("APP_DEBUGGER", authStatus.message)
                }
                is AuthenticationStatus.Progress -> {
                    binding.loginButton.isEnabled = false
                    binding.progressBar.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun initializeView() {
        binding.registerButton.setOnClickListener {
            requireView().findNavController()
                .navigate(LoginFragmentDirections.actionLoginFragmentToRegistrationFragment())
        }
        binding.forgotButton.setOnClickListener {
            requireView().findNavController()
                .navigate(LoginFragmentDirections.actionLoginFragmentToResetFragment())
        }

        setButtonState = {
            if (authState.value != AuthenticationStatus.Progress) {
                binding.loginButton.isEnabled =
                    !(binding.userEmail.text.toString().isBlank() || binding.userPassword.text.toString().isBlank())
                            && binding.userPassword.text.toString().count() >= APP_MIN_PASSWORD_LENGTH
            }
        }

        binding.userEmail.isEnabled = true
        binding.userEmail.addTextChangedListener(getBlankStringsChecker(binding.userEmail, setButtonState))
        binding.userPassword.isEnabled = true
        binding.userPassword.addTextChangedListener(getBlankStringsChecker(binding.userPassword, setButtonState))

        binding.loginButton.setOnClickListener {
            viewModel.signIn(authState, binding.userEmail.text.toString(), binding.userPassword.text.toString(), false)
        }
    }


    fun confirmationFunction(window: String, key: String) {
        if (authState.value == AuthenticationStatus.Progress) {
            Log.d("APP_DEBUGGER", "LoginFragment: auth function called, but the previous one isn't finished.")
        }

        when (window) {
            APP_LINK_CONFIRM_EMAIL -> {
                viewModel.confirmEmail(authState, key)
            }

            APP_LINK_CONFIRM_RESET -> {
                viewModel.confirmPasswordReset(authState, key)
            }
            else -> throw(IllegalArgumentException("LoginFragment: Tried to process unknown link."))
        }
    }
}