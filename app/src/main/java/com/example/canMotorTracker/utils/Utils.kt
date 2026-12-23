package com.example.canMotorTracker.utils

import android.location.Geocoder
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.widget.EditText
import com.example.canMotorTracker.data.Constants.MQTT_TOPIC_MAIN
import com.example.canMotorTracker.data.Data_BleTrackerInfo
import com.example.canMotorTracker.data.Data_SpecificTrackerInfo
import com.example.canMotorTracker.data.Data_StringString
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.util.Base64
import java.util.Calendar
import java.util.Locale
import java.util.Timer
import java.util.TimerTask
import kotlin.math.roundToInt

object Utils {

    // ==========================
    // General utilities
    // ==========================

    fun performTimerEvent(function: ()->Unit, time: Long, timer: Timer? = null): Timer {
        var event_timer = timer
        if (event_timer == null) {
            event_timer = Timer()
        }

        val timerTask = object : TimerTask() {
            override fun run() {
                MainScope().launch {
                    function()
                }
            }
        }
        event_timer.schedule(timerTask, time)
        return event_timer
    }

    fun getBlankStringsChecker(textInput: EditText, setButtonVisibility: ()->Unit): TextWatcher {
        return object: TextWatcher {
            override fun afterTextChanged(s: Editable) {
                if (textInput.text.toString().replace(" ", "") == textInput.text.toString()) {
                    setButtonVisibility()
                } else {
                    textInput.setText(textInput.text.toString().replace(" ", ""))
                }
            }
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}
        }
    }

    fun <T> getArrayListDeepCopy(origItem: ArrayList<T>): ArrayList<T> {
        return (origItem.clone() as ArrayList<T>)
    }

    fun hash(msg: String): String {
        Log.d("APP_DEBUGGER_HASH", msg)
        val digest = MessageDigest.getInstance("SHA-512").digest(msg.toByteArray(Charsets.UTF_8))

        return Base64.getUrlEncoder().encodeToString(digest)
    }

    // ==========================
    // Conversions
    // ==========================

    fun formMqttTopicFromTrackerId(tokenString: String, trackerId: String): String {
        val hashedToken = hash(tokenString.replace("Token ", ""))
        return "$MQTT_TOPIC_MAIN/$hashedToken/$trackerId"
    }

    fun formSpeedDirectionString(speedKmh: Float, directionDegrees: Float): String {
        val normalized = ((directionDegrees % 360f) + 360f) % 360f

        val directions = arrayOf(
            "North",
            "Northeast",
            "East",
            "Southeast",
            "South",
            "Southwest",
            "West",
            "Northwest"
        )

        val index = ((normalized + 22.5f) / 45f).toInt() % 8
        val direction = directions[index]

        return String.format(Locale.getDefault(), "%.1f km/h %s (%d°)", speedKmh, direction, normalized.roundToInt())
    }

    // Ideally this function should be called from a background thread/coroutine.
    @Suppress("DEPRECATION")
    fun formReadablePositionString(geocoder: Geocoder, longitude: Float, latitude: Float): String {
        val fallback = String.format(Locale.getDefault(), "%.5f°, %.5f°", latitude, longitude)

        if (!Geocoder.isPresent()) {
            return fallback
        }

        return try {
            val addresses = geocoder.getFromLocation(latitude.toDouble(), longitude.toDouble(), 1)
            val address = addresses?.firstOrNull() ?: return fallback

            val parts = listOf(address.locality, address.adminArea, address.countryName).filter { !it.isNullOrBlank() }
            if (parts.isEmpty()) {
                fallback
            } else {
                parts.joinToString(", ") + " (${String.format(Locale.getDefault(), "%.5f°, %.5f°", latitude, longitude)})"
            }
        } catch (e: Exception) {
            fallback
        }
    }
    
    fun convertTrackerJson(destinationList: ArrayList<Data_StringString>, trackerInfo: Data_SpecificTrackerInfo, useGeocoder: Boolean = false, geocoder: Geocoder? = null) {
        if (useGeocoder && geocoder == null) {
            throw(IllegalArgumentException("Can't use geo-coordination when no Geocoder was supplied."))
        }

        val c = Calendar.getInstance()
        destinationList.add(Data_StringString("Authentication", trackerInfo.is_authenticated!!.toString()))

        c.timeInMillis = trackerInfo.last_time_active!!
        destinationList.add(Data_StringString("Last update time", c.time.toString()))

        var speed_direction_string = "-"
        if (trackerInfo.is_moving == true && trackerInfo.course != null && trackerInfo.speed != null) {
            speed_direction_string = formSpeedDirectionString(trackerInfo.speed!!, trackerInfo.course!!)
        }
        destinationList.add(Data_StringString("Speed/Direction", speed_direction_string))
        var position_string = "-"
        if (trackerInfo.has_fix == true && trackerInfo.latitude != null && trackerInfo.longitude != null) {
            position_string = if (useGeocoder) {
                formReadablePositionString(geocoder!!, trackerInfo.longitude!!, trackerInfo.latitude!!)
            } else {
                String.format(Locale.getDefault(), "%.5f°, %.5f°", trackerInfo.latitude!!, trackerInfo.longitude!!)
            }
        }
        destinationList.add(Data_StringString("Position", position_string))

        c.timeInMillis = trackerInfo.last_time_pos_info_sent!!
        destinationList.add(Data_StringString("Last positional update", c.time.toString()))

        var additional_data_string = "-"
        if (trackerInfo.additional_info != null && trackerInfo.additional_info!!.isNotBlank()) {
            additional_data_string = trackerInfo.additional_info!!
        }
        destinationList.add(Data_StringString("Additional info", additional_data_string))

        c.timeInMillis = trackerInfo.last_time_add_info_sent!!
        destinationList.add(Data_StringString("Last additional update", c.time.toString()))
    }

    fun convertTrackerJson(destinationList: ArrayList<Data_StringString>, trackerInfo: Data_BleTrackerInfo, useGeocoder: Boolean = false, geocoder: Geocoder? = null) {
        if (useGeocoder && geocoder == null) {
            throw(IllegalArgumentException("Can't use geo-coordination when no Geocoder was supplied."))
        }

        destinationList.add(Data_StringString("Tracker ID", trackerInfo.id!!))
        destinationList.add(Data_StringString("Authentication", trackerInfo.is_authenticated!!.toString()))

        var speed_direction_string = "-"
        if (trackerInfo.is_moving == true && trackerInfo.course != null && trackerInfo.speed != null) {
            speed_direction_string = formSpeedDirectionString(trackerInfo.speed!!, trackerInfo.course!!)
        }
        destinationList.add(Data_StringString("Speed/Direction", speed_direction_string))
        var position_string = "-"
        if (trackerInfo.has_fix == true && trackerInfo.latitude != null && trackerInfo.longitude != null) {
            position_string = if (useGeocoder) {
                formReadablePositionString(geocoder!!, trackerInfo.longitude!!, trackerInfo.latitude!!)
            } else {
                String.format(Locale.getDefault(), "%.5f°, %.5f°", trackerInfo.latitude!!, trackerInfo.longitude!!)
            }
        }
        destinationList.add(Data_StringString("Position", position_string))

        var additional_data_string = "-"
        if (trackerInfo.additional_info != null && trackerInfo.additional_info!!.isNotBlank()) {
            additional_data_string = trackerInfo.additional_info!!
        }
        destinationList.add(Data_StringString("Additional info", additional_data_string))
    }
}