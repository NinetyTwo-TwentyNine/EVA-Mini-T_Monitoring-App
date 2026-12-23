package com.example.canMotorTracker.retrofit

import com.example.canMotorTracker.BuildConfig
import com.example.canMotorTracker.data.Constants.API_SERVER_LINK
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.converter.simplexml.SimpleXmlConverterFactory
import java.util.concurrent.TimeUnit.MILLISECONDS

@Suppress("DEPRECATION")
class TrackerServiceInstance {
    companion object {
        fun <T> createService(serviceClass: Class<T>, timeOutPeriod: Long = 16000L): T {
            val serverLink = API_SERVER_LINK

            val retrofit: Retrofit =
                Retrofit.Builder()
                    .baseUrl(serverLink)
                    .addConverterFactory(GsonConverterFactory.create())
                    .addConverterFactory(SimpleXmlConverterFactory.create())
                    .client(
                        OkHttpClient().newBuilder().addInterceptor(
                            HttpLoggingInterceptor().setLevel(
                                HttpLoggingInterceptor.Level.BASIC
                            )
                        )
                            .connectTimeout(timeOutPeriod, MILLISECONDS)
                            .readTimeout(timeOutPeriod, MILLISECONDS)
                            .writeTimeout(timeOutPeriod, MILLISECONDS).build()
                    )
                    .build()

            return retrofit.create(serviceClass)
        }
    }
}