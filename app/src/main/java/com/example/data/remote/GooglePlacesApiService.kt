package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GooglePlaceLocationDto(
    @Json(name = "lat") val lat: Double? = null,
    @Json(name = "lng") val lng: Double? = null
)

@JsonClass(generateAdapter = true)
data class GooglePlaceGeometryDto(
    @Json(name = "location") val location: GooglePlaceLocationDto? = null
)

@JsonClass(generateAdapter = true)
data class GooglePlacePhotoDto(
    @Json(name = "photo_reference") val photoReference: String? = null,
    @Json(name = "height") val height: Int? = null,
    @Json(name = "width") val width: Int? = null,
    @Json(name = "html_attributions") val htmlAttributions: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GooglePlaceOpeningHoursDto(
    @Json(name = "open_now") val openNow: Boolean? = null,
    @Json(name = "weekday_text") val weekdayText: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GooglePlaceEditorialSummaryDto(
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "language") val language: String? = null
)

@JsonClass(generateAdapter = true)
data class GooglePlaceResultDto(
    @Json(name = "place_id") val placeId: String? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "formatted_address") val formattedAddress: String? = null,
    @Json(name = "vicinity") val vicinity: String? = null,
    @Json(name = "rating") val rating: Double? = null,
    @Json(name = "user_ratings_total") val userRatingsTotal: Int? = null,
    @Json(name = "types") val types: List<String> = emptyList(),
    @Json(name = "geometry") val geometry: GooglePlaceGeometryDto? = null,
    @Json(name = "photos") val photos: List<GooglePlacePhotoDto> = emptyList(),
    @Json(name = "opening_hours") val openingHours: GooglePlaceOpeningHoursDto? = null,
    @Json(name = "editorial_summary") val editorialSummary: GooglePlaceEditorialSummaryDto? = null,
    @Json(name = "website") val website: String? = null
)

@JsonClass(generateAdapter = true)
data class GooglePlacesTextSearchResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "results") val results: List<GooglePlaceResultDto> = emptyList(),
    @Json(name = "error_message") val errorMessage: String? = null
)

@JsonClass(generateAdapter = true)
data class GooglePlaceDetailsResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "result") val result: GooglePlaceResultDto? = null,
    @Json(name = "error_message") val errorMessage: String? = null
)

/**
 * Retrofit client for Google Places API (Text Search, Place Details, and Place Photo URL builder)
 * scoped to Balasore, Odisha tourist attractions.
 */
interface GooglePlacesApiService {
    @GET("maps/api/place/textsearch/json")
    suspend fun searchBalasoreAttractions(
        @Query("query") query: String = "tourist attractions in Balasore Odisha",
        @Query("location") location: String = "21.4934,86.9135",
        @Query("radius") radiusMeters: Int = 50000,
        @Query("type") type: String = "tourist_attraction",
        @Query("key") apiKey: String
    ): GooglePlacesTextSearchResponse

    @GET("maps/api/place/details/json")
    suspend fun getPlaceDetails(
        @Query("place_id") placeId: String,
        @Query("fields") fields: String = "place_id,name,formatted_address,geometry,rating,user_ratings_total,photos,opening_hours,editorial_summary,types,website",
        @Query("key") apiKey: String
    ): GooglePlaceDetailsResponse

    companion object {
        private const val BASE_URL = "https://maps.googleapis.com/"

        fun buildPlacePhotoUrl(
            photoReference: String,
            apiKey: String,
            maxWidthPx: Int = 900
        ): String {
            if (photoReference.isBlank() || apiKey.isBlank()) return ""
            val encodedRef = URLEncoder.encode(photoReference, "UTF-8")
            val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
            return "${BASE_URL}maps/api/place/photo?maxwidth=${maxWidthPx.coerceIn(200, 1600)}&photo_reference=$encodedRef&key=$encodedKey"
        }

        fun create(): GooglePlacesApiService {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val req = chain.request().newBuilder()
                        .header("User-Agent", "Baleshwar360-Android/1.0 (com.niharsales.baleshwar360)")
                        .build()
                    chain.proceed(req)
                }
                .addInterceptor(logging)
                .build()

            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(GooglePlacesApiService::class.java)
        }
    }
}
