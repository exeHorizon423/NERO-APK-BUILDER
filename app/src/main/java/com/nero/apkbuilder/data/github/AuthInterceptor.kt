package com.nero.apkbuilder.data.github

import com.nero.apkbuilder.data.local.TokenStore
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Attaches `Authorization: token <PAT>` ONLY when the request host is api.github.com.
 *
 * This matters for artifact downloads: GET .../actions/runs/{id}/artifacts/{id}/zip responds
 * with a 302 redirect to a short-lived Azure/AWS blob storage URL. OkHttp follows redirects
 * automatically, but if we let the Authorization header ride along to that storage host we'd
 * leak the GitHub PAT to a third-party domain (and some storage backends reject requests that
 * carry an unexpected Authorization header anyway). Gating on hostname keeps the token scoped
 * to GitHub's own API host no matter how many redirects a call goes through.
 */
class AuthInterceptor(private val tokenStore: TokenStore) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val isGitHubApiHost = original.url.host.equals("api.github.com", ignoreCase = true)

        if (!isGitHubApiHost) {
            return chain.proceed(original)
        }

        val token = tokenStore.getToken()
        val request = if (token.isNullOrBlank()) {
            original
        } else {
            original.newBuilder()
                .header("Authorization", "token $token")
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .build()
        }
        return chain.proceed(request)
    }
}
