package com.example.canMotorTracker.di

import android.content.Context
import android.content.SharedPreferences
import android.location.Geocoder
import com.example.canMotorTracker.data.Constants
import com.example.canMotorTracker.data.Constants.MQTT_CLIENT_ID
import com.example.canMotorTracker.data.Constants.MQTT_SERVER_PORT
import com.example.canMotorTracker.data.Constants.MQTT_SERVER_URI
import com.example.canMotorTracker.mqtt.MqttRepository
import com.example.canMotorTracker.retrofit.TrackerService
import com.example.canMotorTracker.retrofit.TrackerServiceInstance
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.Locale
import javax.inject.Singleton


@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun providePreferences(@ApplicationContext context: Context): SharedPreferences {
        return context.getSharedPreferences(Constants.APP_PREFERENCES, Context.MODE_PRIVATE)
    }

    @Provides
    @Singleton
    fun provideService(): TrackerService {
        return TrackerServiceInstance.createService(TrackerService::class.java)
    }

    @Provides
    @Singleton
    fun provideRepository(@ApplicationContext context: Context): MqttRepository {
        return MqttRepository(context, "$MQTT_SERVER_URI:$MQTT_SERVER_PORT", MQTT_CLIENT_ID)
    }

    @Provides
    @Singleton
    fun provideGeocoder(@ApplicationContext context: Context): Geocoder {
        return Geocoder(context, Locale.getDefault())
    }
}