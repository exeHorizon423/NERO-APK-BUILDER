package com.nero.apkbuilder.nav

object Routes {
    const val INTRO = "intro"
    const val STORAGE_SETUP = "storage_setup"
    const val GITHUB_AUTH = "github_auth"
    const val HOME = "home"
    const val REPO_WORKSPACE = "repo_workspace/{owner}/{repo}/{defaultBranch}"
    const val CODE_EDITOR = "code_editor/{owner}/{repo}/{branch}/{projectPath}"
    /** Consolidated Console + Build Log + Output screen (3 tabs in one destination). */
    const val RUN = "run/{owner}/{repo}/{branch}/{projectPath}?runId={runId}"
    const val SETTINGS = "settings"

    fun repoWorkspace(owner: String, repo: String, defaultBranch: String) =
        "repo_workspace/$owner/$repo/$defaultBranch"

    fun codeEditor(owner: String, repo: String, branch: String, encodedProjectPath: String) =
        "code_editor/$owner/$repo/$branch/$encodedProjectPath"

    fun run(owner: String, repo: String, branch: String, encodedProjectPath: String, runId: Long? = null) =
        "run/$owner/$repo/$branch/$encodedProjectPath?runId=${runId ?: -1L}"
}
