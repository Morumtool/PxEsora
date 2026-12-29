package com.example.data.network

import retrofit2.Response
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url

interface PixivApiService {

    @GET("v1/illust/recommended")
    suspend fun getRecommended(
        @Header("Authorization") authHeader: String,
        @Query("include_ranking_label") includeRankingLabel: Boolean = true,
        @Query("offset") offset: Int? = null,
        @Query("filter") filter: String = "for_android"
    ): Response<PixivIllustResponse>

    @GET("v2/illust/follow")
    suspend fun getFollowIllusts(
        @Header("Authorization") authHeader: String,
        @Query("restrict") restrict: String = "all", // "public", "private", "all"
        @Query("offset") offset: Int? = null
    ): Response<PixivIllustResponse>

    @GET("v1/illust/ranking")
    suspend fun getRanking(
        @Header("Authorization") authHeader: String,
        @Query("mode") mode: String,
        @Query("date") date: String? = null,
        @Query("offset") offset: Int? = null,
        @Query("filter") filter: String = "for_android"
    ): Response<PixivIllustResponse>

    @GET("v1/search/illust")
    suspend fun searchIllust(
        @Header("Authorization") authHeader: String,
        @Query("word") word: String,
        @Query("search_target") searchTarget: String = "partial_match_for_tags",
        @Query("sort") sort: String = "date_desc",
        @Query("offset") offset: Int? = null,
        @Query("filter") filter: String = "for_android"
    ): Response<PixivIllustResponse>

    @GET("v2/illust/related")
    suspend fun getRelatedIllusts(
        @Header("Authorization") authHeader: String,
        @Query("illust_id") illustId: Long,
        @Query("filter") filter: String = "for_android"
    ): Response<PixivIllustResponse>

    @GET("v1/user/illusts")
    suspend fun getUserIllusts(
        @Header("Authorization") authHeader: String,
        @Query("user_id") userId: Long,
        @Query("type") type: String = "illust",
        @Query("offset") offset: Int? = null,
        @Query("filter") filter: String = "for_android"
    ): Response<PixivIllustResponse>

    @GET("v1/user/bookmarks/illust")
    suspend fun getUserBookmarks(
        @Header("Authorization") authHeader: String,
        @Query("user_id") userId: Long,
        @Query("restrict") restrict: String = "public",
        @Query("tag") tag: String? = null,
        @Query("offset") offset: Int? = null,
        @Query("filter") filter: String = "for_android"
    ): Response<PixivIllustResponse>

    @GET("v1/user/bookmark-tags/illust")
    suspend fun getUserBookmarkTags(
        @Header("Authorization") authHeader: String,
        @Query("user_id") userId: Long,
        @Query("restrict") restrict: String = "public"
    ): Response<PixivBookmarkTagsResponse>

    @GET("v1/user/browsing-history/illusts")
    suspend fun getBrowsingHistory(
        @Header("Authorization") authHeader: String,
        @Query("offset") offset: Int? = null
    ): Response<PixivIllustResponse>

    @GET("v1/user/following")
    suspend fun getUserFollowing(
        @Header("Authorization") authHeader: String,
        @Query("user_id") userId: Long,
        @Query("restrict") restrict: String = "public",
        @Query("offset") offset: Int? = null
    ): Response<PixivUserSearchResponse>

    @GET("v1/mute/list")
    suspend fun getMuteList(
        @Header("Authorization") authHeader: String
    ): Response<PixivMuteListResponse>

    @GET("v1/manga/recommended")
    suspend fun getMangaRecommended(
        @Header("Authorization") authHeader: String,
        @Query("include_ranking_label") includeRankingLabel: Boolean = true,
        @Query("offset") offset: Int? = null,
        @Query("filter") filter: String = "for_android"
    ): Response<PixivIllustResponse>

    @GET("v1/illust/detail")
    suspend fun getIllustDetail(
        @Header("Authorization") authHeader: String,
        @Query("illust_id") illustId: Long
    ): Response<PixivIllustDetailResponse>

    @GET("v3/illust/comments")
    suspend fun getIllustComments(
        @Header("Authorization") authHeader: String,
        @Query("illust_id") illustId: Long
    ): Response<PixivCommentsResponse>

    @GET
    suspend fun getNextCommentsPage(
        @Header("Authorization") authHeader: String,
        @Url nextUrl: String
    ): Response<PixivCommentsResponse>

    @GET("v1/ugoira/metadata")
    suspend fun getUgoiraMetadata(
        @Header("Authorization") authHeader: String,
        @Query("illust_id") illustId: Long
    ): Response<PixivUgoiraMetadataResponse>

    @GET("v1/trending-tags/illust")
    suspend fun getTrendingTags(
        @Header("Authorization") authHeader: String,
        @Query("filter") filter: String = "for_android"
    ): Response<PixivTrendingTagsResponse>

    @GET("v2/search/autocomplete")
    suspend fun getSearchAutocomplete(
        @Header("Authorization") authHeader: String,
        @Query("word") word: String,
        @Query("merge_plain_keyword_results") mergePlain: Boolean = true
    ): Response<PixivAutocompleteResponse>

    @GET("v1/search/user")
    suspend fun searchUsers(
        @Header("Authorization") authHeader: String,
        @Query("word") word: String,
        @Query("offset") offset: Int? = null,
        @Query("filter") filter: String = "for_android"
    ): Response<PixivUserSearchResponse>

    @GET
    suspend fun getNextUserPage(
        @Header("Authorization") authHeader: String,
        @Url nextUrl: String
    ): Response<PixivUserSearchResponse>

    @GET("v1/user/detail")
    suspend fun getUserDetail(
        @Header("Authorization") authHeader: String,
        @Query("user_id") userId: Long,
        @Query("filter") filter: String = "for_android"
    ): Response<PixivUserDetailResponse>

    @GET
    suspend fun getNextIllustPage(
        @Header("Authorization") authHeader: String,
        @Url nextUrl: String
    ): Response<PixivIllustResponse>

    @FormUrlEncoded
    @POST("v2/illust/bookmark/add")
    suspend fun addBookmark(
        @Header("Authorization") authHeader: String,
        @Field("illust_id") illustId: Long,
        @Field("restrict") restrict: String = "public",
        @Field("tags[]") tags: List<String>? = null
    ): Response<Unit>

    @FormUrlEncoded
    @POST("v1/illust/bookmark/delete")
    suspend fun deleteBookmark(
        @Header("Authorization") authHeader: String,
        @Field("illust_id") illustId: Long
    ): Response<Unit>

    @FormUrlEncoded
    @POST("v1/user/follow/add")
    suspend fun followUser(
        @Header("Authorization") authHeader: String,
        @Field("user_id") userId: Long,
        @Field("restrict") restrict: String = "public"
    ): Response<Unit>

    @FormUrlEncoded
    @POST("v1/user/follow/delete")
    suspend fun unfollowUser(
        @Header("Authorization") authHeader: String,
        @Field("user_id") userId: Long
    ): Response<Unit>
}

interface PixivOAuthService {
    @FormUrlEncoded
    @POST("auth/token")
    suspend fun exchangeCode(
        @Field("client_id") clientId: String,
        @Field("client_secret") clientSecret: String,
        @Field("grant_type") grantType: String = "authorization_code",
        @Field("code") code: String,
        @Field("code_verifier") codeVerifier: String,
        @Field("redirect_uri") redirectUri: String = "https://app-api.pixiv.net/web/v1/users/auth/pixiv/callback",
        @Field("include_policy") includePolicy: Boolean = true
    ): Response<PixivAuthResponse>

    @FormUrlEncoded
    @POST("auth/token")
    suspend fun refreshToken(
        @Field("client_id") clientId: String,
        @Field("client_secret") clientSecret: String,
        @Field("grant_type") grantType: String = "refresh_token",
        @Field("refresh_token") refreshToken: String,
        @Field("include_policy") includePolicy: Boolean = true
    ): Response<PixivAuthResponse>
}
