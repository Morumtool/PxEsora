package com.example.data.network

import com.example.data.model.Author
import com.example.data.model.Illust
import com.example.data.model.PageImage
import com.example.data.model.PixivUser
import com.example.data.model.TagItem
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PixivIllustResponse(
    @Json(name = "illusts") val illusts: List<PixivIllustDto> = emptyList(),
    @Json(name = "next_url") val nextUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class PixivIllustDto(
    @Json(name = "id") val id: Long,
    @Json(name = "title") val title: String,
    @Json(name = "type") val type: String = "illust",
    @Json(name = "image_urls") val imageUrls: PixivImageUrlsDto? = null,
    @Json(name = "caption") val caption: String = "",
    @Json(name = "user") val user: PixivUserDto,
    @Json(name = "tags") val tags: List<PixivTagDto> = emptyList(),
    @Json(name = "create_date") val createDate: String = "",
    @Json(name = "page_count") val pageCount: Int = 1,
    @Json(name = "width") val width: Int = 1000,
    @Json(name = "height") val height: Int = 1000,
    @Json(name = "total_view") val totalView: Int = 0,
    @Json(name = "total_bookmarks") val totalBookmarks: Int = 0,
    @Json(name = "is_bookmarked") val isBookmarked: Boolean = false,
    @Json(name = "illust_ai_type") val illustAiType: Int = 0, // 2 is AI
    @Json(name = "x_restrict") val xRestrict: Int = 0, // 1 is R-18, 2 is R-18G
    @Json(name = "meta_single_page") val metaSinglePage: PixivMetaSinglePageDto? = null,
    @Json(name = "meta_pages") val metaPages: List<PixivMetaPageDto> = emptyList()
) {
    fun toDomain(): Illust {
        val singleOriginal = metaSinglePage?.originalImageUrl
            ?: imageUrls?.large
            ?: imageUrls?.medium
            ?: ""

        val pagesList = metaPages.mapIndexed { idx, page ->
            PageImage(
                pageIndex = idx,
                mediumUrl = page.imageUrls?.medium ?: page.imageUrls?.squareMedium ?: "",
                largeUrl = page.imageUrls?.large ?: page.imageUrls?.medium ?: "",
                originalUrl = page.imageUrls?.original ?: page.imageUrls?.large ?: ""
            )
        }

        return Illust(
            id = id,
            title = title,
            type = type,
            caption = caption,
            author = Author(
                id = user.id,
                name = user.name,
                account = user.account,
                avatarUrl = user.profileImageUrls?.medium
                    ?: user.profileImageUrls?.squareMedium
                    ?: "https://s.pximg.net/common/images/no_profile.png",
                isFollowed = user.isFollowed
            ),
            squareMediumUrl = imageUrls?.squareMedium ?: imageUrls?.medium ?: "",
            mediumUrl = imageUrls?.medium ?: imageUrls?.large ?: "",
            largeUrl = imageUrls?.large ?: imageUrls?.medium ?: "",
            originalUrl = if (pagesList.isNotEmpty()) pagesList.first().originalUrl else singleOriginal,
            pageCount = pageCount,
            width = width,
            height = height,
            tags = tags.map { TagItem(name = it.name, translatedName = it.translatedName) },
            createDate = createDate,
            totalBookmarks = totalBookmarks,
            totalViews = totalView,
            totalLikes = (totalBookmarks * 0.85).toInt(),
            isBookmarked = isBookmarked,
            isAi = illustAiType == 2,
            isR18 = xRestrict > 0,
            pages = pagesList
        )
    }
}

@JsonClass(generateAdapter = true)
data class PixivImageUrlsDto(
    @Json(name = "square_medium") val squareMedium: String? = null,
    @Json(name = "medium") val medium: String? = null,
    @Json(name = "large") val large: String? = null
)

@JsonClass(generateAdapter = true)
data class PixivMetaSinglePageDto(
    @Json(name = "original_image_url") val originalImageUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class PixivMetaPageDto(
    @Json(name = "image_urls") val imageUrls: PixivPageImageUrlsDto? = null
)

@JsonClass(generateAdapter = true)
data class PixivPageImageUrlsDto(
    @Json(name = "square_medium") val squareMedium: String? = null,
    @Json(name = "medium") val medium: String? = null,
    @Json(name = "large") val large: String? = null,
    @Json(name = "original") val original: String? = null
)

@JsonClass(generateAdapter = true)
data class PixivUserDto(
    @Json(name = "id") val id: Long,
    @Json(name = "name") val name: String,
    @Json(name = "account") val account: String = "",
    @Json(name = "profile_image_urls") val profileImageUrls: PixivProfileImageUrlsDto? = null,
    @Json(name = "is_followed") val isFollowed: Boolean = false
)

@JsonClass(generateAdapter = true)
data class PixivProfileImageUrlsDto(
    @Json(name = "medium") val medium: String? = null,
    @Json(name = "square_medium") val squareMedium: String? = null
)

@JsonClass(generateAdapter = true)
data class PixivTagDto(
    @Json(name = "name") val name: String,
    @Json(name = "translated_name") val translatedName: String? = null
)

@JsonClass(generateAdapter = true)
data class PixivAuthResponse(
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "expires_in") val expiresIn: Int? = null,
    @Json(name = "user") val user: PixivAuthUserDto? = null,
    @Json(name = "response") val response: PixivAuthResponseDetail? = null
) {
    fun getEffectiveAccessToken(): String? = accessToken ?: response?.accessToken
    fun getEffectiveRefreshToken(): String? = refreshToken ?: response?.refreshToken
    fun getEffectiveUser(): PixivAuthUserDto? = user ?: response?.user
}

@JsonClass(generateAdapter = true)
data class PixivAuthResponseDetail(
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "expires_in") val expiresIn: Int? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "user") val user: PixivAuthUserDto? = null
)

@JsonClass(generateAdapter = true)
data class PixivAuthUserDto(
    @Json(name = "id") val id: String? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "account") val account: String? = null,
    @Json(name = "mail") val mail: String? = null,
    @Json(name = "is_premium") val isPremium: Boolean? = false,
    @Json(name = "profile_image_urls") val profileImageUrls: Map<String, String>? = null
) {
    fun toDomainUser(isGuest: Boolean = false): PixivUser {
        val avatar = profileImageUrls?.get("px_170x170")
            ?: profileImageUrls?.get("medium")
            ?: profileImageUrls?.get("px_50x50")
            ?: "https://s.pximg.net/common/images/no_profile.png"

        return PixivUser(
            id = id?.toLongOrNull() ?: 0L,
            name = name ?: "Pixivユーザー",
            account = account ?: "",
            avatarUrl = avatar,
            isPremium = isPremium == true,
            mail = mail ?: "",
            isGuest = isGuest
        )
    }
}

@JsonClass(generateAdapter = true)
data class PixivIllustDetailResponse(
    @Json(name = "illust") val illust: PixivIllustDto? = null
)

@JsonClass(generateAdapter = true)
data class PixivTrendingTagsResponse(
    @Json(name = "trend_tags") val trendTags: List<PixivTrendTagDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PixivTrendTagDto(
    @Json(name = "tag") val tag: String,
    @Json(name = "translated_name") val translatedName: String? = null,
    @Json(name = "illust") val illust: PixivIllustDto? = null
)

@JsonClass(generateAdapter = true)
data class PixivAutocompleteResponse(
    @Json(name = "tags") val tags: List<PixivTagDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PixivUserSearchResponse(
    @Json(name = "user_previews") val userPreviews: List<PixivUserPreviewDto> = emptyList(),
    @Json(name = "next_url") val nextUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class PixivUserPreviewDto(
    @Json(name = "user") val user: PixivUserDto,
    @Json(name = "illusts") val illusts: List<PixivIllustDto> = emptyList(),
    @Json(name = "is_muted") val isMuted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class PixivUserDetailResponse(
    @Json(name = "user") val user: PixivUserDto? = null,
    @Json(name = "profile") val profile: PixivUserProfileDto? = null
)

@JsonClass(generateAdapter = true)
data class PixivUserProfileDto(
    @Json(name = "comment") val comment: String? = null,
    @Json(name = "total_illusts") val totalIllusts: Int = 0,
    @Json(name = "total_manga") val totalManga: Int = 0,
    @Json(name = "total_follow_users") val totalFollowUsers: Int = 0,
    @Json(name = "total_illust_bookmarks_public") val totalIllustBookmarksPublic: Int = 0,
    @Json(name = "total_mypixiv_users") val totalMypixivUsers: Int = 0
)

@JsonClass(generateAdapter = true)
data class PixivBookmarkTagsResponse(
    @Json(name = "bookmark_tags") val bookmarkTags: List<PixivBookmarkTagDto> = emptyList(),
    @Json(name = "next_url") val nextUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class PixivBookmarkTagDto(
    @Json(name = "name") val name: String,
    @Json(name = "count") val count: Int = 0
)

@JsonClass(generateAdapter = true)
data class PixivMuteListResponse(
    @Json(name = "muted_users") val mutedUsers: List<PixivMutedUserItemDto> = emptyList(),
    @Json(name = "mute_users") val muteUsers: List<PixivMutedUserItemDto> = emptyList(),
    @Json(name = "muted_tags") val mutedTags: List<String> = emptyList(),
    @Json(name = "mute_tags") val muteTags: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PixivMutedUserItemDto(
    @Json(name = "user") val user: PixivUserDto? = null
)

@JsonClass(generateAdapter = true)
data class PixivUgoiraMetadataResponse(
    @Json(name = "ugoira_metadata") val ugoiraMetadata: PixivUgoiraMetadataDto? = null
)

@JsonClass(generateAdapter = true)
data class PixivUgoiraMetadataDto(
    @Json(name = "zip_urls") val zipUrls: PixivUgoiraZipUrlsDto? = null,
    @Json(name = "frames") val frames: List<PixivUgoiraFrameDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PixivUgoiraZipUrlsDto(
    @Json(name = "medium") val medium: String? = null
)

@JsonClass(generateAdapter = true)
data class PixivUgoiraFrameDto(
    @Json(name = "file") val file: String,
    @Json(name = "delay") val delay: Int = 60
)

@JsonClass(generateAdapter = true)
data class PixivCommentsResponse(
    @Json(name = "comments") val comments: List<PixivCommentDto> = emptyList(),
    @Json(name = "next_url") val nextUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class PixivCommentDto(
    @Json(name = "id") val id: Long,
    @Json(name = "comment") val comment: String = "",
    @Json(name = "date") val date: String = "",
    @Json(name = "user") val user: PixivUserDto,
    @Json(name = "stamp") val stamp: PixivStampDto? = null,
    @Json(name = "has_replies") val hasReplies: Boolean = false
)

@JsonClass(generateAdapter = true)
data class PixivStampDto(
    @Json(name = "stamp_url") val stampUrl: String? = null
)
