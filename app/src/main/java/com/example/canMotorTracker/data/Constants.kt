package com.example.canMotorTracker.data

import android.Manifest
import android.os.Build
import com.example.canMotorTracker.BuildConfig
import java.util.UUID

object Constants {
    const val APP_MIN_PASSWORD_LENGTH = 8

    const val APP_PREFERENCES = "APP_PREFERENCES_CAN_MOTOR_TRACKER"
    const val APP_PREFERENCES_STAY = "APP_PREFERENCES_STAY_BOOL"
    const val APP_PREFERENCES_AUTOUPDATE = "APP_PREFERENCES_AUTOUPDATE_BOOL"
    const val APP_PREFERENCES_EMAIL_LAST = "APP_PREFERENCES_EMAIL_LAST"
    const val APP_PREFERENCES_EMAILS_KNOWN = "APP_PREFERENCES_EMAILS_KNOWN"
    const val APP_PREFERENCES_TOKEN_LAST = "APP_PREFERENCES_TOKEN_LAST"

    const val APP_PREFERENCES_DEFAULT_AUTOUPDATE = true
    const val APP_PREFERENCES_DEFAULT_STAY = true

    const val APP_TOAST_WEAK_CONNECTION = "Looks like there are some problems with connection..."
    const val APP_TOAST_NOT_SIGNED_IN = "You aren't signed in yet."
    const val APP_TOAST_LOGIN_FAILED = "Authentication error"
    const val APP_TOAST_LOGIN_SUCCESS = "Logged in successfully"
    const val APP_TOAST_SIGNUP_FAILED = "Failed to sign up"
    const val APP_TOAST_SIGNUP_SUCCESS = "Registered successfully. Please, confirm your email"
    const val APP_TOAST_SUBSCRIPTION_FAILED = "Failed to perform tracker action"
    const val APP_TOAST_SUBSCRIPTION_SUCCESS = "Performed tracker action successfully"
    const val APP_TOAST_RESET_SEND_FAILED = "Failed to send the reset message"
    const val APP_TOAST_RESET_SEND_SUCCESS = "Reset message sent successfully"
    const val APP_TOAST_PASSWORD_TOO_SHORT = "Your password should be at least $APP_MIN_PASSWORD_LENGTH characters long."
    const val APP_TOAST_PASSWORDS_DONT_MATCH = "Your passwords don't match. Please confirm your password."
    const val APP_TOAST_TRACKERS_DOWNLOAD_FAILED = "Failed to download tracker data"
    const val APP_TOAST_TRACKER_ALREADY_SUBSCRIBED = "You're already subscribed to that tracker."
    const val APP_TOAST_TRACKER_ALREADY_UNSUBSCRIBED = "You're already not subscribed to that tracker."
    const val APP_TOAST_BLUETOOTH_NOT_AVAILABLE = "Bluetooth isn't available."
    const val APP_TOAST_BLUETOOTH_DATA_SENDING_NOT_AVAILABLE = "No data can be sent to physical device."
    const val APP_TOAST_BLUETOOTH_DEVICE_CONNECTION_SUCCESSFUL = "Successful connection."
    const val APP_TOAST_BLUETOOTH_DEVICE_CONNECTION_FAILED = "No connection to the device."

    const val APP_MESSAGE_SUBSCRIBE_TO_TRACKER = "You need device's password to subscribe to it."
    const val APP_MESSAGE_UNSUBSCRIBE_FROM_TRACKER = "You're about to unsubscribe from tracker."

    const val APP_MESSAGE_TRACKER_RECEIVING_INFO = "Receiving data..."
    const val APP_MESSAGE_TRACKER_INFO_JUST_RECEIVED = "Data received!"
    const val APP_MESSAGE_TRACKER_TOPIC_PROBLEM = "MQTT topic problem."

    const val APP_TRACKER_INFO_REFRESH_PERIOD = 20000L
    const val APP_TRACKER_BLE_SCAN_PERIOD = 10000L
    const val APP_TRACKER_BLE_CONN_MAX_PERIOD = 10000L
    const val APP_TRACKER_BLE_AUTH_MAX_PERIOD = 5000L
    const val APP_TRACKER_BLE_INFO_MAX_PERIOD = 20000L

    const val APP_TRACKER_ITEM_OPTIONS_OPEN = "Open"
    const val APP_TRACKER_ITEM_OPTIONS_SUBSCRIBE = "Subscribe"
    const val APP_TRACKER_ITEM_OPTIONS_UNSUBSCRIBE = "Unsub"
    const val APP_TRACKER_ITEM_OPTIONS_CANCEL = "Cancel"

    const val APP_EMAIL_SELECTOR_OPTIONS_NEW_ACCOUNT = "Switch to a different account"


    const val API_SERVER_LINK = "https://${BuildConfig.API_LINK}"
    const val API_SERVER_SALT = BuildConfig.API_GLOBAL_SALT

    const val APP_LINK_CONFIRM_EMAIL = "app-confirm-email"
    const val APP_LINK_CONFIRM_RESET = "app-confirm-reset"

    val APP_CALENDER_DAY_OF_WEEK = listOf("вс", "пн", "вт", "ср", "чт", "пт", "сб")

    // MQTT

    const val MQTT_SERVER_URI = BuildConfig.MQTT_SERVER_URI
    val MQTT_SERVER_PORT: Int = BuildConfig.MQTT_SERVER_PORT
    const val MQTT_USER_NAME = BuildConfig.MQTT_USER_NAME
    const val MQTT_USER_PASSWORD = BuildConfig.MQTT_USER_PASSWORD

    val MQTT_CLIENT_ID = "can-motor-tracker-app-${UUID.randomUUID()}"
    const val MQTT_TOPIC_MAIN = "/can_projects/can_motor_tracker"

    const val MQTT_TOPIC_STATE_DATA_UPDATE = "Data update"
    const val MQTT_TOPIC_STATE_SERVICE_SUSPENDED = "Service suspended"

    // BLE

    const val APP_BLE_STATUS_CONNECTING = "Connecting..."
    const val APP_BLE_STATUS_DISCOVERING = "Discovering services..."
    const val APP_BLE_STATUS_PREPARING = "Preparing connection..."
    const val APP_BLE_STATUS_AUTHENTICATING = "Authenticating..."
    const val APP_BLE_STATUS_CONNECTED = "Connected"
    const val APP_BLE_STATUS_DISCONNECTED = "Disconnected"
    const val APP_BLE_STATUS_FAILED = "Connection failed"

    val APP_BLUETOOTH_PERMISSIONS_LIST: List<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION)
    } else {
        listOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    const val APP_DEVICE_BLUETOOTH_UUID_MAIN_SERVICE = "0000FFE0-0000-1000-8000-00805F9B34FB"
    const val APP_DEVICE_BLUETOOTH_UUID_UART_CHARACTERISTIC = "0000FFE1-0000-1000-8000-00805F9B34FB"

    val APP_BLE_AUTH_RESPONSE_POSITIVE = byteArrayOf(0x06)
    val APP_BLE_AUTH_RESPONSE_NEGATIVE = byteArrayOf(0x15)
}
