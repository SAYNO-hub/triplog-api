package com.triplog.domain.tripnote.docs;

import com.triplog.dto.photo.CoverPhotoResponseDto;
import com.triplog.dto.photo.PhotoListResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

public final class TripnoteApiDocs {

    private TripnoteApiDocs() {}

    // =============== 공통 태그 ===============
    @Documented
    @Target(TYPE)
    @Retention(RUNTIME)
    @Tag(
            name = "Tripnotes",
            description = "AI 기반 여행 일지(트립노트) 생성 및 조회 API"
    )
    public @interface TripnoteTag {}


    // =============== 개별 엔드포인트 ===============
    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "내 트립노트 목록 조회",
            description = """
                사용자가 작성한 모든 트립노트를 페이지 단위로 조회합니다.
                                
                - content: 카드 리스트
                - page, size: 페이지네이션
                - 정렬: createdAt 기준 내림차순(최신 작성 순)    
                - coverImageUrl 예시:
                  https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/cover/{noteId}/{uuid}.jpg
                """,
            parameters = {
                    @Parameter(name = "page", description = "페이지 번호 (0부터 시작)", example = "0"),
                    @Parameter(name = "size", description = "페이지 크기", example = "6"),
            },
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "조회 성공",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "Tripnote List Example",
                                            value = """
                                            {
                                              "content": [
                                                {
                                                  "tripnote": {
                                                    "noteId": 1,
                                                    "travelDate": "2025-11-02",
                                                    "title": "2025.11.02",
                                                    "content": "오늘은 제주도에서 힐링하는 하루...",
                                                    "trip": {
                                                      "tripId": 3,
                                                      "title": "제주도 힐링 여행"
                                                    }
                                                  },
                                                  "coverPhotoUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/cover/1/uuid-cover.jpg",
                                                  "photoCount": 4,
                                                  "createdAt": "2025-11-04T10:00:00"
                                                }
                                              ],
                                              "page": 0,
                                              "size": 6,
                                              "totalElements": 13,
                                              "totalPages": 3,
                                              "hasNext": true
                                            }
                                            """
                                    )
                            )
                    )
            }
    )
    public @interface GetMyTripnotes {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "공유된 트립노트 목록 조회",
            description = """
                사용자가 작성한 트립노트 중 **현재 활성화된 공유 링크가 존재하는 트립노트만**  
                페이지 단위로 조회합니다.
                                
                - content: 공유된 트립노트 카드 리스트
                - page, size: 페이지네이션
                - 정렬: createdAt 기준 내림차순(가장 최근에 생성된 트립노트 우선)
                - 각 카드에는 공유 여부 플래그(shared = true)가 포함됩니다.
                """,
            parameters = {
                    @Parameter(name = "page", description = "페이지 번호 (0부터 시작)", example = "0"),
                    @Parameter(name = "size", description = "페이지 크기", example = "6"),
            },
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "조회 성공",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "Shared Tripnote List Example",
                                            value = """
                                            {
                                              "content": [
                                                {
                                                  "noteId": 7,
                                                  "travelDate": "2025-11-02",
                                                  "tripId": 3,
                                                  "tripTitle": "서울 당일치기 테스트",
                                                  "contentPreview": "오늘은 서울 도심을 천천히 걸어다니며...",
                                                  "coverPhotoUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/cover/7/uuid-cover.jpg",
                                                  "photoCount": 5,
                                                  "createdAt": "2025-11-20T13:46:45.506849",
                                                  "shared": true
                                                }
                                              ],
                                              "page": 0,
                                              "size": 6,
                                              "totalElements": 3,
                                              "totalPages": 1,
                                              "hasNext": false
                                            }
                                            """
                                    )
                            )
                    )
            }
    )
    public @interface GetMySharedTripnotes {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "특정 트립노트 상세 조회",
            description = """
                특정 트립노트의 상세 내용을 조회합니다.
                                
                - 여행 제목
                - AI 내용
                - 사진 리스트 (cover 포함)
                """,
            parameters = {
                    @Parameter(
                            name = "noteId",
                            description = "트립노트 ID",
                            required = true,
                            example = "1"
                    )
            },
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "조회 성공",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "Tripnote Detail Example",
                                            value = """
                                            {
                                              "tripnote": {
                                                "noteId": 1,
                                                "travelDate": "2025-11-02",
                                                "content": "오늘은 제주도에서 힐링하는 하루...",
                                                "trip": {
                                                  "tripId": 3,
                                                  "title": "제주도 힐링 여행"
                                                },
                                                "photos": [
                                                     {
                                                       "photoId": 10,
                                                       "isCover": true,
                                                       "thumbUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/thumb/1/uuid-thumb.jpg",
                                                       "detailUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/detail/1/uuid-detail.jpg",
                                                       "originalUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/original/1/uuid-original.jpg"
                                                     }
                                                ],
                                                "createdAt": "2025-11-04T10:00:00"
                                              }
                                            }
                                            """
                                    )
                            )
                    )
            }
    )
    public @interface GetTripnoteDetail {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "트립노트 초안 생성",
            description = """
                    선택한 여행(trip)을 기준으로 **비어 있는 트립노트 초안**을 생성합니다.  
                    - 아직 AI 내용은 없는 상태로 저장됩니다.  
                    - 응답으로 받은 `noteId` 를 이후  
                      1) AI 생성 API (`POST /api/trip-notes/ai`)  
                      2) 사진 업로드 API (`POST /api/trip-notes/{noteId}/photos`)  
                      에서 이어서 사용합니다.
                      
                    - 트립노트 날짜(travelDate)는 요청값이 아니라, 서버에서 해당 tripId의 여행 날짜를 기준으로 자동 설정됩니다.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "트립노트 초안 생성 성공"),
            @ApiResponse(responseCode = "400", description = "잘못된 요청 (존재하지 않는 tripId 등)"),
            @ApiResponse(responseCode = "403", description = "해당 여행(trip)에 대한 접근 권한 없음"),
            @ApiResponse(responseCode = "401", description = "인증되지 않은 사용자")
    })
    public @interface CreateTripnoteDraft {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "트립노트 삭제",
            description = """
                트립노트를 삭제합니다.
                                
                ### 동작
                - S3 에 업로드된 모든 사진 파일 삭제
                - 연관된 Photo 엔티티 삭제
                - Tripnote 엔티티 **완전 삭제(하드 딜리트)** 처리

                ### 요청 정보
                - Header `X-User-Id` : 로그인한 사용자 ID
                - Path `noteId` : 삭제할 트립노트 ID
                """,
            parameters = {
                    @Parameter(
                            name = "noteId",
                            description = "삭제할 트립노트 ID",
                            required = true,
                            example = "12"
                    )
            }
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "트립노트 삭제 성공"),
            @ApiResponse(responseCode = "400", description = "잘못된 요청"),
            @ApiResponse(responseCode = "401", description = "인증 실패"),
            @ApiResponse(responseCode = "403", description = "권한 없음 (본인의 트립노트가 아닌 경우)"),
            @ApiResponse(responseCode = "404", description = "트립노트를 찾을 수 없음")
    })
    public @interface DeleteTripnote {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "AI 트립노트 본문 생성 (기존 초안 noteId에 AI가 내용 채움)",
            description = """
                    초안(Draft)으로 생성된 트립노트(noteId)에 대해  
                    AI가 여행 데이터 기반으로 본문(content)을 생성해 채워넣습니다.
                                
                    ⚠️ 사용 흐름:
                    1) /api/trip-notes/draft API로 빈 트립노트(noteId)를 생성합니다.
                    2) 그 후 이 API를 호출하여 해당 noteId에 대해 AI가 본문(content)을 생성하여 저장합니다.
                    3) 기존 content가 이미 존재하더라도 새로 덮어씌워집니다(재생성 가능).  
                                
                    - 항상 기존 내용을 덮어쓰기(overwrite)합니다.
                    - Tripnote의 tripId, travelDate를 기준으로 AI 프롬프트를 구성합니다.
                    """,
            parameters = {
                    @Parameter(
                            name = "noteId",
                            description = "AI 내용을 생성할 대상 트립노트 ID",
                            required = true,
                            example = "12"
                    )
            },
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "AI 본문 생성 성공",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "AI Tripnote Content Generation",
                                            value = """
                                        {
                                          "noteId": 12,
                                          "tripId": 3,
                                          "tripTitle": "강릉 힐링 여행",
                                          "travelDate": "2025-11-02",
                                          "content": "아침에는 경포호 산책을 하며...",
                                          "createdAt": "2025-11-21T01:10:11",
                                          "updatedAt": "2025-11-21T01:20:55",
                                          "photos": []
                                        }
                                        """
                                    )
                            )
                    )
            }
    )
    public @interface GenerateTripnoteContentWithAI {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "트립노트 전체 사진 리스트 조회",
            description = """
                특정 트립노트에 업로드된 모든 사진 리스트를 조회합니다.
                                
                - Header `X-User-Id` : 로그인한 사용자 ID
                - Path `noteId` : 사진을 조회할 트립노트 ID

                ### 정렬 규칙
                - `isCover = true` 인 사진이 항상 첫 번째로 오도록 정렬
                - 그 외 사진들은 `createdAt`(업로드 시각) 기준 오름차순 정렬
                """,
            parameters = {
                    @Parameter(
                            name = "noteId",
                            description = "트립노트 ID",
                            required = true,
                            example = "1"
                    )
            }
    )
    @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = PhotoListResponseDto.class),
                    examples = @ExampleObject(
                            name = "Tripnote Photos Example",
                            value = """
                        {
                          "noteId": 1,
                          "coverPhotoId": 10,
                          "photos": [
                            {
                              "photoId": 10,
                              "originalUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/original/1/uuid1.jpg",
                              "coverUrl1200": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/cover/1/uuid1.jpg",
                              "thumbUrl320": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/thumb/1/uuid1.jpg",
                              "detailUrl1024": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/detail/1/uuid1.jpg",
                              "cover": true,
                              "createdAt": "2025-11-19T10:00:00"
                            },
                            {
                              "photoId": 11,
                              "originalUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/original/1/uuid2.jpg",
                              "coverUrl1200": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/cover/1/uuid2.jpg",
                              "thumbUrl320": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/thumb/1/uuid2.jpg",
                              "detailUrl1024": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/detail/1/uuid2.jpg",
                              "cover": false,
                              "createdAt": "2025-11-19T10:05:00"
                            }
                          ]
                        }
                        """
                    )
            )
    )
    @ApiResponse(responseCode = "401", description = "인증 실패", content = @Content)
    @ApiResponse(responseCode = "403", description = "권한 없음", content = @Content)
    @ApiResponse(responseCode = "404", description = "트립노트 또는 사진을 찾을 수 없음", content = @Content)
    public @interface GetTripnotePhotos {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "트립노트 사진 업로드",
            description = """
                    특정 트립노트에 여러 장의 사진을 업로드합니다.

                    - **multipart/form-data** 요청만 허용
                    - `files` 배열로 여러 파일 업로드 가능
                    - `coverIndex` 를 통해 대표 이미지(cover) 지정 (0 기반 index)
                    - 업로드 가능한 최대 파일 크기는 서버 설정에 따릅니다.
                    - 파일 크기가 너무 큰 경우 `FILE_TOO_LARGE`(413 Payload Too Large)를 반환합니다.


                    - Header `X-User-Id`: 로그인한 사용자 ID
                    - Path `noteId`: 사진을 연결할 트립노트 ID
                    - FormData `files`: 업로드할 이미지 파일 목록 (최소 1장 이상)
                    - FormData `coverIndex`(optional): 대표 이미지로 사용할 인덱스 (0 기반, 미지정 시 0번)

                    업로드된 원본 이미지는 S3에 저장되며,
                    응답으로는 업로드된 사진 리스트 정보(`PhotoListResponseDto`)를 반환합니다.
                    
                    - 최초 업로드 시, 첫 번째 사진이 자동으로 커버 이미지로 설정됩니다.
                    - 이미 커버 이미지가 있는 경우, 추가 업로드된 사진들은 일반 사진으로만 저장됩니다.
                    - 향후 별도 API를 통해 커버 이미지를 변경할 수 있도록 확장 예정입니다.
                    """
    )
    @ApiResponse(
            responseCode = "201",
            description = "사진 업로드 성공",
            content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                            name = "Upload Tripnote Photos Response",
                            value = """
                            {
                              "noteId": 1,
                              "coverPhotoId": 10,
                              "photos": [
                                {
                                  "photoId": 10,
                                  "isCover": true,
                                  "thumbUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/thumb/1/photo_10_thumb.jpg",
                                  "detailUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/detail/1/photo_10_detail.jpg",
                                  "originalUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/original/1/photo_10_original.jpg",
                                  "createdAt": "2025-11-19T10:00:00"
                                },
                                {
                                  "photoId": 11,
                                  "isCover": false,
                                  "thumbUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/thumb/1/photo_11_thumb.jpg",
                                  "detailUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/detail/1/photo_11_detail.jpg",
                                  "originalUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/original/1/photo_11_original.jpg",
                                  "createdAt": "2025-11-19T10:02:00"
                                }
                              ]
                            }
                            """
                    )
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = "잘못된 요청 (파일 없음 / 잘못된 coverIndex 등)",
            content = @Content
    )
    @ApiResponse(
            responseCode = "401",
            description = "인증 실패 (JWT 토큰 누락 또는 유효하지 않음)",
            content = @Content
    )
    @ApiResponse(
            responseCode = "403",
            description = "권한 없음 (본인의 트립노트가 아닌 경우)",
            content = @Content
    )
    @ApiResponse(
            responseCode = "404",
            description = "트립노트를 찾을 수 없음",
            content = @Content
    )
    public @interface UploadTripnotePhotos {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "트립노트 사진 삭제",
            description = """
                특정 트립노트에 연결된 단일 사진을 삭제합니다.
                                
                - Header `X-User-Id` : 로그인한 사용자 ID
                - Path `noteId` : 사진이 속한 트립노트 ID
                - Path `photoId` : 삭제할 사진 ID

                ### 동작
                - 요청한 사용자가 트립노트 소유자인지 검증
                - S3에 업로드된 원본 이미지 객체 삭제
                - DB 상 Photo 엔티티 삭제

                ※ 현재는 originalUrl 기준으로만 S3 객체를 삭제하며,
                  추후 thumb/detail/cover 리사이즈 이미지도 함께 삭제하도록 확장 예정입니다.
                """
    )
    @ApiResponse(
            responseCode = "204",
            description = "사진 삭제 성공 (응답 바디 없음)"
    )
    @ApiResponse(
            responseCode = "400",
            description = "잘못된 요청 (유효하지 않은 photoId 등)",
            content = @Content
    )
    @ApiResponse(
            responseCode = "401",
            description = "인증 실패 (JWT 토큰 누락 또는 유효하지 않음)",
            content = @Content
    )
    @ApiResponse(
            responseCode = "403",
            description = "권한 없음 (본인의 트립노트가 아닌 경우)",
            content = @Content
    )
    @ApiResponse(
            responseCode = "404",
            description = "트립노트 또는 사진을 찾을 수 없음",
            content = @Content
    )
    public @interface DeleteTripnotePhoto {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "트립노트 커버 이미지 조회",
            description = """
            특정 트립노트의 대표(cover) 이미지를 조회합니다.

            - 응답에는 cover 사진 1장만 포함됩니다.
            - 썸네일(320), 본문용(1024), OG용(1200) 등 리사이즈된 이미지 URL 포함
            - 전체 사진 리스트는 별도 API: GET /api/trip-notes/{noteId}/photos
            """
    )
    @ApiResponse(
            responseCode = "200",
            description = "조회 성공",
            content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                            name = "Get Tripnote Cover Example",
                            value = """
                                    {
                                        "noteId": 1,
                                        "coverPhotoId": 10,
                                        "coverPhoto": {
                                          "photoId": 10,
                                          "isCover": true,
                                          "thumbUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/thumb/1/uuid-thumb.jpg",
                                          "detailUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/detail/1/uuid-detail.jpg",
                                          "originalUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/original/1/uuid-original.jpg",
                                          "createdAt": "2025-11-19T11:01:21.443Z"
                                        }
                                    }
                                    """
                    ),
                    schema = @Schema(implementation = CoverPhotoResponseDto.class)
            )
    )
    @ApiResponse(responseCode = "401", description = "인증 실패")
    @ApiResponse(responseCode = "403", description = "권한 없음")
    @ApiResponse(responseCode = "404", description = "트립노트 또는 커버사진 없음")
    public @interface GetTripnoteCover {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "트립노트 커버 사진 변경",
            description = """
                    특정 트립노트에 지정된 사진을 새로운 커버 이미지로 설정합니다.

                    - 기존 커버로 설정된 사진들은 모두 `isCover = false` 로 초기화됩니다.
                    - `photoId` 에 해당하는 사진만 `isCover = true` 로 설정됩니다.
                    
                    ### 요청 정보
                    - Header `X-User-Id` : 로그인한 사용자 ID
                    - Path `noteId` : 커버를 변경할 트립노트 ID
                    - Path `photoId` : 커버로 지정할 사진 ID

                    ### 유효성 / 권한 체크
                    - 요청한 `noteId` 에 해당하는 트립노트가 존재하지 않으면 `TRIPNOTE_NOT_FOUND`
                    - 요청한 `photoId` 가 해당 트립노트에 속하지 않으면 `PHOTO_NOT_FOUND`
                    - 로그인한 사용자가 트립노트의 소유자가 아니면 `TRIPNOTE_ACCESS_DENIED`

                    현재는 서버 내부에서 위 에러 코드를 문자열로 던지고 있으며,
                    추후 전역 에러 코드 Enum + GlobalExceptionHandler 로 통합 처리할 예정입니다.
                    """
    )
    @ApiResponse(
            responseCode = "200",
            description = "커버 사진 변경 성공",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = com.triplog.dto.photo.CoverPhotoResponseDto.class),
                    examples = @ExampleObject(
                            name = "Change Cover Response Example",
                            value = """
                                    {
                                       "noteId": 1,
                                       "coverPhotoId": 10,
                                       "coverPhoto": {
                                         "photoId": 10,
                                         "isCover": true,
                                         "thumbUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/thumb/1/uuid-thumb.jpg",
                                         "detailUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/detail/1/uuid-detail.jpg",
                                         "originalUrl": "https://bucket-name.s3.ap-northeast-2.amazonaws.com/tripnote/original/1/uuid-original.jpg",
                                         "createdAt": "2025-11-19T11:01:21.443Z"
                                       }
                                    }  
                                    """
                    )
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = "잘못된 요청 (유효하지 않은 photoId 등)",
            content = @Content
    )
    @ApiResponse(
            responseCode = "401",
            description = "인증 실패 (JWT 토큰 누락 또는 유효하지 않음)",
            content = @Content
    )
    @ApiResponse(
            responseCode = "403",
            description = "권한 없음 (본인의 트립노트가 아닌 경우)",
            content = @Content
    )
    @ApiResponse(
            responseCode = "404",
            description = "트립노트 또는 사진을 찾을 수 없음",
            content = @Content
    )
    public @interface ChangeTripnoteCover {}
}