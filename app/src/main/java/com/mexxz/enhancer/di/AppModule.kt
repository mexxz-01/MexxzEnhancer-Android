package com.mexxz.enhancer.di

import android.content.Context
import androidx.room.Room
import com.mexxz.enhancer.core.data.DraftDao
import com.mexxz.enhancer.core.data.MexxzDatabase
import com.mexxz.enhancer.core.network.RemoteCatalogApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl("https://raw.githubusercontent.com/mexxz-01/MexxzEnhancer-Android/main/app/src/main/assets/")
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun provideRemoteCatalogApi(retrofit: Retrofit): RemoteCatalogApi =
        retrofit.create(RemoteCatalogApi::class.java)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MexxzDatabase =
        Room.databaseBuilder(context, MexxzDatabase::class.java, "mexxz_studio.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideDraftDao(db: MexxzDatabase): DraftDao = db.draftDao()
}
