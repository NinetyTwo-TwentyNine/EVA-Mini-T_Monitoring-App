package com.example.canMotorTracker.retrofit

import com.example.canMotorTracker.data.Data_BaseResponse
import com.example.canMotorTracker.data.Data_TrackerResponse
import retrofit2.Response
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

const val APP_AUTH_FUNC_CHECK = 0
const val APP_AUTH_FUNC_REGISTER = 1
const val APP_AUTH_FUNC_LOGIN = 2
const val APP_AUTH_FUNC_LOGOUT = 3
const val APP_AUTH_FUNC_CONFIRM_EMAIL = 4
const val APP_AUTH_FUNC_REQUEST_RESET = 5
const val APP_AUTH_FUNC_CONFIRM_RESET = 6
val APP_AUTH_FUNC_TABLE = listOf(APP_AUTH_FUNC_CHECK, APP_AUTH_FUNC_REGISTER, APP_AUTH_FUNC_LOGIN, APP_AUTH_FUNC_LOGOUT, APP_AUTH_FUNC_CONFIRM_EMAIL, APP_AUTH_FUNC_REQUEST_RESET, APP_AUTH_FUNC_CONFIRM_RESET)

interface TrackerService {
    @GET("/is_signed_in/")
    suspend fun checkUserAuthentication(@Header("Authorization") authHeader: String): Response<Data_BaseResponse>

    @FormUrlEncoded
    @POST("/login/")
    suspend fun logIn(@Field("email") email: String, @Field("password") password: String): Response<Data_BaseResponse>

    @FormUrlEncoded
    @POST("/register/")
    suspend fun signUp(@Field("email") email: String, @Field("password") password: String): Response<Data_BaseResponse>

    @POST("/logout/")
    suspend fun signOut(@Header("Authorization") authHeader: String): Response<Data_BaseResponse>

    @POST("/confirm-email/{key}/")
    suspend fun confirmEmail(@Path("key") key: String): Response<Data_BaseResponse>

    @FormUrlEncoded
    @POST("/password-reset-request/")
    suspend fun requestPasswordReset(@Field("email") email: String, @Field("password") password: String): Response<Data_BaseResponse>

    @POST("/password-reset-confirm/{key}/")
    suspend fun confirmPasswordReset(@Path("key") key: String): Response<Data_BaseResponse>


    @GET("/trackers_for_user/")
    suspend fun getTrackerList(@Header("Authorization") authHeader: String): Response<Data_TrackerResponse>

    @FormUrlEncoded
    @PUT("/subscribe_to_tracker/{tracker_id}/")
    suspend fun trackerSubscribe(@Header("Authorization") authHeader: String, @Path("tracker_id") trackerId: String, @Field("tracker_password") password: String): Response<Data_BaseResponse>

    @PUT("/unsubscribe_from_tracker/{tracker_id}/")
    suspend fun trackerUnsubscribe(@Header("Authorization") authHeader: String, @Path("tracker_id") trackerId: String): Response<Data_BaseResponse>
}