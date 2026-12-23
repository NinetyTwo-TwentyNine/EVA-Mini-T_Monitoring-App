package com.example.canMotorTracker.data

enum class BleConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCOVERING_SERVICES,
    SERVICES_READY,
    AUTHENTICATING,
    READY,
    ERROR
}