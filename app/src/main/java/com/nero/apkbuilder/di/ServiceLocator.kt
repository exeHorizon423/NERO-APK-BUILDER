package com.nero.apkbuilder.di

import android.content.Context
import com.nero.apkbuilder.data.files.FileManagerRepository
import com.nero.apkbuilder.data.github.AuthInterceptor
import com.nero.apkbuilder.data.github.GitHubApi
import com.nero.apkbuilder.data.github.GitHubRepository
import com.nero.apkbuilder.data.github.RedactingLoggingInterceptor
import com.nero.apkbuilder.data.local.AppDatabase
import com.nero.apkbuilder.data.local.SettingsDataStore
import com.nero.apkbuilder.data.local.TokenStore
import com.nero.apkbuilder.domain.DownloadArtifactUseCase
import com.nero.apkbuilder.domain.PollBuildUseCase
import com.nero.apkbuilder.domain.PushProjectUseCase
import com.nero.apkbuilder.domain.RunAllUseCase
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Simple manual dependency container (ServiceLocator pattern) instead of Hilt, to keep the
 * build graph dependency-light while remaining a single consistent DI approach throughout
 * the app. Initialized once from NeroApplication.onCreate().
 */
object ServiceLocator {

    private lateinit var appContext: Context

    lateinit var tokenStore: TokenStore
        private set
    lateinit var settingsDataStore: SettingsDataStore
        private set
    lateinit var fileManagerRepository: FileManagerRepository
        private set
    lateinit var gitHubRepository: GitHubRepository
        private set
    lateinit var database: AppDatabase
        private set

    lateinit var pushProjectUseCase: PushProjectUseCase
        private set
    lateinit var pollBuildUseCase: PollBuildUseCase
        private set
    lateinit var downloadArtifactUseCase: DownloadArtifactUseCase
        private set
    lateinit var runAllUseCase: RunAllUseCase
        private set

    fun init(context: Context) {
        appContext = context.applicationContext

        tokenStore = TokenStore(appContext)
        settingsDataStore = SettingsDataStore(appContext)
        fileManagerRepository = FileManagerRepository(appContext)
        database = AppDatabase.getInstance(appContext)

        val authInterceptor = AuthInterceptor(tokenStore)
        val loggingInterceptor = RedactingLoggingInterceptor.create(enabled = isDebugBuild())

        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl("https://api.github.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

        val api = retrofit.create(GitHubApi::class.java)
        gitHubRepository = GitHubRepository(api)

        pushProjectUseCase = PushProjectUseCase(gitHubRepository, fileManagerRepository)
        pollBuildUseCase = PollBuildUseCase(gitHubRepository)

        val outputDir = File(appContext.getExternalFilesDir(null), "builds")
        downloadArtifactUseCase = DownloadArtifactUseCase(gitHubRepository, outputDir)

        val defaultWorkflowYaml = appContext.resources.openRawResource(
            appContext.resources.getIdentifier("android_build_workflow", "raw", appContext.packageName)
        ).bufferedReader().use { it.readText() }

        runAllUseCase = RunAllUseCase(
            gitHubRepository, pushProjectUseCase, pollBuildUseCase, downloadArtifactUseCase, defaultWorkflowYaml
        )
    }

    private fun isDebugBuild(): Boolean {
        return try {
            val flag = appContext.applicationInfo.flags
            (flag and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        } catch (e: Exception) {
            false
        }
    }
}
