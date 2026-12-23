package com.example.canMotorTracker.viewmodels

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.canMotorTracker.data.AuthenticationStatus
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_EMAILS_KNOWN
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_EMAIL_LAST
import com.example.canMotorTracker.data.Constants.APP_PREFERENCES_TOKEN_LAST
import com.example.canMotorTracker.data.Data_BaseResponse
import com.example.canMotorTracker.retrofit.APP_AUTH_FUNC_CHECK
import com.example.canMotorTracker.retrofit.APP_AUTH_FUNC_CONFIRM_EMAIL
import com.example.canMotorTracker.retrofit.APP_AUTH_FUNC_CONFIRM_RESET
import com.example.canMotorTracker.retrofit.APP_AUTH_FUNC_LOGIN
import com.example.canMotorTracker.retrofit.APP_AUTH_FUNC_LOGOUT
import com.example.canMotorTracker.retrofit.APP_AUTH_FUNC_REGISTER
import com.example.canMotorTracker.retrofit.APP_AUTH_FUNC_REQUEST_RESET
import com.example.canMotorTracker.retrofit.APP_AUTH_FUNC_TABLE
import com.example.canMotorTracker.retrofit.TrackerService
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.Response
import javax.inject.Inject

@HiltViewModel
class MainActivityViewModel @Inject constructor(
    private val sPreferences: SharedPreferences,
    private val sService: TrackerService
) : ViewModel() {
    private var userSignedIn = false
    private var currentUserEmail: String? = null
    private var currentAuthToken: String? = null

    var authCheckRequired = true

    private var isBluetoothAvailable: Boolean? = null
    private var bluetoothAdapter: BluetoothAdapter? = null

    init {
        Log.d("APP_DEBUGGER", "Created a view model for the main app segment successfully.")
    }

    // ====================================
    // sService usage
    // ====================================

    private fun authenticationBaseFunction(authState: MutableLiveData<AuthenticationStatus>, selectedFunc: Int, key: String? = null, email: String? = null, id: Int? = null, password: String? = null, successCallback: ((Data_BaseResponse)->Unit)? = null, failureCallback: ((Data_BaseResponse)->Unit)? = null) {
        authState.value = AuthenticationStatus.Progress
        viewModelScope.launch {
            try {
                if (!APP_AUTH_FUNC_TABLE.contains(selectedFunc)) {
                    throw(IllegalArgumentException("Invalid authentication func type was supplied (authenticationBaseFunction)."))
                }

                val authResponse: Response<Data_BaseResponse> = when (selectedFunc) {
                    APP_AUTH_FUNC_CHECK -> sService.checkUserAuthentication(key!!)
                    APP_AUTH_FUNC_LOGIN -> sService.logIn(email!!, password!!)
                    APP_AUTH_FUNC_REGISTER -> sService.signUp(email!!, password!!)
                    APP_AUTH_FUNC_LOGOUT -> sService.signOut(key!!)
                    APP_AUTH_FUNC_CONFIRM_EMAIL -> sService.confirmEmail(key!!)
                    APP_AUTH_FUNC_REQUEST_RESET -> sService.requestPasswordReset(email!!, password!!)
                    APP_AUTH_FUNC_CONFIRM_RESET -> sService.confirmPasswordReset(key!!)
                    else -> throw(IllegalStateException("Error: authentication func table doesn't match when table (authenticationBaseFunction)."))
                }

                if (authResponse.isSuccessful) {
                    authState.value = AuthenticationStatus.Success
                    successCallback?.let { it(authResponse.body()!!) }
                } else {
                    val errorResponse = Gson().fromJson(authResponse.errorBody()?.string(), Data_BaseResponse::class.java)
                    if (errorResponse != null) {
                        failureCallback?.invoke(errorResponse)
                        authState.value = AuthenticationStatus.Error(errorResponse.detail ?: "")
                    } else {
                        authState.value = AuthenticationStatus.Error("Unknown server error")
                    }
                }
            } catch (e: Exception) {
                Log.d(
                    "APP_DEBUGGER_SCHEDULE",
                    "Failed attempt to receive a server response (authenticationBaseFunction). Error = ${e.message}."
                )
                authState.value = AuthenticationStatus.Error("Error reading server response")
            }
        }
    }

    fun checkUserAuthentication(authState: MutableLiveData<AuthenticationStatus>) {
        authCheckRequired = false
        val token = getLastAuthToken()
        authenticationBaseFunction(authState, APP_AUTH_FUNC_CHECK, key = getTokenString(token), successCallback = {
            val signedIn = it.booleanResponse[0]!!
            Log.d("APP_DEBUGGER", "Checked user auth: signed in = $signedIn, token = $token.")
            if (signedIn) {
                setUserData(email = getLastUserEmail(), token = token)
            } else {
                setUserData(email = getLastUserEmail(), token = null)
            }
        })
    }

    fun confirmEmail(authState: MutableLiveData<AuthenticationStatus>, key: String) {
        authenticationBaseFunction(authState, APP_AUTH_FUNC_CONFIRM_EMAIL, key = key, successCallback = {
            setUserData(email = it.stringResponse[0]!!)
        })
    }

    fun signIn(authState: MutableLiveData<AuthenticationStatus>, email: String, password: String, newAccount: Boolean) {
        if (newAccount) {
            authenticationBaseFunction(authState, APP_AUTH_FUNC_REGISTER, email = email, password = password)
        } else {
            authenticationBaseFunction(authState, APP_AUTH_FUNC_LOGIN, email = email, password = password, successCallback = {
                setUserData(email = it.stringResponse[0]!!, token = it.stringResponse[1]!!)
            })
        }
    }

    fun signOut() {
        if (userSignedIn) {
            /*
            val token = getAuthToken()
            authenticationBaseFunction(APP_AUTH_FUNC_LOGOUT, key = getTokenString(token))
            */
            setUserData(null, null)
            editPreferences(APP_PREFERENCES_EMAIL_LAST, "")
        }
    }

    fun sendResetMessage(authState: MutableLiveData<AuthenticationStatus>, email: String, password: String) {
        authenticationBaseFunction(authState, APP_AUTH_FUNC_REQUEST_RESET, email = email, password = password)
    }

    fun confirmPasswordReset(authState: MutableLiveData<AuthenticationStatus>, key: String) {
        authenticationBaseFunction(authState, APP_AUTH_FUNC_CONFIRM_RESET, key = key, successCallback = {
            setUserData(email = it.stringResponse[0]!!)
        })
    }

    // ====================================
    // Main logic
    // ====================================

    fun isUserSingedIn(): Boolean {
        return userSignedIn
    }

    fun getUserEmail(ignoreAuth: Boolean = false): String? {
        if (!ignoreAuth) {
            if (!isUserSingedIn()) {
                return null
            } else if (currentUserEmail.isNullOrBlank()) {
                throw(IllegalStateException("Something went wrong with user authentication: unknown email."))
            }
        }
        return currentUserEmail
    }

    private fun getLastUserEmail(): String? {
        val email = getPreference(APP_PREFERENCES_EMAIL_LAST, "")
        if (email.isBlank()) {
            return null
        } else {
            return email
        }
    }

    private fun getAuthToken(ignoreAuth: Boolean = false): String? {
        if (!ignoreAuth) {
            if (!isUserSingedIn()) {
                return null
            } else if (currentAuthToken.isNullOrBlank()) {
                throw(IllegalStateException("Something went wrong with user authentication: unknown token."))
            }
        }
        return currentAuthToken
    }

    fun getKnownUserEmails(): ArrayList<String> {
        val email_string = getPreference(APP_PREFERENCES_EMAILS_KNOWN, "")
        val emails = email_string.split(System.lineSeparator())

        val email_list = arrayListOf<String>()
        emails.forEach {
            if (it.isNotBlank() && !email_list.contains(it)) {
                email_list.add(it)
            }
        }
        val last_email = getLastUserEmail()
        if (last_email != null && !email_list.contains(last_email)) {
            Log.d("APP_DEBUGGER", "Something's weird with saved emails: last email not present.")
            email_list.add(last_email)
        }
        return email_list
    }

    fun getTokenString(token: String? = getAuthToken()): String {
        return "Token ${token.toString()}"
    }

    private fun getLastAuthToken(last_email: String? = getLastUserEmail()): String? {
        val token = getPreference("${APP_PREFERENCES_TOKEN_LAST}_${last_email}", "")
        if (token.isBlank()) {
            return null
        } else if (last_email == null) {
            Log.d("APP_DEBUGGER", "Weird state: token is saved, but not the email. Refusing to return token.")
            editPreferences("${APP_PREFERENCES_TOKEN_LAST}_${last_email}", "")
            return null
        }
        return token
    }

    private fun setUserData(email: String? = currentUserEmail, token: String? = null, signedInCtrl: Boolean = true) {
        currentUserEmail = email
        currentAuthToken = token
        if (currentUserEmail != null) {
            editPreferences(APP_PREFERENCES_EMAIL_LAST, currentUserEmail)
            if (!getKnownUserEmails().contains(currentUserEmail)) {
                editPreferences(APP_PREFERENCES_EMAILS_KNOWN, "${getPreference(APP_PREFERENCES_EMAILS_KNOWN, "")}${System.lineSeparator()}$currentUserEmail")
            }
            if (currentAuthToken != null) {
                editPreferences("${APP_PREFERENCES_TOKEN_LAST}_${currentUserEmail}", currentAuthToken)
            }
        }

        if (signedInCtrl) {
            userSignedIn = (currentUserEmail != null) && (currentAuthToken != null) // should only set true in case token was checked by sService, which is why default value for token is null
        }
    }

    fun switchAccount(email: String? = null) {
        setUserData(email)
        authCheckRequired = (email != null)
    }

    // ====================================
    // sPreferences usage
    // ====================================

    fun <T> editPreferences(preference: String, value: T) {
        val sEdit: SharedPreferences.Editor
        if (preference.contains("_LONG")) {
            sEdit = sPreferences.edit().putLong(preference, (value as Long))
        } else if (preference.contains("_BOOL")) {
            sEdit = sPreferences.edit().putBoolean(preference, (value as Boolean))
        } else {
            sEdit = sPreferences.edit().putString(preference, (value as String))
        }
        sEdit.apply()
    }

    fun <T> getPreference(preference: String, defValue: T): T {
        if (preference.contains("_LONG")) {
            return (sPreferences.getLong(preference, (defValue as Long)) as T)
        } else if (preference.contains("_BOOL")) {
            return (sPreferences.getBoolean(preference, (defValue as Boolean)) as T)
        } else {
            return (sPreferences.getString(preference, (defValue as String)) as T)
        }
    }

    // ====================================
    // BLE usage
    // ====================================

    fun setBluetoothAvailable(available: Boolean) {
        isBluetoothAvailable = available
    }

    fun isBluetoothAvailable(): Boolean? {
        return isBluetoothAvailable
    }

    fun updateBluetoothAdapter(context: Context) {
        val bluetoothManager: BluetoothManager? = ContextCompat.getSystemService(context, BluetoothManager::class.java)
        bluetoothAdapter = bluetoothManager?.adapter
        setBluetoothAvailable(bluetoothAdapter != null && bluetoothAdapter!!.isEnabled)
    }

    fun getBluetoothAdapter(): BluetoothAdapter? {
        return bluetoothAdapter
    }
}