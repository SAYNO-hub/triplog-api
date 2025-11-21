package com.triplog.domain.share.docs;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/**
 * 트립노트 공유 링크 관련 Swagger 전용 Meta-Annotation 모음
 */
public final class ShareLinkApiDocs {

    private ShareLinkApiDocs() {}

    // =============== 공통 태그 ===============
    @Documented
    @Target(TYPE)
    @Retention(RUNTIME)
    @Tag(
            name = "ShareLinks",
            description = "트립노트 공유 링크 생성 및 조회 (Public 조회 포함) API"
    )
    public @interface ShareLinkTag {}


    // =============== 1) 공유 링크 생성 ===============
    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "트립노트 공유 링크 생성",
            description = """
                특정 트립노트에 대한 공유 링크를 생성합니다.
                                
                - 본인 소유의 트립노트에 대해서만 생성 가능
                - 동일 트립노트에 대해 여러 공유 링크 생성 가능
                - 만료 시간이 없을 경우 expiresAt = null 로 내려갑니다.
                """,
            requestBody = @RequestBody(
                    required = true,
                    description = "공유 링크를 생성할 트립노트 ID",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Create ShareLink Request",
                                    value = """
                                            {
                                              "tripnoteId": 1
                                            }
                                            """
                            )
                    )
            ),
            responses = {
                    @ApiResponse(
                            responseCode = "201",
                            description = "공유 링크 생성 성공",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "Create ShareLink Response",
                                            value = """
                                                    {
                                                      "shareLinkId": 12,
                                                      "tripnoteId": 1,
                                                      "shareToken": "abc123xyzToken",
                                                      "url": "https://triplog.app/public/share/abc123xyzToken",
                                                      "createdAt": "2025-11-12T01:23:45Z",
                                                      "expiresAt": null
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    public @interface CreateShareLink {}


    // =============== 2) 내 공유 링크 단건 조회 ===============
    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "내 공유 링크 단건 조회",
            description = """
                사용자가 생성한 공유 링크를 shareLinkId 기준으로 조회합니다.
                                
                - Auth 필요 (X-User-Id 헤더)
                - 소유자 본인만 조회 가능
                """,
            parameters = {
                    @Parameter(
                            name = "shareLinkId",
                            description = "공유 링크 ID",
                            required = true,
                            example = "12"
                    )
            },
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "조회 성공",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "Get My ShareLink Example",
                                            value = """
                                                    {
                                                      "shareLinkId": 12,
                                                      "tripnoteId": 1,
                                                      "shareToken": "abc123xyzToken",
                                                      "url": "https://triplog.app/public/share/abc123xyzToken",
                                                      "createdAt": "2025-11-12T01:23:45Z",
                                                      "expiresAt": null
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    public @interface GetMyShareLink {}


    // =============== 3) (Public) 공유 링크 메타 조회 ===============
    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "(Public) 공유 링크 메타 정보 조회",
            description = """
                shareToken 기준으로 공개용 트립노트 메타 정보를 조회합니다.
                                
                - 인증 불필요 (공개용 엔드포인트)
                - SEO / OG 태그 / 카카오 공유용 대표 데이터
                - coverImageUrl 예시:
                  https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/cover/{noteId}/{uuid}.jpg
                """,
            parameters = {
                    @Parameter(
                            name = "shareToken",
                            description = "공유 토큰 (URL path)",
                            required = true,
                            example = "abc123xyzToken"
                    )
            },
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "조회 성공",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "Public Share Meta Example",
                                            value = """
                                                    {
                                                      "tripnote": {
                                                        "tripnoteId": 1,
                                                        "title": "2025.11.02",
                                                        "oneLineSummary": "경복궁부터 북촌까지 서울의 가을을 걸었던 하루",
                                                        "ownerNickname": "구름이",
                                                        "travelDate": "2025-11-02",
                                                        "coverImageUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/cover/1/uuid-cover.jpg"
                                                      }
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    public @interface GetPublicShareMeta {}


    // =============== 4) (Public) 공유 링크 사진 리스트 조회 ===============
    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "(Public) 공유 링크 사진 리스트 조회",
            description = """
                shareToken 기준으로 트립노트에 연결된 사진 리스트를 조회합니다.
                                
                - 인증 불필요 (공개용 엔드포인트)
                - 갤러리/슬라이더 렌더링용 썸네일/디테일 URL 제공
                - isCover = true 인 사진이 항상 첫 번째로 오도록 정렬됩니다.
                """,
            parameters = {
                    @Parameter(
                            name = "shareToken",
                            description = "공유 토큰 (URL path)",
                            required = true,
                            example = "abc123xyzToken"
                    )
            },
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "조회 성공",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "Public Share Photos Example",
                                            value = """
                                                    {
                                                       "tripnoteId": 1,
                                                       "photos": [
                                                            {
                                                               "photoId": 10,
                                                               "isCover": true,
                                                               "thumbUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/thumb/1/uuid-thumbnail.jpg",
                                                               "detailUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/detail/1/uuid-detail.jpg",
                                                               "originalUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/original/1/uuid-original.jpg"
                                                            },
                                                            {
                                                               "photoId": 11,
                                                               "isCover": false,
                                                               "thumbUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/thumb/1/uuid2-thumbnail.jpg",
                                                               "detailUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/detail/1/uuid2-detail.jpg",
                                                               "originalUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/original/1/uuid2-original.jpg"
                                                            }
                                                       ]
                                                    }
                                                    """
                                    )
                            )
                    )
            }
    )
    public @interface GetPublicSharePhotos {}
}