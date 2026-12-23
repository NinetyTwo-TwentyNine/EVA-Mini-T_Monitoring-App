package com.example.canMotorTracker.data


data class Data_BaseResponse(
    var detail: String? = null,
    var stringResponse: ArrayList<String?> = arrayListOf(),
    var booleanResponse: ArrayList<Boolean?> = arrayListOf()
)

data class Data_TrackerResponse(
    var detail: String? = null,
    var trackerList: ArrayList<Data_TrackerInfo> = arrayListOf()
)

data class Data_TrackerInfo(
    var trackerId     : String?           = null,
    var isAuthenticated: Boolean?           = null,
    var lastTimeActive     : Long?           = null,
    var oldIds: ArrayList<String?> = arrayListOf(),
    var isSubscribed: Boolean?           = null
)

data class Data_SpecificTrackerInfo(
    var is_authenticated: Boolean?           = null,
    var last_time_active: Long?           = null,
    var latitude: Float?            = null,
    var longitude: Float?            = null,
    var speed: Float?            = null,
    var course: Float?            = null,
    var is_moving: Boolean?           = null,
    var has_fix: Boolean?           = null,
    var last_time_pos_info_sent: Long?           = null,
    var additional_info: String?            = null,
    var last_time_add_info_sent: Long?           = null,
)

data class Data_MqttResponse(
    var mqtt_topic_state: String?  = null,
    var tracker_info: Data_SpecificTrackerInfo? = null
)

data class Data_BleTrackerInfo(
    var id: String?           = null,
    var is_authenticated: Boolean? = null,
    var latitude: Float?            = null,
    var longitude: Float?            = null,
    var speed: Float?            = null,
    var course: Float?            = null,
    var is_moving: Boolean?           = null,
    var has_fix: Boolean?           = null,
    var additional_info: String?            = null,
)