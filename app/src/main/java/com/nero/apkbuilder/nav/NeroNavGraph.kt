package com.nero.apkbuilder.nav

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nero.apkbuilder.di.ServiceLocator
import com.nero.apkbuilder.ui.screens.auth.GitHubAuthScreen
import com.nero.apkbuilder.ui.screens.console.ConsoleScreen
import com.nero.apkbuilder.ui.screens.editor.CodeEditorScreen
import com.nero.apkbuilder.ui.screens.home.HomeScreen
import com.nero.apkbuilder.ui.screens.intro.IntroScreen
import com.nero.apkbuilder.ui.screens.output.OutputScreen
import com.nero.apkbuilder.ui.screens.settings.SettingsScreen
import com.nero.apkbuilder.ui.screens.storage.StorageSetupScreen
import com.nero.apkbuilder.ui.screens.workspace.RepoWorkspaceScreen
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** URL-encodes an absolute file path so it can be carried safely inside a nav route segment. */
fun encodePath(path: String): String =
    URLEncoder.encode(path, StandardCharsets.UTF_8.toString())

private fun decodePath(encoded: String): String =
    URLDecoder.decode(encoded, StandardCharsets.UTF_8.toString())

/**
 * Root navigation graph. Wires every screen together; this is the only place that knows the
 * concrete route strings/arguments defined in [Routes].
 */
@Composable
fun NeroNavGraph(navController: NavHostController = rememberNavController()) {
    val tokenStore = ServiceLocator.tokenStore
    val startDestination = Routes.INTRO

    NavHost(navController = navController, startDestination = startDestination) {

        composable(Routes.INTRO) {
            IntroScreen(
                onFinished = {
                    val next = when {
                        !ServiceLocator.fileManagerRepository.hasStoragePermission() -> Routes.STORAGE_SETUP
                        !tokenStore.hasToken() -> Routes.GITHUB_AUTH
                        else -> Routes.HOME
                    }
                    navController.navigate(next) {
                        popUpTo(Routes.INTRO) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.STORAGE_SETUP) {
            StorageSetupScreen(
                onGranted = {
                    val next = if (tokenStore.hasToken()) Routes.HOME else Routes.GITHUB_AUTH
                    navController.navigate(next) {
                        popUpTo(Routes.STORAGE_SETUP) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.GITHUB_AUTH) {
            GitHubAuthScreen(
                onAuthenticated = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.GITHUB_AUTH) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                onOpenRepo = { repo ->
                    navController.navigate(
                        Routes.repoWorkspace(repo.owner.login, repo.name, repo.defaultBranch)
                    )
                },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(
            route = Routes.REPO_WORKSPACE,
            arguments = listOf(
                navArgument("owner") { type = NavType.StringType },
                navArgument("repo") { type = NavType.StringType },
                navArgument("defaultBranch") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val owner = backStackEntry.arguments?.getString("owner").orEmpty()
            val repo = backStackEntry.arguments?.getString("repo").orEmpty()
            val branch = backStackEntry.arguments?.getString("defaultBranch").orEmpty()
            RepoWorkspaceScreen(
                owner = owner,
                repo = repo,
                branch = branch,
                onOpenEditor = { projectDir ->
                    navController.navigate(
                        Routes.codeEditor(owner, repo, branch, encodePath(projectDir.absolutePath))
                    )
                }
            )
        }

        composable(
            route = Routes.CODE_EDITOR,
            arguments = listOf(
                navArgument("owner") { type = NavType.StringType },
                navArgument("repo") { type = NavType.StringType },
                navArgument("branch") { type = NavType.StringType },
                navArgument("projectPath") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val owner = backStackEntry.arguments?.getString("owner").orEmpty()
            val repo = backStackEntry.arguments?.getString("repo").orEmpty()
            val branch = backStackEntry.arguments?.getString("branch").orEmpty()
            val projectPath = decodePath(backStackEntry.arguments?.getString("projectPath").orEmpty())
            CodeEditorScreen(
                projectRoot = File(projectPath),
                onRunAll = {
                    navController.navigate(
                        Routes.console(owner, repo, branch, encodePath(projectPath))
                    )
                }
            )
        }

        composable(
            route = Routes.CONSOLE,
            arguments = listOf(
                navArgument("owner") { type = NavType.StringType },
                navArgument("repo") { type = NavType.StringType },
                navArgument("branch") { type = NavType.StringType },
                navArgument("projectPath") { type = NavType.StringType },
                navArgument("runId") { type = NavType.LongType; defaultValue = -1L }
            )
        ) { backStackEntry ->
            val owner = backStackEntry.arguments?.getString("owner").orEmpty()
            val repo = backStackEntry.arguments?.getString("repo").orEmpty()
            val branch = backStackEntry.arguments?.getString("branch").orEmpty()
            val projectPath = decodePath(backStackEntry.arguments?.getString("projectPath").orEmpty())
            val runId = backStackEntry.arguments?.getLong("runId") ?: -1L
            ConsoleScreen(
                owner = owner,
                repo = repo,
                branch = branch,
                projectRoot = File(projectPath),
                existingRunId = if (runId > 0) runId else null,
                onSaveAllTabs = { /* Tabs are autosaved by the editor; nothing extra needed on entry. */ },
                onViewOutput = {
                    navController.navigate(Routes.OUTPUT) {
                        popUpTo(Routes.HOME)
                    }
                }
            )
        }

        composable(Routes.OUTPUT) {
            OutputScreen(
                onViewLogs = { repoFullName, runId ->
                    val parts = repoFullName.split("/")
                    val owner = parts.getOrElse(0) { "" }
                    val repo = parts.getOrElse(1) { repoFullName }
                    navController.navigate(
                        Routes.console(
                            owner = owner,
                            repo = repo,
                            branch = "main",
                            encodedProjectPath = encodePath(
                                ServiceLocator.fileManagerRepository.rootDirectory().absolutePath
                            ),
                            runId = runId
                        )
                    )
                }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onDisconnected = {
                    navController.navigate(Routes.GITHUB_AUTH) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
