package com.iptv.app.data

import android.content.Context
import androidx.room.Room
import com.iptv.app.data.api.XtreamApi
import com.iptv.app.data.db.ALL_MIGRATIONS
import com.iptv.app.data.db.AppDatabase
import com.iptv.app.data.db.SyncTriggers
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun provideMoshi(): Moshi = Moshi.Builder()
        // LooseStringAdapter precisa vir antes do KotlinJsonAdapterFactory
        // — sem ele, qualquer field anotado com @Loose (rating, duration_secs,
        // releasedate em VodInfoDetail / EpisodeInfo) falha com
        // "No JsonAdapter for class String annotated [@Loose()]" ao desserializar
        // a resposta de get_vod_info/get_series_info via Retrofit.
        .add(com.iptv.app.data.api.LooseStringAdapter())
        .add(KotlinJsonAdapterFactory())
        .build()

    @Provides @Singleton
    fun provideOkHttp(): OkHttpClient {
        val ua = "VLC/3.0.20 LibVLC/3.0.20"
        // Log de HTTP só em debug — em release não aplica overhead de
        // serializar headers a cada request. Em TVs antigas isso somava.
        // Timeouts mais generosos: vodStreams/series podem devolver
        // catálogos enormes (50k+) que excediam 20s de read — daí o
        // "timeout" reportado em categorias gigantes (Marvel/DC).
        val builder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", ua)
                    .header("Accept", "application/json, text/plain, */*")
                    .build()
                chain.proceed(req)
            }
        if (com.iptv.app.BuildConfig.DEBUG) {
            builder.addInterceptor(
                HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
            )
        }
        return builder.build()
    }

    @Provides @Singleton
    fun provideRetrofit(client: OkHttpClient, moshi: Moshi): Retrofit = Retrofit.Builder()
        // baseUrl is required by Retrofit but we override with @Url on every call
        .baseUrl("http://localhost/")
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    @Provides @Singleton
    fun provideXtreamApi(retrofit: Retrofit): XtreamApi = retrofit.create(XtreamApi::class.java)

    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "iptv.db")
            .addMigrations(*ALL_MIGRATIONS)
            .addCallback(SyncTriggers.callback)
            // Cache-only fallback: if a migration is missing for a future version
            // we keep favorites/progress and just rebuild the catalog from the API.
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()

    @Provides fun provideFavoriteDao(db: AppDatabase) = db.favoriteDao()
    @Provides fun provideWatchlistDao(db: AppDatabase) = db.watchlistDao()
    @Provides fun provideEpisodeProgressDao(db: AppDatabase) = db.episodeProgressDao()
    @Provides fun provideMovieProgressDao(db: AppDatabase) = db.movieProgressDao()
    @Provides fun provideSeriesProgressDao(db: AppDatabase) = db.seriesProgressDao()
    @Provides fun provideLiveHistoryDao(db: AppDatabase) = db.liveHistoryDao()
    @Provides fun provideCacheMetaDao(db: AppDatabase) = db.cacheMetaDao()
    @Provides fun provideCategoryCacheDao(db: AppDatabase) = db.categoryCacheDao()
    @Provides fun provideLiveCacheDao(db: AppDatabase) = db.liveCacheDao()
    @Provides fun provideMovieCacheDao(db: AppDatabase) = db.movieCacheDao()
    @Provides fun provideSeriesCacheDao(db: AppDatabase) = db.seriesCacheDao()
    @Provides fun provideEpgDao(db: AppDatabase) = db.epgDao()
    @Provides fun provideDetailCacheDao(db: AppDatabase) = db.detailCacheDao()
    @Provides fun provideSyncDao(db: AppDatabase) = db.syncDao()
}
