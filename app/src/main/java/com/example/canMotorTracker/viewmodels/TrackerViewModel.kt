package com.example.canMotorTracker.viewmodels

import android.location.Geocoder
import android.util.Log
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.canMotorTracker.data.AuthenticationStatus
import com.example.canMotorTracker.data.Constants.APP_TOAST_WEAK_CONNECTION
import com.example.canMotorTracker.data.Constants.MQTT_TOPIC_STATE_DATA_UPDATE
import com.example.canMotorTracker.data.Constants.MQTT_TOPIC_STATE_SERVICE_SUSPENDED
import com.example.canMotorTracker.data.Constants.MQTT_USER_NAME
import com.example.canMotorTracker.data.Constants.MQTT_USER_PASSWORD
import com.example.canMotorTracker.data.Data_BaseResponse
import com.example.canMotorTracker.data.Data_MqttResponse
import com.example.canMotorTracker.data.Data_StringString
import com.example.canMotorTracker.data.Data_TrackerInfo
import com.example.canMotorTracker.data.DownloadStatus
import com.example.canMotorTracker.mqtt.MqttRepository
import com.example.canMotorTracker.retrofit.TrackerService
import com.example.canMotorTracker.utils.Utils.convertTrackerJson
import com.example.canMotorTracker.utils.Utils.formMqttTopicFromTrackerId
import com.example.canMotorTracker.utils.Utils.getArrayListDeepCopy
import com.example.canMotorTracker.utils.Utils.performTimerEvent
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttMessage
import retrofit2.Response
import java.util.Timer
import javax.inject.Inject

@HiltViewModel
class TrackerViewModel @Inject constructor(
    private val sService: TrackerService,
    private val sRepository: MqttRepository,
    private val sGeocoder: Geocoder
): ViewModel() {
    val connectionOn: MutableLiveData<Boolean> = MutableLiveData(false)
    private var authValid: Boolean = true
    private var mqttValid: Boolean = true

    private var trackerList = arrayListOf<Data_TrackerInfo>()
    private var selectedTracker: Data_TrackerInfo? = null
    private var trackerMqttTopic: String? = null

    val selectedTrackerDataList: MutableLiveData<ArrayList<Data_StringString>> = MutableLiveData(arrayListOf())


    init {
        Log.d("APP_DEBUGGER", "Created a view model for the tracker app segment successfully.")
        mqttConnect()
    }

    private fun mqttConnect() {
        this.sRepository.connect(MQTT_USER_NAME, MQTT_USER_PASSWORD,
            object : IMqttActionListener {
                override fun onSuccess(asyncActionToken: IMqttToken?) {
                    /*
                    MQTT_TOPIC_LIST.forEach {
                        mqttSubscribe(it)
                    }
                    */
                }
                override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                    updateLiveData(connectionOn, false)
                    Log.d("MQTT_DEBUGGER", "MQTT connection was failed.")
                    exception?.printStackTrace()

                    try {
                        mqttConnect()
                    } catch (e: Exception) {
                        Log.d("MQTT_DEBUGGER", "MQTT connection function call failed.")
                        e.printStackTrace()
                    }
                }
            },
            object : MqttCallback {
                override fun messageArrived(topic: String?, message: MqttMessage?) {
                    mqttMessageCallback(message)
                }

                override fun connectionLost(cause: Throwable?) {
                    Log.d("MQTT_DEBUGGER", "MQTT connection was lost.")
                    cause?.printStackTrace()
                    try {
                        mqttConnect()
                    } catch (e: Exception) {
                        Log.d("MQTT_DEBUGGER", "MQTT connection function call failed.")
                        e.printStackTrace()
                    }
                }
                override fun deliveryComplete(token: IMqttDeliveryToken?) {}
            })
    }

    private fun <T> updateLiveData(liveData: MutableLiveData<T>, message: T, launchCallback: Boolean = true) {
        MainScope().launch {
            liveData.value = message
            if (launchCallback) {
                liveData.postValue(message)
            }
        }
    }


    private fun mqttSubscribe(topic: String) {
        Log.d("APP_DEBUGGER", "Subscribed to topic: $topic")
        if (this.sRepository.isConnected()) {
            this.sRepository.subscribe(topic,
                1,
                object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken?) {}
                    override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {}
                })
        }
    }

    private fun mqttPublish(topic: String, message: String) {
        if (this.sRepository.isConnected()) {
            this.sRepository.publish(topic,
                message,
                1,
                false,
                object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken?) {}
                    override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {}
                })
        }
    }

    private fun mqttUnsubscribe(topic: String) {
        if (this.sRepository.isConnected()) {
            this.sRepository.unsubscribe( topic,
                object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken?) {}
                    override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {}
                })
        }
    }

    private fun mqttDisconnect() {
        if (this.sRepository.isConnected()) {
            this.sRepository.disconnect(object : IMqttActionListener {
                override fun onSuccess(asyncActionToken: IMqttToken?) {}
                override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {}
            })
        }
    }

    // ======================================
    // Tracker lists related logic
    // ======================================

    fun resetMqttTopicValidity() {
        mqttValid = true
    }

    fun isMqttTopicValid(): Boolean {
        return mqttValid
    }

    fun mqttMessageCallback(message: MqttMessage?) {
        try {
            val mqttResponse = Gson().fromJson(message.toString(), Data_MqttResponse::class.java)
            if (mqttResponse.mqtt_topic_state == null) {
                throw(Exception("MQTT message type is null."))
            }
            when (mqttResponse.mqtt_topic_state) {
                MQTT_TOPIC_STATE_DATA_UPDATE -> {
                    if (mqttResponse.tracker_info == null) {
                        throw(Exception("MQTT message type is 'update', but no tracker info was sent."))
                    }

                    viewModelScope.launch {
                        val mqttMessageList = arrayListOf<Data_StringString>()
                        convertTrackerJson(
                            mqttMessageList,
                            mqttResponse.tracker_info!!,
                            useGeocoder = true,
                            geocoder = sGeocoder
                        )

                        mqttValid = true
                        selectedTrackerDataList.value = mqttMessageList
                        selectedTrackerDataList.postValue(selectedTrackerDataList.value!!)
                    }
                }
                MQTT_TOPIC_STATE_SERVICE_SUSPENDED -> {
                    selectedTrackerDataList.value!!.clear()
                    mqttValid = false
                    selectedTrackerDataList.postValue(selectedTrackerDataList.value!!)
                }
                else -> throw(Exception("Unknown MQTT topic state received."))
            }
        } catch (e: Exception) {
            Log.d("APP_DEBUGGER", "Couldn't parse the MQTT message: ${e.message}.")
        }
    }

    fun subscribeToTrackerMqtt(tokenString: String, trackerId: String = selectedTracker!!.trackerId!!) {
        trackerMqttTopic = formMqttTopicFromTrackerId(tokenString, trackerId)
        mqttSubscribe(formMqttTopicFromTrackerId(tokenString, trackerId))
        selectedTrackerDataList.value!!.clear()
        mqttValid = true
    }

    fun unsubscribeFromLastMqttTopic() {
        if (trackerMqttTopic != null) {
            mqttUnsubscribe(trackerMqttTopic!!)
        }
        selectedTrackerDataList.value!!.clear()
    }

    fun resetAuthValidity() {
        authValid = true
    }

    fun isAuthValid(): Boolean {
        return authValid
    }


    private fun checkErrorResponse(responseString: String, responseCode: Int) {
        if (responseString.equals("User not authenticated.") && responseCode == 403) {
            authValid = false
        }
    }

    private fun subscriptionFunction(authState: MutableLiveData<AuthenticationStatus>, subscribe: Boolean, key: String? = null, id: String? = null, password: String? = null) {
        authState.value = AuthenticationStatus.Progress
        viewModelScope.launch {
            try {
                val subscriptionResponse: Response<Data_BaseResponse> = if (subscribe) sService.trackerSubscribe(key!!, id!!, password!!) else sService.trackerUnsubscribe(key!!, id!!)

                if (subscriptionResponse.isSuccessful) {
                    authState.value = AuthenticationStatus.Success
                    authValid = true
                } else {
                    authState.value = AuthenticationStatus.Error(subscriptionResponse.message())
                    checkErrorResponse(subscriptionResponse.message(), subscriptionResponse.code())
                }
            } catch (e: Exception) {
                Log.d("APP_DEBUGGER_SCHEDULE", "Failed attempt to receive a server response (authenticationBaseFunction). Error = ${e.message}.")
                authState.value = AuthenticationStatus.Error("Error reading server response")
            }
        }
    }

    fun subscribeToTracker(authState: MutableLiveData<AuthenticationStatus>, id: String = getSelectedTracker()!!.trackerId!!, password: String, tokenString: String) {
        subscriptionFunction(authState, true, key = tokenString, id = id, password = password)
    }

    fun unsubscribeFromTracker(authState: MutableLiveData<AuthenticationStatus>, id: String = getSelectedTracker()!!.trackerId!!, tokenString: String) {
        subscriptionFunction(authState, false, key = tokenString, id = id)
    }

    fun <T> downloadTrackers(downloadState: MutableLiveData<DownloadStatus<T>>, tokenString: String) {
        downloadState.value = DownloadStatus.Progress
        val timer = setDownloadTimeout(downloadState, 8000L)

        viewModelScope.launch {
            try {
                val trackerResponse = sService.getTrackerList(tokenString)

                if (!trackerResponse.isSuccessful) {
                    Log.d("APP_DEBUGGER_TRACKER", "Download failed: $trackerResponse.")
                    downloadState.value = DownloadStatus.Error(trackerResponse.message())
                    checkErrorResponse(trackerResponse.message(), trackerResponse.code())
                } else {
                    Log.d("APP_DEBUGGER_TRACKER", "Download successful: $trackerResponse.")
                    val newTrackerList = trackerResponse.body()!!
                    trackerList = getArrayListDeepCopy(newTrackerList.trackerList)
                    downloadState.value = DownloadStatus.Success(getArrayListDeepCopy(trackerList) as T)
                    authValid = true

                    if (selectedTracker != null && getTrackerById(selectedTracker!!.trackerId!!) == null) {
                        val oldTrackerId = selectedTracker!!.trackerId!!
                        selectedTracker = null
                        for (tracker in trackerList) {
                            if (tracker.oldIds.contains(oldTrackerId)) {
                                selectedTracker = tracker
                                break
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.d("APP_DEBUGGER_TRACKER", "Failed attempt to download and convert tracker data. Error = ${e.message}.")
                downloadState.value = DownloadStatus.Error(e.message ?: "")
            } finally {
                timer.cancel()
                Log.d("APP_DEBUGGER_TRACKER", "End of an attempt to download tracker data.")
            }
        }
    }

    private fun <T> setDownloadTimeout(downloadStatus: MutableLiveData<DownloadStatus<T>>, time: Long): Timer {
        return performTimerEvent(
            { downloadStatus.value = DownloadStatus.WeakProgress(APP_TOAST_WEAK_CONNECTION) }, time)
    }

    fun getTrackerList(): ArrayList<Data_TrackerInfo> {
        return getArrayListDeepCopy(trackerList)
    }

    fun selectTracker(id: String) {
        if (selectedTracker != null) {
            if (selectedTracker!!.trackerId == id) {
                return
            } else {
                unsubscribeFromLastMqttTopic()
            }
        }

        selectedTracker = getTrackerById(id)
    }

    fun getSelectedTracker(): Data_TrackerInfo? {
        return selectedTracker
    }

    private fun getTrackerById(id: String, array: ArrayList<Data_TrackerInfo> = trackerList): Data_TrackerInfo? {
        for (item in array) {
            if (item.trackerId.equals(id)) {
                return item
            }
        }
        return null
    }

}